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
        Set<GuiEventListener> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        return inspect(screen, visited, 0);
    }

    public static boolean recipeBookOpen(Screen screen) {
        return screen != null && screen.getClass() == InventoryScreen.class
                && ((InventoryScreen) screen).getRecipeBookComponent().isVisible();
    }

    private static boolean inspect(GuiEventListener listener, Set<GuiEventListener> visited, int depth) {
        if (listener == null) return false;
        if (depth > 16 || visited.size() > 256) return true;
        if (!visited.add(listener)) return false;
        if (listener instanceof EditBox editBox && editBox.isFocused()) return true;
        if (listener instanceof ContainerEventHandler container) {
            GuiEventListener focused = container.getFocused();
            if (focused != null && !(focused instanceof AbstractButton)
                    && !(focused instanceof ContainerEventHandler)) return true;
            if (inspect(focused, visited, depth + 1)) return true;
            for (GuiEventListener child : container.children()) {
                if (inspect(child, visited, depth + 1)) return true;
            }
        }
        return false;
    }
}
