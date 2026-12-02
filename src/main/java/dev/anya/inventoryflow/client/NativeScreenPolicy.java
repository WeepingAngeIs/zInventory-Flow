package dev.anya.inventoryflow.client;

import dev.anya.inventoryflow.config.FlowConfig;
import dev.anya.inventoryflow.mixin.ContainerScreenAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Optional, read-only bridges for the exact audited native versions. No native
 * packet, item, focus, slot or permission is written here. An absent API, other
 * version, other owner, popup or unfamiliar view declines Flow's controls.
 */
public final class NativeScreenPolicy {
    private static final String EXPERIMENTAL_MENU = "io.wispforest.accessories.menu.variants.AccessoriesExperimentalMenu";
    private static final String ORIGINAL_MENU = "io.wispforest.accessories.menu.variants.AccessoriesMenu";
    private static final String STORAGE_MENU = "dev.anya.storage.StoreMenu";
    private static final String OWO_ADAPTER = "io.wispforest.owo.ui.core.OwoUIAdapter";
    private static final String OWO_PARENT = "io.wispforest.owo.ui.core.ParentComponent";
    private static final String OWO_FOCUS = "io.wispforest.owo.ui.util.FocusHandler";
    private static final String ACCESSORIES_SLOT = FlowConfig.ACCESSORIES_EXPERIMENTAL + "$ExtendedSlotComponent";
    private static OwoAccess owo;
    private static boolean owoChecked;

    private NativeScreenPolicy() {}

    public static boolean isAccessories(Screen screen) {
        return screen != null && FlowConfig.accessoriesScreen(screen.getClass().getName());
    }

    public static boolean isExperimental(Screen screen) {
        return screen != null && screen.getClass().getName().equals(FlowConfig.ACCESSORIES_EXPERIMENTAL);
    }

    public static boolean isStorage(Screen screen) {
        return screen != null && screen.getClass().getName().equals(FlowConfig.STORAGE);
    }

    private static boolean version(String id, String expected) {
        return ModList.get().getModContainerById(id)
                .map(mod -> expected.equals(mod.getModInfo().getVersion().toString())).orElse(false);
    }

