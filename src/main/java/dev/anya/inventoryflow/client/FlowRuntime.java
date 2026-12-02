package dev.anya.inventoryflow.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.anya.inventoryflow.config.FlowConfig;
import dev.anya.inventoryflow.core.ClickPlanner;
import dev.anya.inventoryflow.core.ClickPlanner.*;
import dev.anya.inventoryflow.mixin.ContainerScreenAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class FlowRuntime {
    private static final FlowRuntime INSTANCE = new FlowRuntime();
    public static FlowRuntime get() { return INSTANCE; }
    private final ClickExecutor executor = new ClickExecutor();
    private final ArrayDeque<Intent> intents = new ArrayDeque<>();
    private AbstractContainerScreen<?> gestureScreen;
    private Slot initialSlot, lastDragSlot, wheelSlot;
    private int gestureButton = -1;
    private boolean shiftGesture, heldPending, dragged;
    private double wheelRemainder;
    private Method ciTick;
    private boolean ciInitialized;
    private int statusTicks;
    private int blockedReleases;

    private FlowRuntime() {}
    public ClickExecutor executor() { return executor; }

    private boolean eligible(AbstractContainerScreen<?> screen, Slot slot) {
        Minecraft mc = Minecraft.getInstance();
        RegionPolicy.Regions regions = RegionPolicy.resolve(screen);
        return mc.screen == screen && mc.isWindowActive() && regions != null && regions.all().contains(slot)
                && FlowConfig.get().itemsEnabledFor(screen) && !TextFocusGuard.blocks(screen)
                && !OverlayGuard.oldMouseControllerPresent();
    }

    public boolean sortAt(AbstractContainerScreen<?> screen, Slot slot) {
        if (NativeScreenPolicy.isAccessories(screen) || !FlowConfig.get().sortEnabled || !eligible(screen, slot)) return false;
        if (executor.isBusy() || !intents.isEmpty()) { cancel("cancelled by sort key"); return true; }
        RegionPolicy.Regions regions = RegionPolicy.resolve(screen);
        List<Slot> target = regions.sortRegion(slot);
        if (target.isEmpty()) { executor.note("Hotbar is protected from sorting"); return true; }
        if (!screen.getMenu().getCarried().isEmpty()) { executor.note("Place the held stack before sorting"); return true; }
        clearGesture();
        executor.start(screen, target, ClickPlanner::sort, regions.container().contains(slot) ? "Sorting container" : "Sorting main inventory");
        statusTicks = 120;
        return true;
    }

    public boolean scrollAt(AbstractContainerScreen<?> screen, Slot slot, double delta) {
        if (NativeScreenPolicy.isAccessories(screen) || !FlowConfig.get().scrollEnabled || !eligible(screen, slot) || !Double.isFinite(delta)) return false;
        if (!executor.isBusy() && intents.isEmpty()) executor.note("Ready");
        if (!screen.getMenu().getCarried().isEmpty()) { executor.note("Place the held stack before wheel transfer"); return true; }
        if (executor.isBusy() && intents.isEmpty() && gestureScreen == null && !executor.lastStatus().startsWith("Wheel")) return true;
        if (wheelSlot != slot) { wheelSlot = slot; wheelRemainder = 0; }
        wheelRemainder += FlowConfig.get().reverseScroll ? -delta : delta;
        int count = (int) Math.min(8, Math.floor(Math.abs(wheelRemainder)));
        if (count == 0) return true;
        boolean pull = wheelRemainder > 0;
        wheelRemainder -= Math.copySign(count, wheelRemainder);
        wheelRemainder = Math.max(-8, Math.min(8, wheelRemainder));
        if (slot.getItem().isEmpty()) return true;
        for (int i = 0; i < count; i++) enqueue(new Intent(screen, slot, pull ? Kind.PULL : Kind.PUSH, slot.getItem().copy(), false));
        processIntents();
        return true;
    }

    public boolean beginDrag(AbstractContainerScreen<?> screen, Slot slot, int button, boolean shift) {
        if (shift && NativeScreenPolicy.isAccessories(screen)) return false; // native quick-move has equipment semantics
        if (!FlowConfig.get().dragEnabled || (button != 0 && button != 1) || !eligible(screen, slot)) return false;
        if (executor.isBusy() || !intents.isEmpty()) return true;
        if (!executor.canPlan(screen, RegionPolicy.resolve(screen).all())) return false;
        executor.note("Ready");
        clearGesture();
        gestureScreen = screen; initialSlot = slot; lastDragSlot = slot; gestureButton = button; shiftGesture = shift;
        boolean held = !screen.getMenu().getCarried().isEmpty();
        if (shift && button == 0 && !held) {
            enqueue(new Intent(screen, slot, Kind.MOVE_STACK, slot.getItem().copy(), true));
        } else if (button == 0 && held) {
            heldPending = true; // tap deposits normally; dragging instead gathers matching items
        } else {
            RegionPolicy.Regions regions = RegionPolicy.resolve(screen);
            List<Slot> region = regions.all(); int index = region.indexOf(slot);
            boolean started = executor.start(screen, region, s -> button == 1 && held
                    ? ClickPlanner.distribute(s, index) : ClickPlanner.singleClick(s, index, button), "Drag start");
            if (!started) { clearGesture(); return false; }
        }
        processIntents();
        return true;
    }

    public boolean dragOver(AbstractContainerScreen<?> screen, Slot slot) {
        if (gestureScreen != screen || gestureButton < 0) return false;
        if (!eligible(screen, slot) || slot == lastDragSlot) return true;
        if (!dragged && heldPending) {
            enqueue(new Intent(screen, initialSlot, Kind.GATHER, initialSlot.getItem().copy(), true));
        }
        dragged = true; heldPending = false; lastDragSlot = slot;
        Kind kind = shiftGesture && gestureButton == 0 ? Kind.MOVE_STACK : gestureButton == 1 ? Kind.DISTRIBUTE : Kind.GATHER;
        enqueue(new Intent(screen, slot, kind, slot.getItem().copy(), true));
        processIntents();
        return true;
    }

    public void endDrag() {
        if (gestureScreen != null && heldPending && !dragged && eligible(gestureScreen, initialSlot)) {
            enqueue(new Intent(gestureScreen, initialSlot, Kind.TAP, initialSlot.getItem().copy(), true));
        }
        clearGesture(); processIntents();
    }

    private void enqueue(Intent intent) {
        if (intents.size() >= 32) { executor.note("Gesture queue is full; release and try again"); return; }
        intents.addLast(intent);
    }

    private void processIntents() {
        if (executor.isBusy() || intents.isEmpty()) return;
        if (executor.lastStatus().startsWith("Stopped:")) { intents.clear(); clearGesture(); return; }
        Intent intent = intents.removeFirst();
        if (!eligible(intent.screen, intent.slot)) { intents.clear(); clearGesture(); return; }
        ItemStack now = intent.slot.getItem();
        if (intent.strict && !ItemStack.matches(now, intent.observed)
                || !intent.strict && !now.isEmpty() && !ItemStack.isSameItemSameComponents(now, intent.observed)) {
            cancel("gesture target changed"); return;
        }
        RegionPolicy.Regions regions = RegionPolicy.resolve(intent.screen);
        List<Slot> all = regions.all(); int target = all.indexOf(intent.slot);
        List<Integer> opposite = regions.opposite(intent.slot).stream().map(all::indexOf).toList();
        executor.start(intent.screen, all, state -> switch (intent.kind) {
            case TAP -> ClickPlanner.singleClick(state, target, 0);
            case GATHER -> ClickPlanner.gather(state, target);
            case DISTRIBUTE -> ClickPlanner.distribute(state, target);
            case MOVE_STACK -> moveWhole(state, target, opposite);
            case PUSH -> transfer(state, target, opposite, false);
            case PULL -> transfer(state, target, opposite, true);
        }, intent.kind == Kind.PULL || intent.kind == Kind.PUSH ? "Wheel transfer" : "Drag transfer");
        statusTicks = 120;
    }

    private static Plan transfer(Snapshot state, int target, List<Integer> opposite, boolean pull) {
        if (!state.cursor().isEmpty() || state.slots().get(target).isEmpty()) return new Plan(state, List.of());
        List<Integer> search = new ArrayList<>(opposite);
        if (pull) Collections.reverse(search); // Unyielding's LAST_TO_FIRST pull preference
        // Prefer a compatible partial stack before claiming an empty destination.
        if (!pull) search.sort(java.util.Comparator.comparing(i -> state.slots().get(i).isEmpty()));
        for (int other : search) {
            if (pull && (state.slots().get(other).isEmpty()
                    || !state.slots().get(other).key().equals(state.slots().get(target).key()))) continue;
            Plan plan = ClickPlanner.transferOne(state, pull ? other : target, pull ? target : other);
            if (!plan.isEmpty()) return plan;
        }
        return new Plan(state, List.of());
    }

    private static Plan moveWhole(Snapshot initial, int source, List<Integer> opposite) {
        if (!initial.cursor().isEmpty() || initial.slots().get(source).isEmpty()) return new Plan(initial, List.of());
        List<Integer> search = new ArrayList<>(opposite);
        search.sort(java.util.Comparator.comparing(i -> initial.slots().get(i).isEmpty()));
        List<Step> steps = new ArrayList<>(); Snapshot current = initial;
        for (int destination : search) {
            Plan part = ClickPlanner.moveStack(current, source, destination); steps.addAll(part.steps()); current = part.result();
            if (current.slots().get(source).isEmpty()) break;
        }
        return new Plan(initial, steps);
    }

    public void cancel(String reason) { executor.cancel(reason); intents.clear(); clearGesture(); wheelSlot = null; wheelRemainder = 0; }
    private void clearGesture() { gestureScreen = null; initialSlot = lastDragSlot = null; gestureButton = -1; heldPending = dragged = shiftGesture = false; }

    public void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (gestureScreen != null && (mc.screen != gestureScreen || !mc.isWindowActive())) cancel("screen or focus changed");
        executor.tick(); processIntents();
        if (statusTicks > 0) statusTicks--;
        if (FlowKeys.SETTINGS.consumeClick() && mc.screen == null) openSettings(null);
        if (Boolean.getBoolean("inventoryflow.ci")) {
            try {
                if (!ciInitialized) {
                    String driver = Boolean.getBoolean("inventoryflow.ci.compat") ? "CompatCiHarness" : "CiHarness";
                    ciTick = Class.forName("dev.anya.inventoryflow.client." + driver).getMethod("tick"); ciInitialized = true;
                }
                ciTick.invoke(null);
            } catch (ReflectiveOperationException e) { throw new IllegalStateException("Hosted test harness failed", e); }
        }
    }

    private Slot hovered(Screen screen, double x, double y) {
        if (!(screen instanceof AbstractContainerScreen<?> container) || OverlayGuard.blocksPointer(x, y)) return null;
        Slot slot = ((ContainerScreenAccess) container).flow$findSlot(x, y);
        if (NativeScreenPolicy.isExperimental(screen)) {
            return NativeScreenPolicy.owoPointerIsSlot(screen, slot, x, y) ? slot : null;
        }
        for (var child : screen.children()) if (child.isMouseOver(x, y)) return null;
        return slot;
    }

    public void mousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        Slot slot = hovered(event.getScreen(), event.getMouseX(), event.getMouseY());
        if (slot == null || !(event.getScreen() instanceof AbstractContainerScreen<?> screen)) return;
        if (FlowKeys.SORT.isActiveAndMatches(InputConstants.Type.MOUSE.getOrCreate(event.getButton()))) {
            if (sortAt(screen, slot)) event.setCanceled(true);
        } else if (beginDrag(screen, slot, event.getButton(), Screen.hasShiftDown())) event.setCanceled(true);
    }

    /** Must precede vanilla/overlay handlers: outside clicks must not drop a temporary cursor. */
    public void busyMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (executor.isBusy() || !intents.isEmpty()) {
            cancel("competing click; click again to continue manually");
            if (event.getButton() >= 0 && event.getButton() < 8) blockedReleases |= 1 << event.getButton();
            event.setCanceled(true); statusTicks = 160;
        }
    }

    public void mouseDragged(ScreenEvent.MouseDragged.Pre event) {
        if (gestureScreen != event.getScreen()) return;
        Slot slot = hovered(event.getScreen(), event.getMouseX(), event.getMouseY());
        if (slot != null) dragOver(gestureScreen, slot);
        event.setCanceled(true);
    }

    public void mouseReleased(ScreenEvent.MouseButtonReleased.Pre event) {
        if (event.getButton() >= 0 && event.getButton() < 8 && (blockedReleases & 1 << event.getButton()) != 0) {
            blockedReleases &= ~(1 << event.getButton()); event.setCanceled(true); return;
        }
        if (gestureScreen == event.getScreen() && event.getButton() == gestureButton) { endDrag(); event.setCanceled(true); }
    }

    public void mouseScrolled(ScreenEvent.MouseScrolled.Pre event) {
        Slot slot = hovered(event.getScreen(), event.getMouseX(), event.getMouseY());
        if (slot != null && event.getScreen() instanceof AbstractContainerScreen<?> screen
                && scrollAt(screen, slot, event.getScrollDeltaY())) event.setCanceled(true);
    }

    public void keyPressed(ScreenEvent.KeyPressed.Pre event) {
        // Unknown/custom text controls are never an invitation to intercept a letter binding.
        if (!FlowConfig.SUPPORTED_SCREENS.containsKey(event.getScreen().getClass().getName())) return;
        if (TextFocusGuard.blocks(event.getScreen())) return;
        InputConstants.Key key = InputConstants.getKey(event.getKeyCode(), event.getScanCode());
        if (FlowKeys.SETTINGS.isActiveAndMatches(key)) { openSettings(event.getScreen()); event.setCanceled(true); return; }
        Minecraft mc = Minecraft.getInstance();
        if (event.getScreen() instanceof AbstractContainerScreen<?> screen) {
            double x = mc.mouseHandler.xpos() * screen.width / mc.getWindow().getScreenWidth();
            double y = mc.mouseHandler.ypos() * screen.height / mc.getWindow().getScreenHeight();
            Slot slot = hovered(screen, x, y);
            if (slot != null && FlowKeys.SORT.isActiveAndMatches(key) && sortAt(screen, slot)) { event.setCanceled(true); return; }
            if (executor.isBusy() && event.getKeyCode() != GLFW.GLFW_KEY_ESCAPE
                    && !mc.options.keyInventory.matches(event.getKeyCode(), event.getScanCode())) {
                // Hotbar swap/drop/quick-craft shortcuts must not race an outstanding transaction.
                event.setCanceled(true);
            }
        }
    }

    public void closing(ScreenEvent.Closing event) { cancel("menu closed"); }
    public void opening(ScreenEvent.Opening event) { if (Minecraft.getInstance().screen != event.getNewScreen()) cancel("screen changed"); }

    public void init(ScreenEvent.Init.Post event) {
        if (event.getScreen().getClass() == PauseScreen.class) {
            event.addListener(Button.builder(Component.literal("Inventory Flow"), b -> openSettings(event.getScreen()))
                    .bounds(4, event.getScreen().height - 24, 112, 20).build());
        }
    }

    public void render(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?>) || (!executor.isBusy() && statusTicks <= 0)) return;
        String text = executor.lastStatus();
        if (executor.isBusy()) text += " " + executor.completedClicks() + "/" + executor.totalClicks() + " · Esc stops";
        var mc = Minecraft.getInstance();
        String clipped = mc.font.plainSubstrByWidth(text, Math.max(10, event.getScreen().width - 12));
        event.getGuiGraphics().drawString(mc.font, clipped, 6, event.getScreen().height - 12, 0xD8C7FF, true);
    }

    public void openSettings(Screen previous) {
        cancel("settings opened"); MovementController.releaseAll();
        Minecraft mc = Minecraft.getInstance();
        if (previous instanceof AbstractContainerScreen<?> && mc.player != null) {
            mc.player.closeContainer(); previous = null;
        }
        mc.setScreen(new FlowSettingsScreen(previous));
    }

    private enum Kind { TAP, GATHER, DISTRIBUTE, MOVE_STACK, PUSH, PULL }
    private record Intent(AbstractContainerScreen<?> screen, Slot slot, Kind kind, ItemStack observed, boolean strict) {}
}
