package dev.anya.inventoryflow.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.anya.inventoryflow.config.FlowConfig;
import dev.anya.inventoryflow.mixin.ToggleKeyMappingAccess;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ToggleKeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.Input;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import org.lwjgl.glfw.GLFW;

/** Optional movement; no gameplay clicks or key-press events are generated. */
public final class MovementController {
    private static Screen lastScreen;
    private static boolean maintainedSneak;
    private static boolean ownedInput;
    private static boolean wasAllowed;

    private MovementController() {}

    public static void onClientTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != lastScreen) {
            // Capture before clearing: the pack's normal sneak setting is "Maintain".
            boolean openingSneak = mc.player != null && mc.player.input != null && mc.player.input.shiftKeyDown;
            if (ownedInput || wasAllowed) releaseAll();
            maintainedSneak = openingSneak && lastScreen == null && mc.screen != null;
            lastScreen = mc.screen;
        }
        boolean allowed = allows(mc);
        if (!allowed && (ownedInput || wasAllowed)) {
            releaseAll();
            maintainedSneak = false;
        }
        wasAllowed = allowed;
        if (allowed) releaseGameplayActions(mc);
    }

    public static void onMovementInput(MovementInputUpdateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getEntity() != mc.player) return;
        if (!allows(mc)) {
            if (ownedInput || wasAllowed) {
                clear(event.getInput());
                releaseAll();
                maintainedSneak = false;
            }
            ownedInput = false;
            return;
        }

        Input input = event.getInput();
        input.up = physicallyDown(mc, mc.options.keyUp);
        input.down = physicallyDown(mc, mc.options.keyDown);
        input.left = physicallyDown(mc, mc.options.keyLeft);
        input.right = physicallyDown(mc, mc.options.keyRight);
        input.forwardImpulse = axis(input.up, input.down);
        input.leftImpulse = axis(input.left, input.right);
        input.jumping = physicallyDown(mc, mc.options.keyJump);
        input.shiftKeyDown = mc.player.getAbilities().flying
                ? physicallyDown(mc, mc.options.keyShift) : maintainedSneak;
        if (input.shiftKeyDown) {
            input.forwardImpulse *= 0.3F;
            input.leftImpulse *= 0.3F;
        }
        // Holding sprint uses the currently mapped Minecraft sprint key; toggle settings are not modified.
        boolean sprint = physicallyDown(mc, mc.options.keySprint) && input.up && !input.down
                && !input.shiftKeyDown && !mc.player.isUsingItem()
                && (mc.player.getFoodData().getFoodLevel() > 6 || mc.player.getAbilities().mayfly);
        mc.player.setSprinting(sprint);
        releaseGameplayActions(mc);
        ownedInput = true;
    }

    public static void releaseAll() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            if (mc.player.input != null) clear(mc.player.input);
            if (ownedInput) mc.player.setSprinting(false);
        }
        if (mc.options != null) {
            for (KeyMapping key : new KeyMapping[]{mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft,
                    mc.options.keyRight, mc.options.keyJump, mc.options.keyShift, mc.options.keySprint}) {
                if (key instanceof ToggleKeyMapping toggle) ((ToggleKeyMappingAccess) toggle).flow$reset();
                else key.setDown(false);
                while (key.consumeClick()) { /* Discard buffered movement on a screen boundary. */ }
            }
            releaseGameplayActions(mc);
        }
        ownedInput = false;
        maintainedSneak = false;
        wasAllowed = false;
    }

    private static boolean allows(Minecraft mc) {
        return mc.screen != null && mc.player != null && mc.level != null && mc.player.isAlive()
                && !mc.player.isPassenger() && mc.isWindowActive() && !mc.isPaused()
                && mc.screen instanceof AbstractContainerScreen<?> container
                && (NativeScreenPolicy.accessories(container) || ContainerOriginGuard.accepts(container)
                    && (!NativeScreenPolicy.isStorage(container) || NativeScreenPolicy.storageMovement(container)))
                && FlowConfig.get().movementEnabledFor(mc.screen) && !TextFocusGuard.blocks(mc.screen);
    }

    /** Returns false for mouse/scancode movement bindings to avoid consuming inventory gestures. */
    private static boolean physicallyDown(Minecraft mc, KeyMapping binding) {
        InputConstants.Key key = binding.getKey();
        if (key.getType() != InputConstants.Type.KEYSYM || key.getValue() == GLFW.GLFW_KEY_UNKNOWN) return false;
        if (NativeScreenPolicy.reservedMovementKey(mc.screen, key.getValue())) return false;
        if (key.equals(mc.options.keyAttack.getKey()) || key.equals(mc.options.keyUse.getKey())
                || key.equals(mc.options.keyDrop.getKey())) return false;
        if (!binding.getKeyModifier().isActive(binding.getKeyConflictContext())) return false;
        return InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getValue());
    }

    private static float axis(boolean positive, boolean negative) {
        return positive == negative ? 0.0F : positive ? 1.0F : -1.0F;
    }

    private static void clear(Input input) {
        input.up = input.down = input.left = input.right = false;
        input.jumping = input.shiftKeyDown = false;
        input.forwardImpulse = input.leftImpulse = 0;
    }

    private static void releaseGameplayActions(Minecraft mc) {
        // Inventory screens must never leak held attack/use/drop actions into the world.
        for (KeyMapping key : new KeyMapping[]{mc.options.keyAttack, mc.options.keyUse, mc.options.keyDrop}) {
            key.setDown(false);
            while (key.consumeClick()) { /* Do not replay gameplay actions after the inventory closes. */ }
        }
    }
}
