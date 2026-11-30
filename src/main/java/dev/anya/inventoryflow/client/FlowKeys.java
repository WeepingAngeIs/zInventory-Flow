package dev.anya.inventoryflow.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** Both mappings are exposed through Minecraft's normal key-binding page. */
public final class FlowKeys {
    public static final KeyMapping SORT = new KeyMapping("key.inventoryflow.sort", KeyConflictContext.GUI,
            InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_MIDDLE, "key.categories.inventoryflow");
    public static final KeyMapping SETTINGS = new KeyMapping("key.inventoryflow.settings", KeyConflictContext.UNIVERSAL,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.inventoryflow");

    private FlowKeys() {}

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(SORT);
        event.register(SETTINGS);
    }
}
