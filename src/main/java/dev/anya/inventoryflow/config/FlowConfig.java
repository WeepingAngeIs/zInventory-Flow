package dev.anya.inventoryflow.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Client preferences. Screen names are exact allowlist entries, never inheritance-based grants. */
public final class FlowConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("Inventory Flow");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final String ACCESSORIES_EXPERIMENTAL = "io.wispforest.accessories.client.gui.AccessoriesExperimentalScreen";
    public static final String ACCESSORIES_ORIGINAL = "io.wispforest.accessories.client.gui.AccessoriesScreen";
    public static final String STORAGE = "dev.anya.storage.Client$Screen";
    public static final Map<String, String> SUPPORTED_SCREENS = supportedScreens();
    private static FlowConfig instance = new FlowConfig();

    private static Map<String, String> supportedScreens() {
        Map<String, String> screens = new LinkedHashMap<>();
        screens.put("net.minecraft.client.gui.screens.inventory.InventoryScreen", "Player inventory");
        screens.put("net.minecraft.client.gui.screens.inventory.ContainerScreen", "Chests / barrels");
        screens.put("net.minecraft.client.gui.screens.inventory.HopperScreen", "Hoppers");
        screens.put("net.minecraft.client.gui.screens.inventory.DispenserScreen", "Dispensers / droppers");
        screens.put(ACCESSORIES_EXPERIMENTAL, "Accessories: experimental");
        screens.put(ACCESSORIES_ORIGINAL, "Accessories: original");
        screens.put(STORAGE, "Anya Storage: physical cube");
        return java.util.Collections.unmodifiableMap(screens);
    }

    public int schema = 1;
    public boolean dragEnabled = true;
    public boolean scrollEnabled = true;
    public boolean sortEnabled = true;
    public boolean movementEnabled = false;
    public boolean reverseScroll = false;
    public int intervalTicks = 3;
    public int timeoutTicks = 200;
    public Set<String> disabledScreens = new LinkedHashSet<>();
    public Set<String> movementScreens = new LinkedHashSet<>();

    public FlowConfig() {
        movementScreens.addAll(SUPPORTED_SCREENS.keySet());
    }

    public static FlowConfig get() {
        return instance;
    }

    public static synchronized void load() {
        Path path = path();
        if (!Files.isRegularFile(path)) return;
        try {
            if (Files.size(path) > 65_536) throw new IOException("Configuration exceeds 64 KiB");
            FlowConfig loaded = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), FlowConfig.class);
            if (loaded == null || loaded.schema != 1) throw new IOException("Unsupported configuration format");
            loaded.normalize();
            instance = loaded;
        } catch (RuntimeException | IOException e) {
            LOGGER.warn("Inventory Flow could not read its client settings; using safe defaults: {}", e.getMessage());
            instance = new FlowConfig();
        }
    }

    public static synchronized boolean save() {
        instance.normalize();
        Path path = path();
        Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(temporary, GSON.toJson(instance) + "\n", StandardCharsets.UTF_8);
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            LOGGER.warn("Inventory Flow could not save client settings: {}", e.getMessage());
            return false;
        }
    }

    public static void resetDefaults() {
        instance = new FlowConfig();
        save();
    }

    public static void disableAll() {
        instance.dragEnabled = false;
        instance.scrollEnabled = false;
        instance.sortEnabled = false;
        instance.movementEnabled = false;
        save();
    }

    public boolean itemsEnabledFor(Screen screen) {
        return screen != null && itemsEnabledFor(screen.getClass().getName());
    }

    public boolean itemsEnabledFor(String exactScreenClass) {
        return SUPPORTED_SCREENS.containsKey(exactScreenClass) && !STORAGE.equals(exactScreenClass)
                && !disabledScreens.contains(exactScreenClass);
    }

    public static boolean accessoriesScreen(String exactScreenClass) {
        return ACCESSORIES_EXPERIMENTAL.equals(exactScreenClass) || ACCESSORIES_ORIGINAL.equals(exactScreenClass);
    }

    public boolean movementEnabledFor(Screen screen) {
        return screen != null && movementEnabledFor(screen.getClass().getName());
    }

    public boolean movementEnabledFor(String exactScreenClass) {
        return movementEnabled && SUPPORTED_SCREENS.containsKey(exactScreenClass)
                && movementScreens.contains(exactScreenClass);
    }

    private void normalize() {
        intervalTicks = Math.max(3, Math.min(20, intervalTicks));
        timeoutTicks = Math.max(40, Math.min(400, timeoutTicks));
        if (disabledScreens == null) disabledScreens = new LinkedHashSet<>();
        if (movementScreens == null) movementScreens = new LinkedHashSet<>();
        disabledScreens.retainAll(SUPPORTED_SCREENS.keySet());
        movementScreens.retainAll(SUPPORTED_SCREENS.keySet());
    }

    private static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("inventoryflow-client.json");
    }
}
