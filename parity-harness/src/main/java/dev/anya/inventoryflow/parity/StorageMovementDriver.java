package dev.anya.inventoryflow.parity;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;

/**
 * One exact ui.1 native Storage movement, typing and drawer check against the approved dedicated fixture.
 * No production action calls, inventory writes, synthetic screen dispatch, server
 * driver mod, or direct game packet construction. All inventory actions use XTEST.
 * Console writes are restricted to synthetic setup; later requests are read-only.
 */
final class StorageMovementDriver {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson LINE = new Gson();
    private static Minecraft MC;
    private static final String SCREEN = "dev.anya.storage.Client$Screen";
    private static final String CASE = "ui1-storage-movement-typing-native-controls";
    private static final String ADDRESS = "127.0.0.1:25566";
    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<Map<String, Object>> CAPTURES = new ArrayList<>();
    private static final Map<String, Long> INPUTS = new LinkedHashMap<>();
    private static final Map<String, Object> METRICS = new LinkedHashMap<>();
    private static Map<String, Object> identity;
    private static Map<String, Long> measuredInputs;
    private static Path evidence, output;
    private static String run, commit;
    private static int ticks, enteredTick, index;
    private static long started, heartbeat;
    private static boolean initialized, entered, finished, physicalReady, complete;
    private static final BlockPos CUBE = new BlockPos(3, 80, 0);
    private static Ledger before, after;
    private static int menuId, probeMenu, lastLookTick;
    private static long beforeOperation;
    private static JsonElement originalConfig;
    private static EditBox search;
    private static Object drawerScreen;
    private static int drawerMenu;
    private static double movementX, movementZ, maxMovement;
    private static boolean physicalHeld, movementInputSeen;
    private static final Map<String, Map<String, Object>> PROBES = new LinkedHashMap<>();
    private static List<Map<String, Object>> probeFrames;
    private static final Map<String, List<Double>> SERVER_POSITIONS = new LinkedHashMap<>();
    private record Position(double x, double y, double z) {}
    private static List<String> protectedControlIds;
    private static String requestName;
    private static List<Map<String, Object>> results = new ArrayList<>();

    @FunctionalInterface private interface Work { void run() throws Exception; }
    @FunctionalInterface private interface Ready { boolean get() throws Exception; }
    private record Step(String name, Work start, Ready ready, int timeout) {}
    private record Ledger(Map<Integer, CompoundTag> player, Map<Integer, CompoundTag> cube,
                          Map<Integer, CompoundTag> chest, CompoundTag cubeMetadata,
                          CompoundTag chestMetadata, Map<CompoundTag, Integer> totals) {}

