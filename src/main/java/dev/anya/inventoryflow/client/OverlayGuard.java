package dev.anya.inventoryflow.client;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.neoforged.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;

/** Optional, read-only bridges. Failed or unrecognized overlay inspection denies automation. */
public final class OverlayGuard {
    private OverlayGuard() {}
    private static boolean loaded(String id) { return ModList.get().isLoaded(id); }

    public static boolean blocksMovement() {
        if (loaded("invmove") || loaded("roughlyenoughitems") || loaded("rei")) return true;
        try {
            if (loaded("emi") && (boolean) Class.forName("dev.emi.emi.api.EmiApi").getMethod("isSearchFocused").invoke(null)) return true;
            if (loaded("jei")) {
                Object runtime = jeiRuntime();
                if (runtime == null) return true;
                Object overlay = call(runtime, "getIngredientListOverlay");
                String kind = overlay.getClass().getName();
                if (kind.equals("dev.emi.emi.jemi.runtime.JemiIngredientListOverlay")) {
                    if (!loaded("emi")) return true;
                } else if (!kind.equals("mezz.jei.library.gui.IngredientListOverlayDummy")
                        && !kind.equals("mezz.jei.gui.overlay.IngredientListOverlay")) return true;
                if ((boolean) call(overlay, "hasKeyboardFocus")) return true;
            }
            return false;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unsupported) { return true; }
    }

    public static boolean oldMouseControllerPresent() { return loaded("mousetweaks"); }

    public static boolean blocksPointer(double x, double y) {
        if (oldMouseControllerPresent() || loaded("roughlyenoughitems") || loaded("rei")) return true;
        try {
            if (loaded("emi") && emiPointer(x, y)) return true;
            if (loaded("jei")) {
                Object runtime = jeiRuntime();
                if (runtime == null) return true;
                Object ingredients = call(runtime, "getIngredientListOverlay");
                Object bookmarks = call(runtime, "getBookmarkOverlay");
                if (jeiPointer(ingredients, x, y, false) || jeiPointer(bookmarks, x, y, true)) return true;
            }
            return false;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unsupported) { return true; }
    }

    private static boolean emiPointer(double x, double y) throws ReflectiveOperationException {
        Class<?> manager = Class.forName("dev.emi.emi.screen.EmiScreenManager");
        if (manager.getMethod("getHoveredPanel", int.class, int.class).invoke(null, (int)x, (int)y) != null) return true;
        Object interaction = Class.forName("dev.emi.emi.api.EmiApi")
                .getMethod("getHoveredStack", int.class, int.class, boolean.class).invoke(null, (int)x, (int)y, false);
        if (!(boolean) call(interaction, "isEmpty")) return true;
        for (String field : new String[]{"search", "emi", "tree"}) if (widgetHover(manager.getField(field).get(null), x, y)) return true;
        Class<?> side = Class.forName("dev.emi.emi.config.SidebarSide");
        Method panelFor = manager.getMethod("getPanelFor", side);
        for (Object value : side.getEnumConstants()) {
            Object panel = panelFor.invoke(null, value);
            if (panel == null) continue;
            for (String field : new String[]{"pageLeft", "pageRight", "cycle"}) {
                if (widgetHover(panel.getClass().getField(field).get(panel), x, y)) return true;
            }
        }
        return false;
    }

    private static Object jeiRuntime() throws ReflectiveOperationException {
        Object optional = Class.forName("mezz.jei.common.Internal").getMethod("getOptionalJeiRuntime").invoke(null);
        return ((Optional<?>) optional).orElse(null);
    }

    private static boolean jeiPointer(Object overlay, double x, double y, boolean bookmark) throws ReflectiveOperationException {
        String name = overlay.getClass().getName();
        if (name.equals("dev.emi.emi.jemi.runtime." + (bookmark ? "JemiBookmarkOverlay" : "JemiIngredientListOverlay"))) return !loaded("emi");
        if (name.equals("mezz.jei.library.gui." + (bookmark ? "BookmarkOverlayDummy" : "IngredientListOverlayDummy"))) return false;
        String expected = bookmark ? "mezz.jei.gui.overlay.bookmarks.BookmarkOverlay" : "mezz.jei.gui.overlay.IngredientListOverlay";
        if (!name.equals(expected)) return true;
        // This field bridge is for the actual 19.56 layout. Any missing field is a hard deny.
        for (String field : bookmark ? new String[]{"bookmarkButton", "historyButton"} : new String[]{"searchField", "configButton"})
            if (widgetHover(field(overlay, field), x, y)) return true;
        Object contents = field(overlay, "contents");
        if (areaContains(call(contents, "getBackgroundArea"), x, y)) return true;
        Object history = field(overlay, "lookupHistoryOverlay");
        return history != null && areaContains(call(history, "getArea"), x, y);
    }

    private static Object field(Object object, String name) throws ReflectiveOperationException {
        Field field = object.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(object);
    }
    private static Object call(Object object, String method) throws ReflectiveOperationException { return object.getClass().getMethod(method).invoke(object); }
    private static boolean widgetHover(Object widget, double x, double y) throws ReflectiveOperationException {
        if (widget == null) return false;
        if (widget instanceof GuiEventListener listener) return listener.isMouseOver(x, y);
        return (boolean) widget.getClass().getMethod("isMouseOver", double.class, double.class).invoke(widget, x, y);
    }
    private static boolean areaContains(Object area, double x, double y) throws ReflectiveOperationException {
        return area != null && (boolean) area.getClass().getMethod("contains", double.class, double.class).invoke(area, x, y);
    }
}
