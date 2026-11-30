package dev.anya.inventoryflow.client;

import dev.anya.inventoryflow.config.FlowConfig;
import dev.anya.inventoryflow.core.ClickPlanner;
import dev.anya.inventoryflow.core.ClickPlanner.*;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * One outstanding vanilla PICKUP at a time. There is deliberately no client menu prediction:
 * changedSlots is empty and carriedItem is the last observed cursor. The normal server menu
 * comparison therefore sends its resulting changed slots/cursor back to this client. A plan
 * advances only after those authoritative updates match the exact next state. No custom channel,
 * creative packet, inventory assignment, or client-written item components are used.
 */
public final class ClickExecutor {
    private final Minecraft mc = Minecraft.getInstance();
    private Prepared active;
    private int position, ticks, nextSend, sentAt;
    private boolean awaiting, fullResync;
    private long revision, sentRevision;
    private String status = "Ready";
    private long operationNumber;
    private AbstractContainerMenu observedMenu;
    private int authoritativeStateId;

    public boolean isBusy() { return active != null; }
    public String lastStatus() { return status; }
    public void note(String message) { if (!isBusy()) status = message; }
    public long operationNumber() { return operationNumber; }
    public int completedClicks() { return position; }
    public int totalClicks() { return active == null ? 0 : active.plan.steps().size(); }

    public boolean canPlan(AbstractContainerScreen<?> screen, List<Slot> region) {
        try { new Prepared(screen, region); return true; }
        catch (RuntimeException unsupported) { return false; }
    }

    public void serverUpdate(int containerId, int stateId, boolean full) {
        // Vanilla's cursor packet (-1) increments the SERVER revision, but vanilla's client
        // handler only sets the cursor. Keep that revision separately; do not alter menu state.
        if (mc.player != null) {
            AbstractContainerMenu current = mc.player.containerMenu;
            if (containerId == current.containerId || containerId == -1) {
                observedMenu = current;
                authoritativeStateId = stateId; // state IDs wrap; never use numeric max
            }
        }
        if (active != null && (containerId == active.menu.containerId || containerId == 0 || containerId < 0)) {
            revision++;
            if (full && containerId == active.menu.containerId) fullResync = true;
        }
    }

    public boolean start(AbstractContainerScreen<?> screen, List<Slot> region,
                         Function<Snapshot, Plan> planner, String action) {
        if (isBusy()) return false;
        try {
            if (mc.player == null || mc.getConnection() == null || !mc.isWindowActive()
                    || mc.screen != screen || mc.player.containerMenu != screen.getMenu()
                    || TextFocusGuard.blocks(screen) || RegionPolicy.resolve(screen) == null) return false;
            Prepared prepared = new Prepared(screen, region);
            prepared.plan = planner.apply(prepared.snapshot());
            if (prepared.plan.isEmpty()) { status = action + ": nothing to move"; return true; }
            active = prepared; position = 0; awaiting = false; fullResync = false;
            nextSend = Math.max(nextSend, ticks); operationNumber++; status = action;
            return true;
        } catch (IllegalArgumentException | IllegalStateException refusal) {
            status = "Skipped: " + refusal.getMessage();
            return false;
        }
    }

    public void cancel(String reason) {
        if (active != null) {
            active = null; awaiting = false; fullResync = false; operationNumber++;
            status = "Stopped: " + reason + ". Check the cursor before continuing.";
        }
    }

    public void tick() {
        ticks++;
        if (active == null) return;
        try {
            if (!active.contextValid()) { cancel("screen, focus or slot rules changed"); return; }
            if (fullResync) { cancel("server resynchronized the menu"); return; }
            Step step = active.plan.steps().get(position);
            Snapshot current = active.snapshot();
            if (!active.untouchedSlotsMatch()) { cancel("another inventory slot changed"); return; }
            if (awaiting) {
                if (revision > sentRevision && current.equals(step.after())) {
                    position++; awaiting = false;
                    nextSend = Math.max(nextSend, ticks + Math.max(3, FlowConfig.get().intervalTicks));
                    if (position == active.plan.steps().size()) {
                        status = "Complete (server confirmed)"; active = null;
                    }
                    return;
                }
                // A single server transaction can arrive as several slot packets. Only its
                // precise before/after values are tolerated while those packets arrive.
                if (!isPartialTransition(current, step.before(), step.after())) {
                    cancel("server state diverged"); return;
                }
                if (ticks - sentAt >= Math.max(40, FlowConfig.get().timeoutTicks)) cancel("server confirmation timed out");
                return;
            }
            if (!current.equals(step.before())) { cancel("inventory changed before the next click"); return; }
            if (ticks < nextSend) return;
            Slot slot = active.region.get(step.click().slot());
            if (!active.permissionsFor(step)) { cancel("slot no longer accepts this operation"); return; }
            sentRevision = revision; sentAt = ticks; awaiting = true;
            nextSend = ticks + Math.max(3, FlowConfig.get().intervalTicks);
            mc.getConnection().send(new ServerboundContainerClickPacket(
                    active.menu.containerId, observedMenu == active.menu ? authoritativeStateId : active.menu.getStateId(), slot.index, step.click().button(),
                    ClickType.PICKUP, active.menu.getCarried().copy(), new Int2ObjectOpenHashMap<>()));
        } catch (RuntimeException failure) {
            cancel("unrecognized item or menu state");
        }
    }