    StorageMovementDriver() {
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, StorageMovementDriver::mousePressed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, StorageMovementDriver::mouseReleased);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, StorageMovementDriver::mouseDragged);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, StorageMovementDriver::keyPressed);
    }

    private void tick(ClientTickEvent.Post ignored) {
        if (finished) return;
        try {
            if (!initialized) initialize();
            ticks++;
            require(System.currentTimeMillis() - started < 720_000, "Native dedicated client deadline exceeded");
            require(!screenName().endsWith("ModMismatchDisconnectedScreen") && !screenName().endsWith(".DisconnectedScreen"),
                    "Dedicated connection rejected; inspect original disconnect capture and native network logs");
            progress(false);
            if (index == STEPS.size()) { complete = true; finish(null); return; }
            Step step = STEPS.get(index);
            if (!entered) {
                entered = true; enteredTick = ticks;
                event("step-start", Map.of("step", step.name()));
                step.start().run();
            }
            require(ticks - enteredTick <= step.timeout(), "Timed out: " + step.name() + "; screen=" + screenName());
            if (step.ready().get()) {
                event("step-complete", Map.of("step", step.name(), "ticks", ticks - enteredTick));
                entered = false; index++;
            }
        } catch (Throwable error) { finish(error); }
    }

    private static void initialize() throws Exception {
        MC = Minecraft.getInstance();
        require(MC != null, "Client instance unavailable");
        require("candidate".equals(System.getProperty("flowparity.variant")), "Dedicated case is candidate only");
        require(Boolean.getBoolean("flowparity.storageMovement") && !Boolean.getBoolean("flowparity.storageDedicated")
                && !Boolean.getBoolean("flowparity.chestSort") && !Boolean.getBoolean("flowparity.normalInventorySort")
                && !Boolean.getBoolean("flowparity.nativeDistribution") && !Boolean.getBoolean("flowparity.uiInventoryRegression")
                && !Boolean.getBoolean("flowparity.settingsUi"), "Only the native Storage movement case is allowed");
        Path workspace = Path.of(System.getenv("GITHUB_WORKSPACE")).toRealPath();
        require(MC.gameDirectory.toPath().toRealPath().equals(workspace.resolve("parity-harness/run-candidate")),
                "Unexpected game directory");
        evidence = Path.of(System.getProperty("flowparity.evidence")).toRealPath();
        require(evidence.equals(workspace.resolve("parity-evidence")), "Unexpected evidence directory");
        output = evidence.resolve("candidate");
        Files.createDirectories(output.resolve("screenshots"));
        Files.createDirectories(output.resolve("snapshots"));
        run = System.getenv("GITHUB_RUN_ID"); commit = System.getenv("GITHUB_SHA");
        identity = ParityProvenance.capture("candidate");
        boolean owoDebug = Class.forName("io.wispforest.owo.Owo").getField("DEBUG").getBoolean(null);
        require(!owoDebug && "false".equals(System.getProperty("owo.debug")),
                "Dedicated native fixture requires the pinned owo production debug setting");
        require(System.getProperty("owo.handshake.enabled") == null && System.getProperty("owo.handshake.disable") == null
                && System.getProperty("owo.forceDisableDebug") == null, "Native handshake override is forbidden");
        METRICS.put("owo_runtime_debug", owoDebug);
        METRICS.put("owo_debug_launch_property", System.getProperty("owo.debug"));
        METRICS.put("owo_handshake_override", "unset");
        METRICS.put("native_network_mode", "Pinned owo production default through its supported debug setting; server untouched");
        JsonObject ready = read(evidence.resolve("server/server-ready.json"));
        require(ready.get("ready").getAsBoolean() && !ready.get("inventory_flow_installed").getAsBoolean()
                        && !ready.get("diagnostic_mod_installed").getAsBoolean()
                        && "21.1.249".equals(ready.get("neoforge").getAsString())
                        && "1.21.1".equals(ready.get("minecraft").getAsString()), "Native dedicated provenance missing");
        ParityX11.focus(); physicalReady = true;
        initialized = true; started = System.currentTimeMillis();
        plan();
        writeResult(null);
    }

    private static void plan() {
        step("title-ready", () -> {}, () -> MC.screen instanceof TitleScreen && MC.getOverlay() == null, 2400);
        step("connect-unchanged-native-dedicated-server", () ->
                ConnectScreen.startConnecting(MC.screen, MC, ServerAddress.parseString(ADDRESS),
                        new ServerData("Disposable native fixture", ADDRESS, ServerData.Type.OTHER), false, null),
                () -> MC.player != null && MC.level != null && MC.getConnection() != null
                        && MC.screen == null && MC.getOverlay() == null && MC.player.tickCount > 40, 2400);
        verify("ordinary-dedicated-client-identity", () -> {
            require(MC.getSingleplayerServer() == null, "Integrated server is forbidden");
            require(MC.getUser().getName().equals("FlowParityCI") && MC.gameMode != null
                    && !MC.gameMode.hasInfiniteItems() && !MC.player.hasPermissions(2),
                    "Fixture must be an ordinary survival player");
            require(MC.options.keyLeft.getKey().getValue() == GLFW.GLFW_KEY_A, "Audited physical left binding changed");
            originalConfig = config();
            require(!movementEnabled(), "Movement must begin at the existing disabled default");
            beforeOperation = operationNumber();
            Files.writeString(output.resolve("config-before.json"), JSON.toJson(originalConfig) + "\n");
            METRICS.put("movement_initially_disabled", true);
            METRICS.put("audited_movement_binding", "key.keyboard.a (left)");
            METRICS.put("ordinary_non_operator_player", true);
        });
        request(1, "setup");
        delay("synthetic-setup-server-sync", 45, () -> {});
        delay("select-actual-native-cube-item", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_9));
        verify("actual-cube-and-placement-ray", () -> {
            require(MC.player.getMainHandItem().is(BuiltInRegistries.ITEM.get(
                    ResourceLocation.fromNamespaceAndPath("anyastorage", "uwu_cube"))), "Cube block item absent");
            require(MC.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(CUBE.below())
                    && hit.getDirection() == Direction.UP, "Physical cube placement ray differs");
        });
        delay("physically-place-owned-native-cube", 45, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_RIGHT));
        verify("native-cube-placed-and-consumed-once", () -> {
            require(MC.player.getMainHandItem().isEmpty() && MC.level.getBlockState(CUBE).is(
                    BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("anyastorage", "uwu_cube"))),
                    "Physical native cube placement failed");
            METRICS.put("cube_physically_placed", true);
        });
        request(2, "seed-storage");
        verify("native-placement-established-ownership", () -> {
            JsonObject seeded = read(evidence.resolve("server/responses/02-seed-storage.json"));
            CompoundTag tag = TagParser.parseTag(seeded.get("physically_placed_cube_snbt").getAsString());
            require(tag.hasUUID("Owner") && tag.getUUID("Owner").equals(MC.player.getUUID())
                    && tag.getInt("Capacity") == 216 && tag.getList("Items", Tag.TAG_COMPOUND).isEmpty(),
                    "Native physical placement did not establish the exact player's empty cube");
            METRICS.put("owner_established_by_native_placement", true);
        });
        delay("physical-empty-hand-selection", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_2));
        request(3, "before-open");
        verify("authoritative-before-open", () -> {
            before = ledger("03-before-open");
            require(before.player().equals(inventoryFromClient()), "Pre-open player disagrees with dedicated server");
            require(before.cube().size() == 3 && before.cube().get(0).getInt("count") == 7
                    && before.cube().get(1).getInt("count") == 4 && before.cube().get(8).getInt("count") == 11,
                    "Synthetic native source/sentinels differ");
            require(before.cube().get(0).getString("id").equals("minecraft:diamond")
                    && before.cube().get(1).getString("id").equals("minecraft:diamond")
                    && !identity(before.cube().get(0)).equals(identity(before.cube().get(1))),
                    "Same-item different-component cube sentinel absent");
            require(count(before.player()) == 35 && count(before.cube()) == 22 && before.chest().isEmpty()
                    && before.totals().size() == 10, "Synthetic ownership ledger differs");
            require(before.player().get(0).getString("id").equals("minecraft:stick")
                    && before.player().get(2).getString("id").equals("minecraft:compass")
                    && before.player().get(12).getInt("count") == 9
                    && before.player().get(39).getString("id").equals("minecraft:iron_helmet")
                    && before.player().get(40).getString("id").equals("minecraft:shield"),
                    "Protected player sentinels absent");
            METRICS.put("authoritative_before_client_match", true);
        });
        open("open-default-disabled-storage");
        unfocus("default-disabled-unfocus");
        verify("record-default-disabled-native-view", () -> {
            nativeScope(); verifyNativeItems();
            menuId = container().getMenu().containerId; protectedControlIds = controlIdentities();
            require(!movementEnabled(), "Default movement unexpectedly enabled");
            snapshot("storage-before", before);
        });
        movementHold("default-disabled", false, false);
        request(4, "before-gesture");
        verify("authoritative-default-disabled", () -> {
            Ledger observed = ledger("04-before-gesture"); unchanged(observed);
            Position first = position("03-before-open"), off = position("04-before-gesture");
            require(distance(first, off) < 0.01, "Disabled movement moved the authoritative player");
            verifyClientPosition(off);
            METRICS.put("server_disabled_distance", distance(first, off));
            METRICS.put("disabled_movement_suppressed", true);
            capture("storage-default-disabled", "Actual owned Anya Storage cube, default movement off; held physical A produced no movement or item changes");
        });
        close("close-default-storage");
        toggleMovement("native-enable", true);
        open("open-enabled-storage");
        unfocus("enabled-unfocus");
        verify("record-enabled-before", () -> {
            nativeScope(); verifyNativeItems();
            boolean permitted = false;
            for (JsonElement screen : config().getAsJsonObject().getAsJsonArray("movementScreens"))
                if (screen.getAsString().equals(SCREEN)) permitted = true;
            require(movementEnabled() && permitted, "Storage movement is not opted in");
            verifyClientPosition(position("04-before-gesture"));
            snapshot("storage-enabled-before", before);
            capture("storage-enabled-before", "Exact ui.1 movement opted in through its actual settings; same owned physical cube and unchanged components before holding A");
        });
        movementHold("enabled", true, false);
        request(5, "after-gesture");
        verify("authoritative-enabled-movement", () -> {
            after = ledger("05-after-gesture"); unchanged(after);
            Position start = position("04-before-gesture"), moved = position("05-after-gesture");
            double distance = distance(start, moved);
            require(distance > 0.15 && distance < 6.0, "Enabled movement was not confirmed within the native block scope");
            verifyClientPosition(moved); nativeScope(); verifyNativeItems();
            METRICS.put("server_enabled_distance", distance); METRICS.put("enabled_movement_observed", true);
            snapshot("storage-enabled-after", after);
            capture("storage-enabled-after", "Actual Storage screen after native A movement; read-only dedicated position confirms displacement, all item/components unchanged");
        });
        delay("focus-actual-native-storage-search", 15, () -> {
            double[] at = boxCenter("chestSearchBounds");
            ParityX11.move(at[0], at[1]); ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        });
        verify("native-search-focused", () -> {
            search = findSearch();
            require(search.isFocused() && search.getValue().isEmpty() && movementEnabled(), "Actual empty native search not focused while enabled");
        });
        movementHold("native-search-typing", false, true);
        verify("record-native-typing", () -> {
            require(search.isFocused() && search.getValue().toLowerCase(java.util.Locale.ROOT).contains("a"), "Native search did not receive typed movement key");
            METRICS.put("native_typed_text", search.getValue()); METRICS.put("native_search_received_input", true);
            METRICS.put("typing_suppressed_movement", true);
            snapshot("storage-typing", after);
            capture("storage-search-typing", "Native Storage search receives physical A while movement is globally enabled; no gameplay axis or displacement, exact owned items unchanged");
        });
        delay("native-select-all-search-text", 10, () -> {
            ParityX11.press(GLFW.GLFW_KEY_LEFT_CONTROL); ParityX11.tap(GLFW.GLFW_KEY_A); ParityX11.release(GLFW.GLFW_KEY_LEFT_CONTROL);
        });
        delay("native-clear-search-text", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_BACKSPACE));
        verify("native-search-cleared", () -> require(findSearch().getValue().isEmpty(), "Native search did not clear through keyboard input"));
        unfocus("native-search-unfocus");
        delay("open-native-storage-drawer", 15, () -> {
            nativeScope(); drawerScreen = MC.screen; drawerMenu = container().getMenu().containerId;
            double[] at = boxCenter("chestDrawerBounds");
            ParityX11.move(at[0], at[1]); ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        });
        verify("native-drawer-action-observed", () -> {
            require(drawerOpen() && MC.screen == drawerScreen && container().getMenu().containerId == drawerMenu,
                    "Native drawer did not open in the same Storage menu");
            METRICS.put("native_drawer_opened_in_same_menu", true);
        });
        movementHold("native-drawer", false, false);
        verify("record-native-drawer-guard", () -> {
            require(drawerOpen() && movementEnabled(), "Native drawer/global opt-in changed during guard");
            METRICS.put("drawer_suppressed_movement", true);
            capture("storage-native-drawer", "Actual native Storage drawer opened by its own control; held A is suppressed while global movement remains enabled");
        });
        delay("native-Escape-dismisses-drawer", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify("native-Escape-keeps-storage-menu", () -> {
            require(MC.screen == drawerScreen && container().getMenu().containerId == drawerMenu && !drawerOpen(),
                    "Native first Escape did not dismiss only the drawer");
            nativeScope(); verifyNativeItems();
            METRICS.put("native_escape_dismissed_drawer_only", true);
        });
        close("close-enabled-storage");
        delay("enabled-close-settle", 25, () -> {});
        request(6, "after-close");
        verify("authoritative-typing-drawer-and-close", () -> {
            Ledger closed = ledger("06-after-close"); unchanged(closed);
            double blocked = distance(position("05-after-gesture"), position("06-after-close"));
            require(blocked < 0.01, "Typing/native drawer/close moved the authoritative player");
            verifyClientPosition(position("06-after-close"));
            METRICS.put("server_typing_drawer_close_distance", blocked); METRICS.put("close_conservation_passed", true);
            snapshot("storage-after-close", closed);
            capture("storage-after-close", "Native drawer then Storage menu closed normally; authoritative position and all 57 items/components unchanged since enabled movement ended");
        });
        toggleMovement("native-disable", false);
        open("reopen-disabled-storage");
        unfocus("disabled-again-unfocus");
        movementHold("disabled-again", false, false);
        request(7, "after-resync");
        verify("authoritative-disabled-reopen", () -> {
            Ledger reopened = ledger("07-after-resync"); unchanged(reopened); nativeScope(); verifyNativeItems();
            require(container().getMenu().containerId != menuId && controlIdentities().equals(protectedControlIds),
                    "Fresh native reopen/control identity not established");
            double disabled = distance(position("06-after-close"), position("07-after-resync"));
            require(disabled < 0.01 && !movementEnabled(), "Disabling movement did not stop the fresh native input");
            require(config().equals(originalConfig), "Native opt-in/disable did not restore original preferences");
            require(operationNumber() == beforeOperation, "Inventory Flow started an item operation in native Storage");
            verifyClientPosition(position("07-after-resync"));
            METRICS.put("server_disabled_again_distance", disabled); METRICS.put("disabled_again_suppressed", true);
            METRICS.put("fresh_native_reopen_matches_server", true); METRICS.put("original_config_restored", true);
            METRICS.put("flow_item_operation_delta", operationNumber() - beforeOperation);
            METRICS.put("native_display_slots_remain_locked", true); METRICS.put("native_controls_unchanged", true);
            METRICS.put("all_player_and_cube_slots_unchanged", true); METRICS.put("server_component_totals_equal", true);
            METRICS.put("cube_ownership_metadata_unchanged", true); METRICS.put("physical_chest_unchanged", true);
            METRICS.put("no_ground_item_created", true); METRICS.put("cursor_empty", true);
            METRICS.put("server_before_totals", printableTotals(before.totals()));
            METRICS.put("server_after_totals", printableTotals(reopened.totals()));
            METRICS.put("server_item_count_before", before.totals().values().stream().mapToInt(Integer::intValue).sum());
            METRICS.put("server_item_count_after", reopened.totals().values().stream().mapToInt(Integer::intValue).sum());
            METRICS.put("server_component_identities", reopened.totals().size());
            METRICS.put("server_player_count", count(reopened.player())); METRICS.put("server_cube_count", count(reopened.cube()));
            METRICS.put("server_positions", SERVER_POSITIONS); METRICS.put("movement_probes", PROBES);
            snapshot("storage-disabled-reopen", reopened);
            capture("storage-disabled-reopen", "Actual owned cube reopened with movement disabled again; held A cannot move, native display and every item/component match the original server baseline");
            Files.writeString(output.resolve("config-after.json"), JSON.toJson(config()) + "\n");
        });
        close("final-storage-close");
        verify("final-release-and-result", () -> {
            ParityX11.releaseAll(); require(!physicalA() && keysReleased(), "Movement input remains held");
            for (int button : List.of(GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_MOUSE_BUTTON_RIGHT, GLFW.GLFW_MOUSE_BUTTON_MIDDLE))
                require(GLFW.glfwGetMouseButton(MC.getWindow().getWindow(), button) != GLFW.GLFW_PRESS, "Physical mouse button remains held");
            require(MC.getSingleplayerServer() == null && MC.screen == null, "Final native screen/connection changed");
            METRICS.put("physical_inputs_released", true); METRICS.put("guard_observed", true); METRICS.put("function_observed", true);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", CASE); row.put("screen_class", SCREEN); row.put("menu_class", "dev.anya.storage.StoreMenu");
            row.put("input_method", "physical_x11"); row.put("outcome", new LinkedHashMap<>(METRICS));
            row.put("conservation_passed", true); row.put("protected_unchanged", true);
            row.put("before", "candidate/snapshots/storage-before.json");
            row.put("after", "candidate/snapshots/storage-enabled-after.json");
            row.put("after_close", "candidate/snapshots/storage-after-close.json");
            row.put("after_reopen", "candidate/snapshots/storage-disabled-reopen.json");
            row.put("actual_run", run); row.put("commit", commit); row.put("captures", List.copyOf(CAPTURES)); results.add(row);
        });
    }

    private static void unchanged(Ledger observed) {
        require(sameLedger(before, observed), "Owned player/cube/chest items, exact components or native metadata changed");
        require(observed.player().equals(inventoryFromClient()) && MC.player.containerMenu.getCarried().isEmpty(),
                "Client inventory/cursor differs from authoritative state");
    }
    private static void verifyNativeItems() {
        require(before.player().equals(inventoryFromClient()), "Native view changed a player slot");
        for (int index : List.of(0, 1, 8)) {
            CompoundTag expected = before.cube().get(index);
            require(!expected.getCompound("components").contains("minecraft:lore"), "Approved synthetic source unexpectedly has real lore");
            // Storage adds its own instruction lore to locked display proxies.
            // Remove that decoration from a comparison-only record, never a game stack.
            CompoundTag displayed = stackTag(container().getMenu().getSlot(index).getItem());
            require(displayed.getCompound("components").contains("minecraft:lore"), "Native instruction lore absent");
            displayed.getCompound("components").remove("minecraft:lore");
            require(displayed.equals(expected), "Native display differs beyond its own instruction lore: " + index);
        }
    }
    private static JsonElement config() throws Exception {
        return JSON.toJsonTree(Class.forName("dev.anya.inventoryflow.config.FlowConfig").getMethod("get").invoke(null));
    }
    private static boolean movementEnabled() throws Exception { return config().getAsJsonObject().get("movementEnabled").getAsBoolean(); }
    private static long operationNumber() throws Exception {
        Object runtime = Class.forName("dev.anya.inventoryflow.client.FlowRuntime").getMethod("get").invoke(null);
        Object executor = runtime.getClass().getMethod("executor").invoke(runtime);
        return ((Number) executor.getClass().getMethod("operationNumber").invoke(executor)).longValue();
    }
    private static void toggleMovement(String name, boolean enable) {
        delay(name + "-physical-pause", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        clickButton(name + "-entry", "Inventory Flow");
        verify(name + "-actual-settings", () -> require(screenName().equals("dev.anya.inventoryflow.client.FlowSettingsScreen")
                && movementEnabled() != enable, "Actual settings state differs before movement toggle"));
        clickButton(name + "-toggle", "Movement: " + (enable ? "off" : "on"));
        verify(name + "-observed", () -> {
            require(movementEnabled() == enable && findButton("Movement: " + (enable ? "on" : "off")) != null,
                    "Native movement settings toggle failed");
            if (enable) {
                METRICS.put("movement_enabled_through_native_ui", true);
                capture("storage-movement-opt-in", "Actual compact Inventory Flow settings: movement enabled through physical clicks before the native Storage case");
            } else METRICS.put("movement_disabled_through_native_ui", true);
        });
        clickButton(name + "-done", "Done");
        delay(name + "-return-to-game", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify(name + "-game-restored", () -> require(MC.screen == null && keysReleased(), "Native settings did not return with released gameplay keys"));
    }
    private static void clickButton(String name, String label) {
        delay(name + "-hover", 5, () -> {
            Button button = findButton(label); require(button != null && button.active, "Native UI button unavailable: " + label);
            ParityX11.move(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0);
        });
        delay(name + "-physical-click", 15, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
    }
    private static Button findButton(String label) {
        return MC.screen == null ? null : MC.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> b.visible && b.getMessage().getString().equals(label)).findFirst().orElse(null);
    }
    private static EditBox findSearch() {
        return container().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                .findFirst().orElseThrow(() -> new IllegalStateException("Actual native search EditBox unavailable"));
    }
    private static void unfocus(String name) {
        delay(name + "-physical-blank-click", 12, () -> {
            ParityX11.move(container().width / 2.0, 20); ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        });
        verify(name + "-observed", () -> require(!findSearch().isFocused(), "Native search retained focus after blank click"));
    }
    private static boolean drawerOpen() throws Exception {
        return (Boolean) container().getClass().getMethod("chestDrawerOpen").invoke(container());
    }
    private static boolean physicalA() { return GLFW.glfwGetKey(MC.getWindow().getWindow(), GLFW.GLFW_KEY_A) == GLFW.GLFW_PRESS; }
    private static boolean keysReleased() {
        var input = MC.player.input;
        if (input.up || input.down || input.left || input.right || input.jumping || input.shiftKeyDown
                || input.forwardImpulse != 0 || input.leftImpulse != 0) return false;
        for (var key : List.of(MC.options.keyUp, MC.options.keyDown, MC.options.keyLeft, MC.options.keyRight,
                MC.options.keyJump, MC.options.keyShift, MC.options.keySprint, MC.options.keyAttack, MC.options.keyUse, MC.options.keyDrop))
            if (key.isDown()) return false;
        return true;
    }
    private static void movementHold(String name, boolean expectMovement, boolean typing) {
        step(name + "-hold-physical-A", () -> {
            require(screenName().equals(SCREEN) && MC.isWindowActive() && !physicalA() && keysReleased(), "Native movement probe precondition differs");
            movementX = MC.player.getX(); movementZ = MC.player.getZ(); maxMovement = 0;
            physicalHeld = false; movementInputSeen = false; probeFrames = new ArrayList<>();
            probeMenu = container().getMenu().containerId; measuredInputs = new LinkedHashMap<>(INPUTS);
            ParityX11.press(GLFW.GLFW_KEY_A);
        }, () -> {
            require(screenName().equals(SCREEN) && container().getMenu().containerId == probeMenu, "Storage menu changed during held input");
            boolean physical = physicalA();
            boolean axis = MC.player.input.left || MC.player.input.leftImpulse != 0 || MC.player.input.forwardImpulse != 0;
            physicalHeld |= physical; movementInputSeen |= axis;
            maxMovement = Math.max(maxMovement, Math.hypot(MC.player.getX() - movementX, MC.player.getZ() - movementZ));
            probeFrames.add(Map.of("tick", ticks, "physical_A", physical, "movement_axis", axis,
                    "x", MC.player.getX(), "z", MC.player.getZ(), "displacement", maxMovement));
            if (ticks - enteredTick < 14) return false;
            ParityX11.release(GLFW.GLFW_KEY_A);
            require(physicalHeld, "Physical A did not reach the actual GLFW client");
            return true;
        }, 100);
        delay(name + "-release-and-settle", 20, () -> {});
        verify(name + "-result", () -> {
            require(!physicalA() && keysReleased(), "Held native input did not release");
            double settled = Math.hypot(MC.player.getX() - movementX, MC.player.getZ() - movementZ);
            require(expectMovement ? movementInputSeen && maxMovement > 0.15 && settled > 0.15
                    : !movementInputSeen && maxMovement < 0.01 && settled < 0.01, "Native movement boundary failed: " + name);
            require(before.player().equals(inventoryFromClient()) && MC.player.containerMenu.getCarried().isEmpty(), "Movement or native typing changed owned client items");
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("physical_A_observed", physicalHeld); row.put("movement_input_observed", movementInputSeen);
            row.put("maximum_client_distance", maxMovement); row.put("settled_client_distance", settled);
            row.put("physical_A_released", true); row.put("gameplay_keys_released", true);
            row.put("expected_movement", expectMovement); row.put("movement_globally_enabled", movementEnabled());
            row.put("native_drawer_open", drawerOpen()); row.put("native_search_focused", findSearch().isFocused());
            row.put("physical_event_counts", inputDelta()); row.put("frames", List.copyOf(probeFrames));
            if (typing) {
                require(search.isFocused() && search.getValue().toLowerCase(java.util.Locale.ROOT).contains("a"), "Native EditBox did not receive A");
                row.put("typed_text", search.getValue());
            }
            PROBES.put(name, row); METRICS.put("movement_probes", PROBES);
            Files.writeString(output.resolve("movement-probes.json"), JSON.toJson(PROBES) + "\n");
            event("native-movement-probe-complete", Map.of("probe", name, "movement_expected", expectMovement,
                    "client_distance", settled, "movement_axis_observed", movementInputSeen));
        });
    }
    private static Position position(String name) throws Exception {
        JsonObject value = response(name);
        ListTag position = TagParser.parseTag("{pos:" + value.get("position_snbt").getAsString() + "}").getList("pos", Tag.TAG_DOUBLE);
        require(position.size() == 3, "Authoritative position did not contain three doubles");
        Position result = new Position(position.getDouble(0), position.getDouble(1), position.getDouble(2));
        SERVER_POSITIONS.put(name, List.of(result.x(), result.y(), result.z())); return result;
    }
    private static double distance(Position a, Position b) { return Math.hypot(a.x() - b.x(), a.z() - b.z()); }
    private static void verifyClientPosition(Position position) {
        require(Math.hypot(MC.player.getX() - position.x(), MC.player.getZ() - position.z()) < 0.05
                && Math.abs(MC.player.getY() - position.y()) < 0.05, "Client position disagrees with dedicated server");
    }
    private static void open(String name) {
        step(name + "-physical-camera-ray", () -> lastLookTick = ticks - 8, () -> {
            require(MC.screen == null && MC.player.getMainHandItem().isEmpty(), "Native block entry precondition changed");
            if (MC.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(CUBE)) return true;
            if (ticks - lastLookTick >= 8) {
                double dx = CUBE.getX() + 0.5 - MC.player.getX(), dz = CUBE.getZ() + 0.5 - MC.player.getZ();
                double yaw = Math.toDegrees(Math.atan2(-dx, dz));
                double pitch = Math.toDegrees(Math.atan2(MC.player.getEyeY() - (CUBE.getY() + 0.5), Math.hypot(dx, dz)));
                int x = (int) Math.round(Math.clamp(Mth.wrapDegrees(yaw - MC.player.getYRot()) / 0.15, -160.0, 160.0));
                int y = (int) Math.round(Math.clamp((pitch - MC.player.getXRot()) / 0.15, -100.0, 100.0));
                require(x != 0 || y != 0, "Native physical ray did not reach the cube");
                physicalLook(x, y); lastLookTick = ticks;
            }
            return false;
        }, 500);
        delay(name + "-physical-right-click", 50, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_RIGHT));
        step(name + "-real-native-menu", () -> {}, () -> screenName().equals(SCREEN)
                && nativeBool("chestView") && nativeBool("cubeView") && nativeInt("shownSlots") > 0, 500);
    }
    private static void physicalLook(int x, int y) throws Exception {
        require(physicalReady && MC.screen == null && "true".equals(System.getenv("GITHUB_ACTIONS"))
                && "github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT")), "Camera input outside approved hosted fixture");
        Process process = new ProcessBuilder("xdotool", "mousemove_relative", "--", Integer.toString(x), Integer.toString(y)).redirectErrorStream(true).start();
        if (!process.waitFor(5, TimeUnit.SECONDS)) { process.destroyForcibly(); throw new IllegalStateException("Physical camera input timed out"); }
        require(process.exitValue() == 0, "Physical camera input failed");
        event("physical-camera-delta", Map.of("x_pixels", x, "y_pixels", y));
    }

    private static void nativeScope() throws Exception {
        require(screenName().equals(SCREEN) && container().getMenu().getClass().getName().equals("dev.anya.storage.StoreMenu"),
                "Native Storage screen/menu changed");
        require(nativeBool("chestView") && nativeBool("cubeView") && !nativeBool("remoteOpening")
                && !nativeBool("hasTabletOpeningRule") && !nativeBool("privateView")
                && nativeInt("firstSlot") == 0 && nativeInt("capacity") == 216,
                "Not the supported self-owned physical cube view");
        require(!((Boolean) container().getClass().getMethod("chestDrawerOpen").invoke(container()))
                && container().getMenu().getCarried().isEmpty(), "Native drawer/cursor state changed");
        Slot proxy = container().getMenu().getSlot(0);
        require(!proxy.mayPickup(MC.player) && !proxy.mayPlace(proxy.getItem()),
                "Native display proxy is no longer locked against vanilla cursor actions");
        for (int i = 54; i < 90; i++)
            require(!container().getMenu().getSlot(i).mayPickup(MC.player),
                    "Native player-display mirror became a vanilla pickup slot");
    }

    private static boolean nativeBool(String name) throws Exception {
        return (Boolean) container().getMenu().getClass().getMethod(name).invoke(container().getMenu());
    }
    private static int nativeInt(String name) throws Exception {
        return (Integer) container().getMenu().getClass().getMethod(name).invoke(container().getMenu());
    }
    private static double[] boxCenter(String method) throws Exception {
        Object box = container().getClass().getMethod(method).invoke(container());
        int x = (Integer) box.getClass().getMethod("x").invoke(box), y = (Integer) box.getClass().getMethod("y").invoke(box);
        int width = (Integer) box.getClass().getMethod("width").invoke(box), height = (Integer) box.getClass().getMethod("height").invoke(box);
        require(width > 0 && height > 0, "Native control bounds absent");
        return new double[]{x + width / 2.0, y + height / 2.0};
    }
    private static double[] boxCenter(String method, int ordinal) throws Exception {
        Object box = container().getClass().getMethod(method, int.class).invoke(container(), ordinal);
        int x = (Integer) box.getClass().getMethod("x").invoke(box), y = (Integer) box.getClass().getMethod("y").invoke(box);
        int width = (Integer) box.getClass().getMethod("width").invoke(box), height = (Integer) box.getClass().getMethod("height").invoke(box);
        require(width > 0 && height > 0, "Native physical cell bounds absent");
        return new double[]{x + width / 2.0, y + height / 2.0};
    }
    private static List<String> controlIdentities() {
        List<String> values = new ArrayList<>();
        for (int i = 45; i <= 53; i++) {
            Slot slot = container().getMenu().getSlot(i);
            require(!slot.mayPickup(MC.player), "Native control became a pickup slot");
            values.add(BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()) + ":" + slot.getItem().getHoverName().getString());
        }
        return values;
    }
    private static Map<Integer, CompoundTag> blockItems(CompoundTag block) {
        Map<Integer, CompoundTag> items = new TreeMap<>();
        for (Tag raw : block.getList("Items", Tag.TAG_COMPOUND)) {
            CompoundTag tag = ((CompoundTag) raw).copy();
            int slot = tag.getByte("Slot") & 255;
            tag.remove("Slot");
            require(tag.getInt("count") > 0 && tag.contains("id") && items.put(slot, tag) == null,
                    "Invalid or duplicate authoritative block stack");
        }
        return items;
    }
    private static Ledger ledger(String name) throws Exception {
        JsonObject answer = response(name);
        require(answer.get("ground_items_absent").getAsBoolean(), "Unexpected ground item");
        Map<Integer, CompoundTag> player = inventoryFromServer(answer);
        CompoundTag cubeTag = TagParser.parseTag(answer.get("cube_snbt").getAsString());
        CompoundTag chestTag = TagParser.parseTag(answer.get("chest_snbt").getAsString());
        require(cubeTag.hasUUID("Owner") && cubeTag.getUUID("Owner").equals(MC.player.getUUID())
                && cubeTag.getInt("Capacity") == 216, "Native cube ownership/capacity changed");
        Map<Integer, CompoundTag> cube = blockItems(cubeTag), chest = blockItems(chestTag);
        cubeTag.remove("Items"); chestTag.remove("Items");
        List<CompoundTag> owned = new ArrayList<>(player.values());
        owned.addAll(cube.values()); owned.addAll(chest.values());
        return new Ledger(player, cube, chest, cubeTag, chestTag, totals(owned));
    }
    private static CompoundTag identity(CompoundTag stack) {
        CompoundTag tag = stack.copy(); tag.putInt("count", 1); return tag;
    }
    private static int count(Map<Integer, CompoundTag> stacks) {
        return stacks.values().stream().mapToInt(s -> s.getInt("count")).sum();
    }
    private static boolean sameLedger(Ledger a, Ledger b) {
        return a.player().equals(b.player()) && a.cube().equals(b.cube()) && a.chest().equals(b.chest())
                && a.cubeMetadata().equals(b.cubeMetadata()) && a.chestMetadata().equals(b.chestMetadata())
                && a.totals().equals(b.totals());
    }
    private static void snapshot(String name, Ledger ledger) throws Exception {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("scope", "Authoritative player plus physical cube/chest ledger; native display proxies and control icons are not owned items");
        data.put("actual_run", run); data.put("commit", commit); data.put("synthetic_data_only", true);
        data.put("screen_class", screenName());
        data.put("server_player_inventory", printableInventory(ledger.player()));
        data.put("server_cube_inventory", printableInventory(ledger.cube()));
        data.put("server_chest_inventory", printableInventory(ledger.chest()));
        data.put("server_cube_metadata", ledger.cubeMetadata().toString());
        data.put("server_chest_metadata", ledger.chestMetadata().toString());
        data.put("server_owned_component_totals", printableTotals(ledger.totals()));
        data.put("client_player_inventory", printableInventory(inventoryFromClient()));
        data.put("cursor", MC.player.containerMenu.getCarried().saveOptional(MC.level.registryAccess()).toString());
        if (MC.screen instanceof AbstractContainerScreen<?> screen) {
            data.put("container_id", screen.getMenu().containerId);
            data.put("native_menu_revision", nativeInt("revision"));
            data.put("native_menu_slots_display_only", screen.getMenu().slots.stream()
                    .map(s -> s.getItem().saveOptional(MC.level.registryAccess()).toString()).toList());
        }
        Files.writeString(output.resolve("snapshots/" + name + ".json"), JSON.toJson(data) + "\n");
    }

    private static void close(String name) {
        delay(name + "-physical-Escape", 20, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        step(name + "-server-menu-closed", () -> {}, () -> MC.screen == null
                && MC.player.containerMenu == MC.player.inventoryMenu, 400);
    }
    private static void request(int sequence, String tag) {
        String name = String.format(java.util.Locale.ROOT, "%02d-%s", sequence, tag);
        step("dedicated-console-" + tag, () -> {
            require(MC.getSingleplayerServer() == null, "Console request cannot use an integrated server");
            requestName = name;
            Path path = evidence.resolve("server/requests/" + name + ".json");
            require(!Files.exists(path), "Console request already issued");
            Path temporary = path.resolveSibling(name + ".tmp");
            Files.writeString(temporary, JSON.toJson(Map.of("request_id", name, "tag", tag, "synthetic_data_only", true)) + "\n");
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE);
        }, () -> {
            Path path = evidence.resolve("server/responses/" + name + ".json");
            if (!Files.exists(path)) return false;
            JsonObject answer = read(path);
            require(answer.get("request_id").getAsString().equals(name)
                    && answer.get("status").getAsString().equals("completed"), "Console response failed");
            return true;
        }, 1200);
    }
    private static JsonObject response(String name) throws Exception {
        JsonObject value = read(evidence.resolve("server/responses/" + name + ".json"));
        require(value.get("read_only").getAsBoolean() && value.get("synthetic_data_only").getAsBoolean(),
                "Read-only authoritative response required");
        return value;
    }
    private static JsonObject read(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
    private static Map<Integer, CompoundTag> inventoryFromServer(JsonObject answer) throws Exception {
        ListTag list = TagParser.parseTag("{items:" + answer.get("inventory_snbt").getAsString() + "}").getList("items", Tag.TAG_COMPOUND);
        Map<Integer, CompoundTag> items = new TreeMap<>();
        for (Tag raw : list) {
            CompoundTag tag = ((CompoundTag) raw).copy();
            int savedSlot = tag.getByte("Slot") & 255;
            int slot = savedSlot <= 35 ? savedSlot : savedSlot >= 100 && savedSlot <= 103 ? savedSlot - 64 : savedSlot == 150 ? 40 : -1;
            require(slot >= 0, "Unrecognized authoritative inventory slot");
            tag.remove("Slot");
            require(tag.getInt("count") > 0 && tag.contains("id"), "Malformed authoritative stack");
            require(items.put(slot, tag) == null, "Duplicate authoritative inventory slot");
        }
        return items;
    }
    private static Map<Integer, CompoundTag> inventoryFromClient() {
        Map<Integer, CompoundTag> items = new TreeMap<>();
        for (int i = 0; i < MC.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = MC.player.getInventory().getItem(i);
            if (!stack.isEmpty()) items.put(i, stackTag(stack));
        }
        return items;
    }
    private static CompoundTag stackTag(ItemStack stack) {
        return (CompoundTag) stack.saveOptional(MC.level.registryAccess());
    }
    private static Map<CompoundTag, Integer> totals(List<CompoundTag> stacks) {
        Map<CompoundTag, Integer> result = new LinkedHashMap<>();
        for (CompoundTag stack : stacks) {
            if (!stack.contains("id")) continue;
            CompoundTag key = stack.copy(); int count = key.getInt("count"); key.putInt("count", 1);
            result.merge(key, count, Integer::sum);
        }
        return result;
    }
    private static Map<String, Integer> printableTotals(Map<CompoundTag, Integer> totals) {
        Map<String, Integer> result = new TreeMap<>();
        totals.forEach((key, count) -> result.put(key.toString(), count));
        return result;
    }
    private static Map<String, String> printableInventory(Map<Integer, CompoundTag> items) {
        Map<String, String> result = new TreeMap<>();
        items.forEach((key, stack) -> result.put(Integer.toString(key), stack.toString()));
        return result;
    }
    private static AbstractContainerScreen<?> container() {
        require(MC.screen instanceof AbstractContainerScreen<?>, "No actual native container screen");
        return (AbstractContainerScreen<?>) MC.screen;
    }
    private static String screenName() { return MC.screen == null ? "none" : MC.screen.getClass().getName(); }
    private static void step(String name, Work start, Ready ready, int timeout) { STEPS.add(new Step(name, start, ready, timeout)); }
    private static void verify(String name, Work work) { step(name, work, () -> true, 200); }
    private static void delay(String name, int count, Work work) { step(name, work, () -> ticks - enteredTick >= count, count + 200); }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    private static Map<String, Long> inputDelta() {
        Map<String, Long> delta = new LinkedHashMap<>();
        INPUTS.forEach((key, value) -> delta.put(key, value - measuredInputs.getOrDefault(key, 0L)));
        return delta;
    }
    private static void mousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        input("mouse_pressed", Map.of("button", event.getButton(), "canceled", event.isCanceled()));
        if (initialized && !finished && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && !event.isCanceled())
            INPUTS.merge("right_pressed_uncanceled", 1L, Long::sum);
    }
    private static void mouseReleased(ScreenEvent.MouseButtonReleased.Pre event) { input("mouse_released", Map.of("button", event.getButton(), "canceled", event.isCanceled())); }
    private static void mouseDragged(ScreenEvent.MouseDragged.Pre event) { input("mouse_dragged", Map.of("x", event.getMouseX(), "y", event.getMouseY(), "canceled", event.isCanceled())); }
    private static void keyPressed(ScreenEvent.KeyPressed.Pre event) { input("key_pressed", Map.of("key", event.getKeyCode(), "canceled", event.isCanceled())); }
    private static void input(String kind, Map<String, Object> values) {
        if (!initialized || finished) return;
        INPUTS.merge(kind, 1L, Long::sum);
        try { event(kind, values); } catch (Exception error) { throw new IllegalStateException(error); }
    }
    private static void capture(String name, String scope) throws Exception {
        Path path = output.resolve("screenshots/" + name + ".png");
        require(!Files.exists(path), "Refusing to replace an original capture");
        try (var image = Screenshot.takeScreenshot(MC.getMainRenderTarget())) { image.writeToFile(path); }
        CAPTURES.add(Map.of("file", "candidate/screenshots/" + name + ".png", "scenario", name,
                "scope", scope, "actual_run", run, "commit", commit, "screen_class", screenName(),
                "original_unedited", true));
    }
    private static void event(String kind, Map<String, ?> detail) throws Exception {
        if (output == null) return;
        Map<String, Object> row = new LinkedHashMap<>(detail);
        row.put("event", kind); row.put("tick", ticks); row.put("screen", screenName());
        Files.writeString(output.resolve("events.jsonl"), LINE.toJson(row) + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        if (kind.equals("step-start")) System.out.println("FLOW_STORAGE_MOVEMENT " + LINE.toJson(row));
    }
    private static void progress(boolean force) throws Exception {
        if (output == null) return;
        long now = System.currentTimeMillis();
        if (!force && now - heartbeat < 15000) return;
        heartbeat = now;
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("actual_run", run); row.put("commit", commit); row.put("variant", "candidate");
        row.put("active_step", index < STEPS.size() ? STEPS.get(index).name() : "complete");
        row.put("screen", screenName()); row.put("player_ready", MC.player != null);
        row.put("level_ready", MC.level != null); row.put("integrated_server_ready", MC.getSingleplayerServer() != null);
        row.put("elapsed_ms", now - started); row.put("finished", finished); row.put("request", requestName);
        Files.writeString(output.resolve("progress.json"), JSON.toJson(row) + "\n");
    }
    private static void writeResult(Throwable error) throws Exception {
        Map<String, Object> value = new LinkedHashMap<>(identity == null ? Map.of() : identity);
        value.put("status", error != null ? "infrastructure_failed" : complete ? "completed_observations" : "observations_in_progress");
        value.put("infrastructure_success", error == null && complete);
        value.put("actual_run", run); value.put("commit", commit); value.put("variant", "candidate");
        value.put("scenario_results", results); value.put("observed_metrics", METRICS);
        value.put("supplemental_captures", CAPTURES); value.put("input_method", "physical_x11");
        value.put("server", "Separate unchanged NeoForge dedicated server with exact native dependencies; no Inventory Flow or diagnostic server mod");
        value.put("integrated_server", false); value.put("full_pack_parity", false); value.put("removal_clearance", false);
        value.put("scope", "One exact ui.1 owned native Storage screen: default off, native UI opt-in, actual movement, native search typing/drawer guard, disable and authoritative reopen conservation");
        value.put("storage_movement", true); value.put("chest_sort", false); value.put("normal_inventory_sort", false);
        value.put("native_distribution", false); value.put("ui_inventory_regression", false);
        value.put("limitations", List.of(
                "One self-owned physical cube view on exact Anya Storage 0.3.0-beta.9-camera; other native views, permissions, overlays, full pack and new latency are outside scope",
                "Native Storage actions tested are search typing/clearing and drawer open/Escape navigation; prior item withdrawal evidence is retained, not repeated",
                "No sorting, transfer, favorite, grid-wheel, remote or tablet behavior is added or claimed; Flow item operation count must remain unchanged",
                "The diagnostic only reads product configuration/status; all opt-in toggles, key presses, native UI actions and block openings are physical XTEST input",
                "The approved dedicated helper adds only conditional read-only Pos queries; native packages, setup/seed and server binaries/launch settings remain unchanged",
                "Previously passing normal inventory/chest sorting, Accessories drag, UI matrix and all other original evidence is retained without rerunning",
                "Keep all four legacy mods; exact live-installed/full Unyielding replacement parity remains unverified"));
        if (error != null) {
            value.put("error", error.toString());
            value.put("failed_stage", index < STEPS.size() ? STEPS.get(index).name() : "initialization");
        }
        Files.writeString(output.resolve("result.json"), JSON.toJson(value) + "\n");
    }
    private static void finish(Throwable error) {
        if (finished) return;
        finished = true;
        if (physicalReady) ParityX11.releaseAll();
        if (error != null) error.printStackTrace();
        try {
            if (output != null) {
                if (error != null) {
                    try { capture("failure-observed-frame", "Original dedicated fixture failure frame; not a passed scenario"); }
                    catch (Exception captureError) { METRICS.put("failure_capture_error", captureError.toString()); }
                }
                progress(true); writeResult(error);
            }
        } catch (Throwable reportingError) { reportingError.printStackTrace(); }
        if (MC != null) MC.stop();
    }
}
