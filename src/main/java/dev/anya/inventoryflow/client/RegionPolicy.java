package dev.anya.inventoryflow.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Exact audited screen/menu pairs only. No subclass guesses or custom-slot opt-in. */
public final class RegionPolicy {
    private RegionPolicy() {}

    public record Regions(List<Slot> main, List<Slot> hotbar, List<Slot> container) {
        public Regions { main = List.copyOf(main); hotbar = List.copyOf(hotbar); container = List.copyOf(container); }
        public List<Slot> all() {
            List<Slot> slots = new ArrayList<>(container); slots.addAll(main); slots.addAll(hotbar); return List.copyOf(slots);
        }
        public List<Slot> sortRegion(Slot hovered) {
            if (main.contains(hovered)) return main;
            if (container.contains(hovered)) return container;
            return List.of(); // hotbar is deliberately protected from sorting
        }
        public List<Slot> opposite(Slot hovered) {
            if (container.contains(hovered)) { List<Slot> p = new ArrayList<>(main); p.addAll(hotbar); return p; }
            if (!main.contains(hovered) && !hotbar.contains(hovered)) return List.of();
            if (!container.isEmpty()) return container;
            return main.contains(hovered) ? hotbar : main;
        }
    }

    public static Regions resolve(AbstractContainerScreen<?> screen) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator() || mc.player.isCreative()
                || mc.player.containerMenu != screen.getMenu()) return null;
        if (NativeScreenPolicy.isAccessories(screen)) return accessoriesPlayerSlots(screen);
        if (!ContainerOriginGuard.accepts(screen)) return null;
        AbstractContainerMenu menu = screen.getMenu();
        int containerSize;
        if (screen.getClass() == InventoryScreen.class && menu.getClass() == InventoryMenu.class) containerSize = 0;
        else if (screen.getClass() == ContainerScreen.class && menu.getClass() == ChestMenu.class) {
            int rows = ((ChestMenu) menu).getRowCount();
            if (rows < 1 || rows > 6) return null;
            containerSize = rows * 9;
        } else if (screen.getClass() == HopperScreen.class && menu.getClass() == HopperMenu.class) containerSize = 5;
        else if (screen.getClass() == DispenserScreen.class && menu.getClass() == DispenserMenu.class) containerSize = 9;
        else return null;
        if (menu.slots.size() != (containerSize == 0 ? 46 : containerSize + 36)) return null;
        Inventory inventory = mc.player.getInventory();
        List<Slot> main = new ArrayList<>(), hotbar = new ArrayList<>(), container = new ArrayList<>();
        boolean[] playerIndices = new boolean[36];
        Object backing = containerSize == 0 ? null : menu.slots.getFirst().container;
        for (int position = 0; position < menu.slots.size(); position++) {
            Slot slot = menu.slots.get(position);
            if (slot.index != position) return null;
            if (slot.container == inventory && slot.getContainerSlot() >= 0 && slot.getContainerSlot() < 36) {
                if (!plain(slot) || playerIndices[slot.getContainerSlot()]) return null;
                playerIndices[slot.getContainerSlot()] = true;
                (slot.getContainerSlot() < 9 ? hotbar : main).add(slot);
            } else if (slot.index >= 0 && slot.index < containerSize) {
                if (!plain(slot) || slot.container == inventory || slot.container != backing
                        || slot.getContainerSlot() != position) return null;
                container.add(slot);
            }
        }
        if (main.size() != 27 || hotbar.size() != 9 || container.size() != containerSize) return null;
        return new Regions(main, hotbar, container);
    }

    private static Regions accessoriesPlayerSlots(AbstractContainerScreen<?> screen) {
        if (!NativeScreenPolicy.accessories(screen)) return null;
        var inventory = Minecraft.getInstance().player.getInventory();
        List<Slot> main = new ArrayList<>();
        boolean[] indices = new boolean[36];
        var slots = screen.getMenu().slots;
        if (slots.size() < 36 || slots.size() > 512) return null;
        for (int position = 0; position < slots.size(); position++) {
            Slot slot = slots.get(position);
            if (slot.index != position) return null;
            if (slot.container != inventory || slot.getContainerSlot() < 9 || slot.getContainerSlot() >= 36) continue;
            int index = slot.getContainerSlot();
            if (!plain(slot) || indices[index]) return null;
            indices[index] = true;
            main.add(slot);
        }
        // Only the complete, ordinary 27-slot main inventory. Hotbar, crafting,
        // armor, offhand, accessories and every proxy/custom slot stay outside.
        return main.size() == 27 ? new Regions(main, List.of(), List.of()) : null;
    }

    public static boolean plain(Slot slot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || slot == null || slot.getClass() != Slot.class || !slot.isActive() || slot.isFake()
                || !slot.mayPickup(mc.player) || !slot.allowModification(mc.player)) return false;
        // owo positions slots relative to the vanilla GUI origin; a visible
        // ordinary slot can therefore have a negative relative coordinate.
        // Only the audited native screen gets a rendered-identity check instead.
        if (mc.screen instanceof AbstractContainerScreen<?> screen && NativeScreenPolicy.isExperimental(screen))
            return NativeScreenPolicy.renderedPlayerSlot(screen, slot);
        return slot.x >= 0 && slot.y >= 0;
    }

    public static boolean accepts(Slot slot, ItemStack stack) {
        return plain(slot) && (stack.isEmpty() || slot.mayPlace(stack) && slot.getMaxStackSize(stack) >= stack.getCount());
    }
}