    static boolean isPartialTransition(Snapshot current, Snapshot before, Snapshot after) {
        if (current.slots().size() != before.slots().size()) return false;
        for (int i = 0; i < current.slots().size(); i++) {
            if (!current.slots().get(i).equals(before.slots().get(i))
                    && !current.slots().get(i).equals(after.slots().get(i))) return false;
        }
        return current.cursor().equals(before.cursor()) || current.cursor().equals(after.cursor());
    }

    private final class Prepared {
        final AbstractContainerScreen<?> screen;
        final AbstractContainerMenu menu;
        final Object connection;
        final List<Slot> region;
        final List<SlotShape> layout;
        final List<ItemStack> untouched;
        final List<ItemStack> variants = new ArrayList<>();
        final List<ItemKey> keys = new ArrayList<>();
        Plan plan;

        Prepared(AbstractContainerScreen<?> screen, List<Slot> region) {
            this.screen = screen; this.menu = screen.getMenu(); this.connection = mc.getConnection();
            this.region = List.copyOf(region);
            if (region.isEmpty() || region.size() > ClickPlanner.MAX_SLOTS || region.stream().distinct().count() != region.size())
                throw new IllegalArgumentException("unsupported region");
            List<Slot> accepted = RegionPolicy.resolve(screen).all();
            if (!accepted.containsAll(region)) throw new IllegalArgumentException("protected slots");
            layout = menu.slots.stream().map(SlotShape::new).toList();
            untouched = menu.slots.stream().map(slot -> slot.getItem().copy()).toList();
            for (Slot slot : region) observe(slot.getItem());
            observe(menu.getCarried());
        }

        void observe(ItemStack stack) {
            if (stack.isEmpty()) return;
            if (interactiveItem(stack.getItem())) throw new IllegalArgumentException("interactive item needs its own controls");
            for (ItemStack known : variants) if (ItemStack.isSameItemSameComponents(known, stack)) return;
            int max = stack.getMaxStackSize();
            for (Slot slot : region) {
                if (!RegionPolicy.plain(slot) || !slot.mayPlace(stack)) throw new IllegalArgumentException("restricted slot");
                int cap = Math.min(stack.getMaxStackSize(), slot.getMaxStackSize(stack));
                if (cap != max) throw new IllegalArgumentException("different slot capacities");
            }
            if (stack.getCount() > max || max > ClickPlanner.MAX_STACK_SIZE) throw new IllegalArgumentException("unsupported stack size");
            String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            keys.add(new ItemKey(item + "/" + String.format("%03d", variants.size()), item, max));
            variants.add(stack.copy());
        }

        ClickPlanner.Stack encode(ItemStack stack) {
            if (stack.isEmpty()) return ClickPlanner.Stack.EMPTY;
            for (int i = 0; i < variants.size(); i++) {
                if (ItemStack.isSameItemSameComponents(variants.get(i), stack)) return new ClickPlanner.Stack(keys.get(i), stack.getCount());
            }
            throw new IllegalStateException("unknown component identity");
        }

        ItemStack representative(ClickPlanner.Stack stack) {
            if (stack.isEmpty()) return ItemStack.EMPTY;
            return variants.get(keys.indexOf(stack.key())).copyWithCount(stack.count());
        }

        Snapshot snapshot() { return new Snapshot(region.stream().map(slot -> encode(slot.getItem())).toList(), encode(menu.getCarried())); }

        boolean contextValid() {
            if (mc.player == null || !mc.player.isAlive() || mc.player.isSpectator() || mc.player.isCreative()
                    || mc.screen != screen || mc.player.containerMenu != menu || mc.getConnection() != connection
                    || !mc.isWindowActive() || TextFocusGuard.blocks(screen)
                    || !FlowConfig.get().itemsEnabledFor(screen) || RegionPolicy.resolve(screen) == null
                    || menu.slots.size() != layout.size()) return false;
            for (int i = 0; i < layout.size(); i++) if (!layout.get(i).matches(menu.slots.get(i))) return false;
            return region.stream().allMatch(RegionPolicy::plain);
        }

        boolean untouchedSlotsMatch() {
            for (int i = 0; i < menu.slots.size(); i++) if (!region.contains(menu.slots.get(i))
                    && !ItemStack.matches(untouched.get(i), menu.slots.get(i).getItem())) return false;
            return true;
        }

        boolean permissionsFor(Step step) {
            Slot clicked = region.get(step.click().slot());
            // Validate every eventual destination before the first click, then again at each
            // dispatch. This also rejects late lock changes before depositing a held stack.
            for (int i = 0; i < region.size(); i++) {
                if (!RegionPolicy.accepts(region.get(i), representative(step.after().slots().get(i)))) return false;
            }
            return RegionPolicy.plain(clicked) && (step.before().cursor().isEmpty()
                    || clicked.mayPlace(representative(step.before().cursor())));
        }
    }

    private record SlotShape(Slot slot, Object container, int index, int containerSlot, int x, int y, boolean active) {
        SlotShape(Slot s) { this(s, s.container, s.index, s.getContainerSlot(), s.x, s.y, s.isActive()); }
        boolean matches(Slot s) { return slot == s && container == s.container && index == s.index
                && containerSlot == s.getContainerSlot() && x == s.x && y == s.y && active == s.isActive(); }
    }

    private static boolean interactiveItem(Item item) {
        // Bundle-like items override these vanilla click callbacks. Do not try to model their
        // internal inventories. Reflection examines declarations only, never invokes callbacks.
        for (var method : item.getClass().getMethods()) {
            if ((method.getName().equals("overrideStackedOnOther") || method.getName().equals("overrideOtherStackedOnMe"))
                    && method.getDeclaringClass() != Item.class) return true;
        }
        return false;
    }
}