    public static boolean accessories(AbstractContainerScreen<?> screen) {
        Minecraft mc = Minecraft.getInstance();
        if (!isAccessories(screen) || mc.player == null || mc.screen != screen
                || mc.player.containerMenu != screen.getMenu() || mc.player.isCreative() || mc.player.isSpectator()
                || !version("accessories", "1.1.0-beta.53+1.21.1")
                || !version("owo", "0.12.15.5-beta.1+1.21")) return false;
        var menu = screen.getMenu();
        if (!menu.getClass().getName().equals(isExperimental(screen) ? EXPERIMENTAL_MENU : ORIGINAL_MENU)) return false;
        try {
            Object target = menu.getClass().getMethod("targetEntity").invoke(menu);
            return menu.getClass().getMethod("owner").invoke(menu) == mc.player
                    && (target == null || target == mc.player)
                    && Boolean.TRUE.equals(menu.getClass().getMethod("isValidMenu").invoke(menu));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    /** Used only to bind a real physical block opening; view flags arrive later. */
    public static boolean storagePair(AbstractContainerScreen<?> screen) {
        return isStorage(screen) && screen.getMenu().getClass().getName().equals(STORAGE_MENU)
                && version("anyastorage", "0.3.0-beta.9-camera");
    }

    public static boolean storageBlock(BlockState state) {
        return version("anyastorage", "0.3.0-beta.9-camera")
                && BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals("anyastorage:uwu_cube")
                && state.getBlock().getClass().getName().startsWith("dev.anya.storage.");
    }

    /** Physical cube view only. Search is guarded separately; drawers and remote views are denied. */
    public static boolean storageMovement(AbstractContainerScreen<?> screen) {
        Minecraft mc = Minecraft.getInstance();
        if (!storagePair(screen) || mc.player == null || mc.screen != screen
                || mc.player.containerMenu != screen.getMenu() || mc.player.isCreative() || mc.player.isSpectator()) return false;
        try {
            Object menu = screen.getMenu();
            return flag(menu, "cubeView") && flag(menu, "chestView") && flag(menu, "storageView")
                    && !flag(menu, "remoteOpening") && !flag(menu, "privateView") && !flag(menu, "showsTabletIntro")
                    && !flag(menu, "backpackView") && !flag(menu, "accessView") && !flag(menu, "localRoomPanel")
                    && !flag(screen, "chestDrawerOpen");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    private static boolean flag(Object target, String method) throws ReflectiveOperationException {
        Object result = target.getClass().getMethod(method).invoke(target);
        if (!(result instanceof Boolean value)) throw new ReflectiveOperationException("Unexpected native boolean API");
        return value;
    }

    /** Arrow/Tab/Enter keys belong to native navigation even after a movement remap. */
    public static boolean reservedMovementKey(Screen screen, int key) {
        return (isAccessories(screen) || isStorage(screen)) && (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN
                || key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_TAB
                || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER);
    }

    /** A recognized adapter may be inspected; no other listener receives this exception. */
    static GuiEventListener owoAdapter(Screen screen) {
        if (!(screen instanceof AbstractContainerScreen<?> container) || !isExperimental(screen) || !accessories(container)) return null;
        GuiEventListener found = null;
        for (GuiEventListener child : screen.children()) {
            if (!child.getClass().getName().equals(OWO_ADAPTER)) continue;
            if (found != null) return null;
            found = child;
        }
        return found != null && screen.getFocused() == found ? found : null;
    }

    static boolean owoFocusBlocks(GuiEventListener adapter) {
        try {
            OwoAccess access = owoAccess();
            Object root = access.root().get(adapter);
            Object handler = access.focusHandler().invoke(root);
            // All focused native components, including unknown/custom text widgets,
            // own their keyboard input. We never clear or redirect their focus.
            return handler == null || access.focused().invoke(handler) != null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return true;
        }
    }

    static boolean owoPointerIsSlot(Screen screen, Slot slot, double x, double y) {
        return slot != null && RegionPolicy.plain(slot) && owoComponentIsSlot(screen, slot, x, y);
    }

    /** A native-relative negative coordinate is safe only for a visible real player slot. */
    static boolean renderedPlayerSlot(AbstractContainerScreen<?> screen, Slot slot) {
        Minecraft mc = Minecraft.getInstance();
        if (!isExperimental(screen) || !accessories(screen) || mc.player == null
                || slot.container != mc.player.getInventory() || slot.getContainerSlot() < 9 || slot.getContainerSlot() >= 36
                || slot.index < 0 || slot.index >= screen.getMenu().slots.size()
                || screen.getMenu().slots.get(slot.index) != slot) return false;
        ContainerScreenAccess origin = (ContainerScreenAccess) screen;
        long x = (long) origin.flow$leftPos() + slot.x, y = (long) origin.flow$topPos() + slot.y;
        return x >= 0 && y >= 0 && x + 16 <= screen.width && y + 16 <= screen.height
                && owoComponentIsSlot(screen, slot, x + 8, y + 8);
    }

    private static boolean owoComponentIsSlot(Screen screen, Slot slot, double x, double y) {
        GuiEventListener adapter = owoAdapter(screen);
        if (adapter == null || slot == null) return false;
        for (GuiEventListener child : screen.children()) {
            if (child != adapter && child.isMouseOver(x, y)) return false;
        }
        try {
            OwoAccess access = owoAccess();
            Object child = access.childAt().invoke(access.root().get(adapter), (int) x, (int) y);
            // childAt returns the topmost leaf: a popup, label or button over a
            // slot fails this identity check rather than being clicked through.
            return child != null && child.getClass().getName().equals(ACCESSORIES_SLOT)
                    && access.slot().invoke(child) == slot;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    private static OwoAccess owoAccess() throws ReflectiveOperationException {
        if (!owoChecked) {
            owoChecked = true;
            ClassLoader loader = NativeScreenPolicy.class.getClassLoader();
            Class<?> adapter = Class.forName(OWO_ADAPTER, false, loader);
            Class<?> parent = Class.forName(OWO_PARENT, false, loader);
            Class<?> focus = Class.forName(OWO_FOCUS, false, loader);
            Class<?> component = Class.forName(ACCESSORIES_SLOT, false, loader);
            owo = new OwoAccess(adapter.getField("rootComponent"), parent.getMethod("focusHandler"),
                    focus.getMethod("focused"), parent.getMethod("childAt", int.class, int.class), component.getMethod("slot"));
        }
        if (owo == null) throw new ReflectiveOperationException("Native UI bridge unavailable");
        return owo;
    }

    private record OwoAccess(Field root, Method focusHandler, Method focused, Method childAt, Method slot) {}
}
