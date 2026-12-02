package dev.anya.inventoryflow.client;

import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Checks both the focus chain and child edit controls. A custom focused control is unsafe by default.
 * Private text fields in proprietary/modded screens are covered by the separate exact-screen deny rule.
 */
public final class TextFocusGuard {
    private TextFocusGuard() {}

    public static boolean blocks(Screen screen) {
        if (screen == null) return false;
        // The recipe book owns a private search EditBox outside the normal screen child tree.
        // Its public visibility accessor gives a conservative guard without reflecting into it.
        if (recipeBookOpen(screen)) return true;
        if (OverlayGuard.blocksMovement()) return true;
        GuiEventListener adapter = NativeScreenPolicy.owoAdapter(screen);
        if (NativeScreenPolicy.isExperimental(screen) && adapter == null) return true;
        Set<GuiEventListener> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        return inspect(screen, visited, 0, adapter);
    }

    public static boolean recipeBookOpen(Screen screen) {
        return screen != null && screen.getClass() == InventoryScreen.class
                && ((InventoryScreen) screen).getRecipeBookComponent().isVisible();
    }

    private static boolean inspect(GuiEventListener listener, Set<GuiEventListener> visited, int depth, GuiEventListener adapter) {
        if (listener == null) return false;
        if (listener == adapter) return NativeScreenPolicy.owoFocusBlocks(adapter);
        if (depth > 16 || visited.size() > 256) return true;
        if (!visited.add(listener)) return false;
        if (listener instanceof EditBox editBox && editBox.isFocused()) return true;
        if (listener instanceof ContainerEventHandler container) {
            GuiEventListener focused = container.getFocused();
            if (focused != null && focused != adapter && !(focused instanceof AbstractButton)
                    && !(focused instanceof ContainerEventHandler)) return true;
            if (inspect(focused, visited, depth + 1, adapter)) return true;
            for (GuiEventListener child : container.children()) {
                if (inspect(child, visited, depth + 1, adapter)) return true;
            }
        }
        return false;
    }
}
