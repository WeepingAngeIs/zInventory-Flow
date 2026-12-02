package dev.anya.inventoryflow.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** These policy checks do not launch Minecraft or write configuration files. */
final class FlowConfigTest {
    private static final String INVENTORY = "net.minecraft.client.gui.screens.inventory.InventoryScreen";
    private static final String CHEST = "net.minecraft.client.gui.screens.inventory.ContainerScreen";
    private static final String STORAGE = "dev.anya.storage.Client$Screen";
    private static final String ACCESSORIES = "io.wispforest.accessories.client.gui.AccessoriesExperimentalScreen";

    @Test
    void movementIsOptInEvenForSupportedScreens() {
        FlowConfig config = new FlowConfig();
        assertTrue(config.itemsEnabledFor(INVENTORY));
        assertTrue(config.itemsEnabledFor(CHEST));
        assertFalse(config.movementEnabledFor(INVENTORY));
        config.movementEnabled = true;
        assertTrue(config.movementEnabledFor(INVENTORY));
    }

    @Test
    void unknownScreensCannotBeGrantedByAConfigEntry() {
        FlowConfig config = new FlowConfig();
        config.movementEnabled = true;
        for (String unknown : new String[]{STORAGE + "Subclass", ACCESSORIES + "Subclass", INVENTORY + "Subclass", "custom.currency.Screen"}) {
            config.movementScreens.add(unknown);
            assertFalse(config.itemsEnabledFor(unknown));
            assertFalse(config.movementEnabledFor(unknown));
        }
    }

    @Test
    void nativeControlsHaveSeparateScopeAndMovementStillStartsOff() {
        FlowConfig config = new FlowConfig();
        assertTrue(config.itemsEnabledFor(ACCESSORIES));
        assertFalse(config.itemsEnabledFor(STORAGE));
        assertFalse(config.movementEnabledFor(ACCESSORIES));
        assertFalse(config.movementEnabledFor(STORAGE));
        config.movementEnabled = true;
        assertTrue(config.movementEnabledFor(ACCESSORIES));
        assertTrue(config.movementEnabledFor(STORAGE));
        config.disabledScreens.clear();
        assertFalse(config.itemsEnabledFor(STORAGE), "Config cannot grant automation to Storage proxy slots");
        config.movementScreens.remove(ACCESSORIES);
        assertFalse(config.movementEnabledFor(ACCESSORIES));
        assertTrue(config.itemsEnabledFor(ACCESSORIES));
    }

    @Test
    void perScreenTogglesAreIndependentAndDoNotAffectOtherScreens() {
        FlowConfig config = new FlowConfig();
        config.movementEnabled = true;
        config.disabledScreens.add(CHEST);
        assertFalse(config.itemsEnabledFor(CHEST));
        assertTrue(config.movementEnabledFor(CHEST));
        assertTrue(config.itemsEnabledFor(INVENTORY));
        config.movementScreens.remove(INVENTORY);
        assertFalse(config.movementEnabledFor(INVENTORY));
        assertTrue(config.itemsEnabledFor(INVENTORY));
    }

    @Test
    void craftingRenameAndCreativeScreensStayExcluded() {
        FlowConfig config = new FlowConfig();
        config.movementEnabled = true;
        for (String screen : new String[]{"CraftingScreen", "AnvilScreen", "CreativeModeInventoryScreen"}) {
            String className = "net.minecraft.client.gui.screens.inventory." + screen;
            assertFalse(config.itemsEnabledFor(className));
            assertFalse(config.movementEnabledFor(className));
        }
    }
}
