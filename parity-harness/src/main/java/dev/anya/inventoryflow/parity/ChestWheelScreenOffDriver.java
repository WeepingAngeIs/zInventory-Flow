package dev.anya.inventoryflow.parity;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import net.minecraft.client.gui.components.Button;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.nbt.CompoundTag;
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
 * One exact external-JAR chest per-screen item-disable wheel guard; the enabled control is retained, not rerun.
 * No production action calls, inventory writes, synthetic screen dispatch, server
 * driver mod, or direct game packet construction. All inventory actions use XTEST.
 * Console writes are restricted to synthetic setup; later requests and product getters are read-only.
 */
final class ChestWheelScreenOffDriver {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson LINE = new Gson();
    private static Minecraft MC;
    private static final String SCREEN = "net.minecraft.client.gui.screens.inventory.ContainerScreen";
    private static final String CASE = "ui1-single-chest-wheel-screen-off";
    private static final String ADDRESS = "127.0.0.1:25566";
    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<Map<String, Object>> CAPTURES = new ArrayList<>();
    private static final Map<String, Long> INPUTS = new LinkedHashMap<>();
    private static final Map<String, Object> METRICS = new LinkedHashMap<>();
    private static Map<String, Object> identity;
    private static Map<String, Long> measuredInputs;
    private static long beforeOperation;
    private static int beforeCompletedClicks, beforeMenuState;
    private static Path evidence, output;
    private static String run, commit;
    private static int ticks, enteredTick, index;
    private static long started, heartbeat;
    private static boolean initialized, entered, finished, physicalReady, complete;
    private static Slot target;
    private static NativeView before, after, seeded;
    private static JsonElement originalConfig;
    private static String wheelPhase = "none";
    private static final List<Map<String, Object>> WHEEL_EVENTS = new ArrayList<>();
    private static Map<CompoundTag, Integer> initialOwned;
    private static List<ItemStack> initialPlayer;
    private static int lastLookTick;
    private static final BlockPos CHEST = new BlockPos(0, 80, 3);
    private static JsonObject serverBefore, serverAfter, serverResync;
    private static Ledger authoritativeBefore, authoritativeAfter;
    private static String requestName;
    private static List<Map<String, Object>> results = new ArrayList<>();

    @FunctionalInterface private interface Work { void run() throws Exception; }
    @FunctionalInterface private interface Ready { boolean get() throws Exception; }
    private record Step(String name, Work start, Ready ready, int timeout) {}
    private record NativeView(List<ItemStack> inventory, List<ItemStack> chest,
                              ItemStack cursor, int menuId, Map<CompoundTag, Integer> totals) {}
    private record Ledger(Map<Integer, CompoundTag> player, Map<Integer, CompoundTag> chest,
                          CompoundTag chestMetadata, CompoundTag cube, Map<CompoundTag, Integer> totals) {}


    ChestWheelScreenOffDriver() {
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, ChestWheelScreenOffDriver::mousePressed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, ChestWheelScreenOffDriver::mouseReleased);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, ChestWheelScreenOffDriver::mouseDragged);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, ChestWheelScreenOffDriver::keyPressed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, ChestWheelScreenOffDriver::mouseScrolled);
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
        require(Boolean.getBoolean("flowparity.chestWheelScreenOff")
                && !Boolean.getBoolean("flowparity.chestWheelNamed")
                && !Boolean.getBoolean("flowparity.chestWheelUp")
                && !Boolean.getBoolean("flowparity.chestWheelFull")
                && !Boolean.getBoolean("flowparity.normalInventorySortOff")
                && !Boolean.getBoolean("flowparity.normalInventorySortRepeat")
                && !Boolean.getBoolean("flowparity.chestWheel")
                && !Boolean.getBoolean("flowparity.chestSort")
                && !Boolean.getBoolean("flowparity.storageMovement")
                && !Boolean.getBoolean("flowparity.normalInventorySort")
                && !Boolean.getBoolean("flowparity.nativeDistribution")
                && !Boolean.getBoolean("flowparity.uiInventoryRegression")
                && !Boolean.getBoolean("flowparity.settingsUi")
                && !Boolean.getBoolean("flowparity.storageDedicated"), "Only the standard-chest per-screen disable case is allowed");
        require("candidate".equals(System.getProperty("flowparity.variant")), "Dedicated case is candidate only");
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
        step("connect-unchanged-approved-dedicated-server", () ->
                ConnectScreen.startConnecting(MC.screen, MC, ServerAddress.parseString(ADDRESS),
                        new ServerData("Disposable ordinary-chest fixture", ADDRESS, ServerData.Type.OTHER), false, null),
                () -> MC.player != null && MC.level != null && MC.getConnection() != null
                        && MC.screen == null && MC.getOverlay() == null && MC.player.tickCount > 40, 2400);
        verify("dedicated-client-identity", () -> {
            require(MC.getSingleplayerServer() == null, "Integrated server is forbidden in this case");
            require(MC.getUser().getName().equals("FlowParityCI") && MC.gameMode != null
                    && !MC.gameMode.hasInfiniteItems() && !MC.player.hasPermissions(2), "Unexpected identity or permissions");
            originalConfig = config();
            require(wheelEnabled() && !originalConfig.getAsJsonObject().get("reverseScroll").getAsBoolean(),
                    "Existing enabled pack-direction wheel preference changed");
            require(originalConfig.getAsJsonObject().getAsJsonArray("disabledScreens").size() == 0
                    && screenItemsEnabled(SCREEN), "Approved chest screen must initially be enabled");
            Files.writeString(output.resolve("config-before.json"), JSON.toJson(originalConfig) + "\n");
            METRICS.put("wheel_enabled_initially", true); METRICS.put("reverse_scroll", false);
            METRICS.put("ordinary_non_operator_player", true);
        });
        request(1, "setup");
        delay("synthetic-setup-server-sync", 45, () -> {});
        delay("physical-empty-hotbar-selection", 12, () -> ParityX11.tap(GLFW.GLFW_KEY_2));
        verify("approved-fixture-visible", () -> {
            require(MC.player.getMainHandItem().isEmpty(), "Selected hand not empty");
            require(MC.player.getInventory().getItem(9).is(Items.APPLE)
                    && MC.player.getInventory().getItem(9).getCount() == 8
                    && MC.player.getInventory().getItem(10).is(Items.APPLE)
                    && MC.player.getInventory().getItem(10).getCount() == 5
                    && MC.player.getInventory().getItem(11).is(Items.APPLE)
                    && MC.player.getInventory().getItem(11).getCount() == 7
                    && MC.player.getInventory().getItem(12).is(Items.APPLE)
                    && MC.player.getInventory().getItem(12).getCount() == 9
                    && MC.player.getInventory().getItem(13).is(Items.STONE)
                    && MC.player.getInventory().getItem(13).getCount() == 2
                    && MC.player.getInventory().getItem(39).is(Items.IRON_HELMET)
                    && MC.player.getInventory().getItem(40).is(Items.SHIELD), "Approved fixture changed");
        });
        open("open-existing-empty-chest-for-physical-setup");
        verify("approved-empty-chest-and-owned-items", () -> {
            NativeView initial = view();
            require(initial.chest().stream().allMatch(ItemStack::isEmpty) && initial.cursor().isEmpty(),
                    "Approved chest is not empty");
            require(itemCount(initial.totals()) == 35 && initial.totals().size() == 7, "Approved synthetic owned items differ");
            initialOwned = initial.totals(); initialPlayer = initial.inventory();
        });
        // Physical transfers of existing approved synthetic items only; no client item writes.
        placeExisting("eight-plain-apples", 9, 0, 8);
        placeExisting("nine-component-distinct-apples", 12, 1, 9);
        verify("physical-chest-setup-conserved", () -> {
            seeded = view();
            require(seeded.cursor().isEmpty() && seeded.totals().equals(initialOwned), "Physical setup lost components");
            require(seeded.chest().get(0).is(Items.APPLE) && seeded.chest().get(0).getCount() == 8
                    && seeded.chest().get(1).is(Items.APPLE) && seeded.chest().get(1).getCount() == 9
                    && !ItemStack.isSameItemSameComponents(seeded.chest().get(0), seeded.chest().get(1)),
                    "Chest source/component sentinel differs");
            for (int i = 2; i < 27; i++) require(seeded.chest().get(i).isEmpty(), "Unexpected seeded chest item");
            for (int i = 0; i < 41; i++) if (i != 9 && i != 12)
                require(ItemStack.matches(initialPlayer.get(i), seeded.inventory().get(i)), "Setup changed unrelated player slot");
            require(seeded.inventory().get(9).isEmpty() && seeded.inventory().get(12).isEmpty()
                    && seeded.inventory().get(10).getCount() == 5 && seeded.inventory().get(11).getCount() == 7
                    && ItemStack.isSameItemSameComponents(seeded.chest().get(0), seeded.inventory().get(10))
                    && ItemStack.isSameItemSameComponents(seeded.chest().get(0), seeded.inventory().get(11)),
                    "Expected ordinary compatible destination or protected named stack differs");
            METRICS.put("physical_setup_only_existing_items", true);
        });
        close("close-setup-chest");
        delay("setup-server-settle", 30, () -> {});
        request(2, "before-open");
        verify("authoritative-before-measured-chest-entry", () -> {
            serverBefore = response("02-before-open"); authoritativeBefore = ledger(serverBefore);
            require(authoritativeBefore.player().equals(inventoryFromClient())
                    && authoritativeBefore.player().equals(items(seeded.inventory()))
                    && authoritativeBefore.chest().equals(items(seeded.chest())), "Prepared client/chest differs from server");
            require(authoritativeBefore.totals().equals(initialOwned) && itemCount(authoritativeBefore.totals()) == 35
                    && count(authoritativeBefore.chest()) == 17 && count(authoritativeBefore.player()) == 18,
                    "Authoritative prepared ownership baseline differs");
            METRICS.put("authoritative_before_client_match", true);
            METRICS.put("server_before_player", printableInventory(authoritativeBefore.player()));
            METRICS.put("server_before_chest", printableInventory(authoritativeBefore.chest()));
            METRICS.put("server_before_totals", printableTotals(authoritativeBefore.totals()));
        });
        toggleChestItems("native-disable-chest-items", false);
        open("open-screen-disabled-wheel-chest");
        pointMenu("screen-disabled-wheel-target", 0);
        verify("record-screen-disabled-wheel-before", () -> {
            before = view();
            require(same(seeded.inventory(), before.inventory()) && same(seeded.chest(), before.chest())
                    && before.cursor().isEmpty() && before.totals().equals(authoritativeBefore.totals()),
                    "Measured chest opening changed the exact retained enabled baseline");
            requireOrigin();
            require(wheelEnabled() && !screenItemsEnabled(SCREEN) && config().equals(disabledConfig()),
                    "Only the per-screen chest item permission must be off; global Wheel must stay on");
            require(screenItemsEnabled("net.minecraft.client.gui.screens.inventory.InventoryScreen")
                    && !busy(), "Unrelated screen permission changed or executor is not idle");
            require(before.chest().get(0).getCount() == 8 && before.inventory().get(10).getCount() == 5
                    && ItemStack.isSameItemSameComponents(before.chest().get(0), before.inventory().get(10)),
                    "Ordinary wheel source/destination no longer match the retained enabled control");
            beforeOperation = operationNumber();
            beforeCompletedClicks = ((Number) executorRead("completedClicks")).intValue();
            beforeMenuState = container().getMenu().getStateId();
            measuredInputs = new LinkedHashMap<>(INPUTS); wheelPhase = "screen-disabled";
            snapshot("chest-wheel-screen-off-before", before);
            capture("chest-wheel-screen-off-before", "Global Wheel stays on, Chests / barrels Items is off: ordinary hovered chest apples eight, compatible player apples five, named apples nine protected");
            METRICS.put("chest_opened_physically", true); METRICS.put("observed_physical_origin_accepted", true);
            METRICS.put("global_wheel_enabled_during_screen_disable", true);
            METRICS.put("other_screen_items_stay_enabled", true);
            METRICS.put("hovered_chest_slot", 0); METRICS.put("destination_player_slot", 10);
            METRICS.put("before_menu_id", before.menuId()); METRICS.put("before_menu_state", beforeMenuState);
        });
        delay("physical-screen-disabled-wheel-down", 60, () -> ParityX11.wheel(-1));
        verify("record-screen-disabled-wheel-after", () -> {
            after = view();
            require(same(before.inventory(), after.inventory()) && same(before.chest(), after.chest())
                    && after.cursor().isEmpty() && before.totals().equals(after.totals()),
                    "Per-screen disabled wheel changed an item/component or cursor");
            require(before.menuId() == after.menuId() && beforeMenuState == container().getMenu().getStateId(),
                    "Per-screen disabled wheel changed the active menu/state");
            require(wheelEnabled() && !screenItemsEnabled(SCREEN) && config().equals(disabledConfig())
                    && !busy() && operationNumber() == beforeOperation
                    && ((Number) executorRead("completedClicks")).intValue() == beforeCompletedClicks,
                    "Per-screen disabled wheel started or completed an operation");
            METRICS.put("disabled_physical_event_counts", requireSingleWheel("screen-disabled", false));
            METRICS.put("operation_delta", operationNumber() - beforeOperation);
            METRICS.put("completed_click_delta", ((Number) executorRead("completedClicks")).intValue() - beforeCompletedClicks);
            METRICS.put("settle_ticks", 60);
            METRICS.put("wheel_completion_status", status()); METRICS.put("wheel_direction", -1);
            METRICS.put("hovered_before", 8); METRICS.put("hovered_after", 8);
            METRICS.put("destination_before", 5); METRICS.put("destination_after", 5);
            METRICS.put("screen_disabled_no_transfer", true); METRICS.put("all_player_and_chest_slots_unchanged", true);
            METRICS.put("active_menu_state_unchanged", true); METRICS.put("after_menu_state", container().getMenu().getStateId());
            METRICS.put("owned_component_totals_equal", true); METRICS.put("component_distinct_stack_preserved", true);
            METRICS.put("cursor_empty", true);
            snapshot("chest-wheel-screen-off-after", after);
            capture("chest-wheel-screen-off-after", "After one native wheel-down and 60 ticks with per-screen Items off: source eight, destination five, named apples nine, every slot/component and empty cursor unchanged; zero operations");
            wheelPhase = "none"; writeResult(null);
        });
        close("close-screen-disabled-wheel-chest");
        delay("screen-disabled-wheel-close-settle", 35, () -> {});
        request(3, "after-close");
        verify("authoritative-screen-disabled-wheel-close", () -> {
            serverAfter = response("03-after-close"); authoritativeAfter = ledger(serverAfter);
            require(authoritativeAfter.totals().equals(authoritativeBefore.totals())
                    && authoritativeAfter.player().equals(items(after.inventory()))
                    && authoritativeAfter.player().equals(inventoryFromClient())
                    && authoritativeAfter.chest().equals(items(after.chest())), "Server does not confirm unchanged per-screen-disabled ownership");
            require(authoritativeAfter.chestMetadata().equals(authoritativeBefore.chestMetadata())
                    && authoritativeAfter.cube().equals(authoritativeBefore.cube()), "Chest metadata or untouched cube changed");
            require(authoritativeBefore.equals(authoritativeAfter), "Per-screen-disabled action changed the authoritative ledger");
            require(count(authoritativeAfter.player()) == 18 && count(authoritativeAfter.chest()) == 17
                    && MC.player.containerMenu.getCarried().isEmpty(), "Closed ownership split/cursor differs");
            METRICS.put("server_component_totals_equal", true); METRICS.put("authoritative_after_client_match", true);
            METRICS.put("chest_metadata_and_cube_unchanged", true); METRICS.put("no_ground_item_created", true);
            METRICS.put("server_after_player", printableInventory(authoritativeAfter.player()));
            METRICS.put("server_after_chest", printableInventory(authoritativeAfter.chest()));
            METRICS.put("server_after_totals", printableTotals(authoritativeAfter.totals()));
            METRICS.put("server_item_count_before", itemCount(authoritativeBefore.totals()));
            METRICS.put("server_item_count_after_close", itemCount(authoritativeAfter.totals()));
            METRICS.put("server_component_identities", authoritativeAfter.totals().size());
            METRICS.put("player_count_before", 18); METRICS.put("player_count_after", 18);
            METRICS.put("chest_count_before", 17); METRICS.put("chest_count_after", 17);
            capture("chest-wheel-screen-off-after-close", "Actual chest closed; read-only dedicated audit confirms unchanged player eighteen plus chest seventeen, all thirty-five items across seven exact identities and no drops");
        });
        open("reopen-after-screen-disabled-wheel");
        delay("wheel-reopen-server-settle", 35, () -> {});
        request(4, "after-resync");
        verify("authoritative-screen-disabled-wheel-and-reopen", () -> {
            serverResync = response("04-after-resync"); Ledger reopenedServer = ledger(serverResync);
            require(authoritativeAfter.equals(reopenedServer), "Per-screen disabled wheel close/reopen changed authoritative state");
            NativeView reopened = view();
            require(same(after.inventory(), reopened.inventory()) && same(after.chest(), reopened.chest())
                    && reopened.cursor().isEmpty() && reopened.totals().equals(initialOwned)
                    && reopened.menuId() != after.menuId(), "Fresh reopen changed or ghosted an item");
            require(items(reopened.chest()).equals(reopenedServer.chest())
                    && inventoryFromClient().equals(reopenedServer.player()), "Reopened view differs from server");
            METRICS.put("reopened_chest_matches_server", true); METRICS.put("reopened_player_matches_server", true);
            require(wheelEnabled() && !screenItemsEnabled(SCREEN) && config().equals(disabledConfig()),
                    "Per-screen disable did not persist through reopening");
            METRICS.put("screen_disable_persisted_after_reopen", true);
            METRICS.put("unchanged_after_reopen", true);
            METRICS.put("fresh_container_id_after_reopen", true); METRICS.put("reopened_menu_id", reopened.menuId());
            METRICS.put("server_item_count_after_reopen", itemCount(reopenedServer.totals()));
            METRICS.put("server_reopened_player", printableInventory(reopenedServer.player()));
            METRICS.put("server_reopened_chest", printableInventory(reopenedServer.chest()));
            METRICS.put("server_reopened_totals", printableTotals(reopenedServer.totals()));
            snapshot("chest-wheel-screen-off-reopened", reopened);
            capture("chest-wheel-screen-off-reopened", "Fresh physical chest reopen with Items still off and Wheel on: chest plain apples eight, named apples nine, player apples five/seven; every component and slot unchanged and server-confirmed");
        });
        close("final-wheel-chest-close");
        toggleChestItems("native-restore-chest-items", true);
        verify("final-physical-release-and-result", () -> {
            ParityX11.releaseAll();
            for (int button : List.of(GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_MOUSE_BUTTON_RIGHT, GLFW.GLFW_MOUSE_BUTTON_MIDDLE))
                require(GLFW.glfwGetMouseButton(MC.getWindow().getWindow(), button) != GLFW.GLFW_PRESS, "Physical button still held");
            require(MC.getSingleplayerServer() == null && MC.screen == null && config().equals(originalConfig),
                    "Final connection/screen/preferences differ");
            require(inventoryFromClient().equals(authoritativeAfter.player()), "Final close changed player items");
            Files.writeString(output.resolve("config-after.json"), JSON.toJson(config()) + "\n");
            Files.writeString(output.resolve("wheel-events.json"), JSON.toJson(WHEEL_EVENTS) + "\n");
            METRICS.put("wheel_events", List.copyOf(WHEEL_EVENTS)); METRICS.put("original_config_restored", true);
            METRICS.put("function_observed", true); METRICS.put("guard_observed", true);
            METRICS.put("enabled_control_reexecuted", false); METRICS.put("physical_inputs_released", true);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", CASE); row.put("input_method", "physical_x11"); row.put("screen_class", SCREEN);
            row.put("menu_class", "net.minecraft.world.inventory.ChestMenu"); row.put("outcome", new LinkedHashMap<>(METRICS));
            row.put("conservation_passed", true); row.put("protected_unchanged", true);
            row.put("before", "candidate/snapshots/chest-wheel-screen-off-before.json"); row.put("after", "candidate/snapshots/chest-wheel-screen-off-after.json");
            row.put("after_reopen", "candidate/snapshots/chest-wheel-screen-off-reopened.json");
            row.put("server_before", "server/responses/02-before-open.json"); row.put("server_after", "server/responses/03-after-close.json");
            row.put("server_reopened", "server/responses/04-after-resync.json");
            row.put("actual_run", run); row.put("commit", commit); row.put("captures", List.copyOf(CAPTURES)); results.add(row);
        });
    }

    private static void requireOrigin() throws Exception {
        require((Boolean) Class.forName("dev.anya.inventoryflow.client.ContainerOriginGuard")
                .getMethod("accepts", AbstractContainerScreen.class).invoke(null, container()),
                "Product did not accept the actual physical chest origin");
        verifyHover();
    }
    private static Map<String, Long> requireSingleWheel(String phase, boolean canceled) {
        Map<String, Long> delta = inputDelta();
        require(delta.getOrDefault("mouse_scrolled", 0L) == 1 && delta.getOrDefault("mouse_pressed", 0L) == 0
                && delta.getOrDefault("mouse_released", 0L) == 0 && delta.getOrDefault("mouse_dragged", 0L) == 0
                && delta.getOrDefault("key_pressed", 0L) == 0, "Measured physical wheel sequence differs");
        List<Map<String, Object>> events = WHEEL_EVENTS.stream().filter(e -> phase.equals(e.get("phase"))).toList();
        require(events.size() == 1 && ((Number) events.getFirst().get("delta_y")).doubleValue() == -1.0
                && Boolean.valueOf(canceled).equals(events.getFirst().get("canceled"))
                && Integer.valueOf(0).equals(events.getFirst().get("hovered_menu_slot")), "Actual wheel direction/hover/ownership differs");
        return delta;
    }
    private static JsonElement config() throws Exception {
        return JSON.toJsonTree(Class.forName("dev.anya.inventoryflow.config.FlowConfig").getMethod("get").invoke(null));
    }
    private static boolean wheelEnabled() throws Exception { return config().getAsJsonObject().get("scrollEnabled").getAsBoolean(); }
    private static boolean screenItemsEnabled(String screen) throws Exception {
        Object settings = Class.forName("dev.anya.inventoryflow.config.FlowConfig").getMethod("get").invoke(null);
        return (Boolean) settings.getClass().getMethod("itemsEnabledFor", String.class).invoke(settings, screen);
    }
    private static JsonObject disabledConfig() {
        JsonObject expected = originalConfig.getAsJsonObject().deepCopy();
        JsonArray disabled = new JsonArray(); disabled.add(SCREEN); expected.add("disabledScreens", disabled);
        return expected;
    }
    private static void toggleChestItems(String name, boolean enable) {
        delay(name + "-physical-pause", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        clickButton(name + "-entry", "Inventory Flow");
        verify(name + "-actual-controls", () -> require(screenName().equals("dev.anya.inventoryflow.client.FlowSettingsScreen")
                && wheelEnabled() && findButton("Wheel: on") != null && screenItemsEnabled(SCREEN) != enable,
                "Actual settings/global wheel/chest permission differ before per-screen toggle"));
        clickButton(name + "-screens-tab", "Screens");
        delay(name + "-chest-row-hover", 5, () -> {
            List<Button> rows = MC.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(b -> b.visible && b.active && b.getMessage().getString().startsWith("Items: "))
                    .sorted(java.util.Comparator.comparingInt(Button::getY)).toList();
            require(rows.size() >= 2, "Chests / barrels item row is not visible");
            Button chestRow = rows.get(1);
            require(chestRow.getMessage().getString().equals("Items: " + (enable ? "off" : "on")),
                    "Unexpected Chests / barrels toggle state");
            ParityX11.move(chestRow.getX() + chestRow.getWidth() / 2.0, chestRow.getY() + chestRow.getHeight() / 2.0);
        });
        delay(name + "-physical-toggle", 15, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        verify(name + "-observed", () -> {
            JsonElement expected = enable ? originalConfig : disabledConfig();
            require(wheelEnabled() && screenItemsEnabled(SCREEN) == enable && config().equals(expected)
                    && screenItemsEnabled("net.minecraft.client.gui.screens.inventory.InventoryScreen"),
                    "Native per-screen toggle changed unrelated permissions/preferences");
            JsonObject persisted = read(MC.gameDirectory.toPath().resolve("config/inventoryflow-client.json"));
            require(persisted.equals(expected), "Per-screen setting was not saved exactly");
            if (!enable) {
                METRICS.put("screen_disabled_through_native_ui", true);
                METRICS.put("screen_disabled_config_saved", true);
                Files.writeString(output.resolve("config-disabled.json"), JSON.toJson(config()) + "\n");
                capture("chest-wheel-screen-off-settings", "Actual Screens page: Chests / barrels Items off while Player inventory/Hoppers/Dispensers stay on; global Wheel remains on in the exact saved configuration");
            } else {
                METRICS.put("screen_enabled_restored_through_native_ui", true);
                METRICS.put("restored_config_saved", true);
            }
        });
        clickButton(name + "-done", "Done");
        delay(name + "-return-to-game", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify(name + "-game-restored", () -> require(MC.screen == null, "Native settings did not return to gameplay"));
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

    private static void placeExisting(String name, int playerSlot, int chestSlot, int count) {
        pointPlayer("pick-" + name, playerSlot);
        delay("physical-pick-" + name, 30, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        verify("held-" + name, () -> require(container().getMenu().getCarried().is(Items.APPLE)
                && container().getMenu().getCarried().getCount() == count, "Unexpected held setup stack: " + name));
        pointMenu("place-" + name, chestSlot);
        delay("physical-place-" + name, 30, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        verify("placed-" + name, () -> require(container().getMenu().getCarried().isEmpty()
                && container().getMenu().getSlot(chestSlot).getItem().getCount() == count, "Physical placement failed: " + name));
    }
    private static int itemCount(Map<CompoundTag, Integer> values) { return values.values().stream().mapToInt(Integer::intValue).sum(); }
    private static int count(Map<Integer, CompoundTag> values) { return values.values().stream().mapToInt(t -> t.getInt("count")).sum(); }
    private static Map<Integer, CompoundTag> items(List<ItemStack> stacks) {
        Map<Integer, CompoundTag> result = new TreeMap<>();
        for (int i = 0; i < stacks.size(); i++) if (!stacks.get(i).isEmpty()) result.put(i, stackTag(stacks.get(i)));
        return result;
    }
    private static Ledger ledger(JsonObject answer) throws Exception {
        require(answer.get("ground_items_absent").getAsBoolean(), "Authoritative ground item detected");
        CompoundTag chest = TagParser.parseTag(answer.get("chest_snbt").getAsString());
        CompoundTag cube = TagParser.parseTag(answer.get("cube_snbt").getAsString());
        require(chest.getString("id").equals("minecraft:chest") && chest.getInt("x") == 0
                && chest.getInt("y") == 80 && chest.getInt("z") == 3, "Unexpected authoritative chest block");
        Map<Integer, CompoundTag> stored = new TreeMap<>();
        for (Tag raw : chest.getList("Items", Tag.TAG_COMPOUND)) {
            CompoundTag stack = ((CompoundTag) raw).copy(); int slot = stack.getByte("Slot") & 255; stack.remove("Slot");
            require(slot < 27 && stack.getInt("count") > 0 && stack.contains("id")
                    && stored.put(slot, stack) == null, "Invalid authoritative chest slot");
        }
        CompoundTag metadata = chest.copy(); metadata.remove("Items");
        require(cube.getList("Items", Tag.TAG_COMPOUND).isEmpty(), "Approved untouched cube is not empty");
        Map<Integer, CompoundTag> player = inventoryFromServer(answer);
        List<CompoundTag> owned = new ArrayList<>(player.values()); owned.addAll(stored.values());
        return new Ledger(player, stored, metadata, cube, totals(owned));
    }
    // Public getters only. No product action, config setter, menu write or packet is invoked.
    private static Object executorRead(String method) throws Exception {
        Object runtime = Class.forName("dev.anya.inventoryflow.client.FlowRuntime").getMethod("get").invoke(null);
        Object executor = runtime.getClass().getMethod("executor").invoke(runtime);
        return executor.getClass().getMethod(method).invoke(executor);
    }
    private static boolean busy() throws Exception { return (Boolean) executorRead("isBusy"); }
    private static long operationNumber() throws Exception { return ((Number) executorRead("operationNumber")).longValue(); }
    private static String status() throws Exception { return (String) executorRead("lastStatus"); }

    private static void open(String name) {
        step(name + "-physical-camera-ray", () -> lastLookTick = ticks - 8, () -> {
            require(MC.screen == null && MC.player.getMainHandItem().isEmpty()
                    && MC.level.getBlockState(CHEST).is(Blocks.CHEST), "Physical chest entry precondition changed");
            if (MC.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(CHEST)) {
                event("physical-chest-ray-confirmed", Map.of("x", CHEST.getX(), "y", CHEST.getY(), "z", CHEST.getZ(),
                        "yaw", MC.player.getYRot(), "pitch", MC.player.getXRot()));
                return true;
            }
            if (ticks - lastLookTick >= 8) {
                double dx = CHEST.getX() + 0.5 - MC.player.getX(), dz = CHEST.getZ() + 0.5 - MC.player.getZ();
                double yaw = Math.toDegrees(Math.atan2(-dx, dz));
                double pitch = Math.toDegrees(Math.atan2(MC.player.getEyeY() - (CHEST.getY() + 0.5), Math.hypot(dx, dz)));
                int x = (int) Math.round(Math.clamp(Mth.wrapDegrees(yaw - MC.player.getYRot()) / 0.15, -160.0, 160.0));
                int y = (int) Math.round(Math.clamp((pitch - MC.player.getXRot()) / 0.15, -100.0, 100.0));
                require(x != 0 || y != 0, "Physical camera reached target angle without a chest ray");
                physicalLook(x, y); lastLookTick = ticks;
            }
            return false;
        }, 500);
        delay(name + "-physical-right-click", 35, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_RIGHT));
        step(name + "-actual-ContainerScreen", () -> {}, () -> screenName().equals(SCREEN)
                && container().getMenu().getClass() == ChestMenu.class
                && ((ChestMenu) container().getMenu()).getRowCount() == 3
                && container().getMenu().slots.size() == 63 && MC.player.containerMenu == container().getMenu(), 400);
    }
    // Relative XTEST pointer input for this case's existing physical chest. No pose writes or ray substitution.
    private static void physicalLook(int x, int y) throws Exception {
        require(physicalReady && MC.screen == null && "true".equals(System.getenv("GITHUB_ACTIONS"))
                && "github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT")), "Physical look outside hosted fixture");
        Process process = new ProcessBuilder("xdotool", "mousemove_relative", "--", Integer.toString(x), Integer.toString(y))
                .redirectErrorStream(true).start();
        if (!process.waitFor(5, TimeUnit.SECONDS)) { process.destroyForcibly(); throw new IllegalStateException("Physical camera input timed out"); }
        require(process.exitValue() == 0, "Physical camera input failed");
        event("physical-camera-delta", Map.of("x_pixels", x, "y_pixels", y,
                "yaw_before", MC.player.getYRot(), "pitch_before", MC.player.getXRot()));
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
    private static NativeView view() {
        AbstractContainerScreen<?> screen = container();
        require(screen.getClass().getName().equals(SCREEN) && screen.getMenu().getClass() == ChestMenu.class
                && ((ChestMenu) screen.getMenu()).getRowCount() == 3 && screen.getMenu().slots.size() == 63,
                "Actual standard chest screen/menu changed");
        List<ItemStack> inventory = new ArrayList<>(), chest = new ArrayList<>();
        for (int i = 0; i < MC.player.getInventory().getContainerSize(); i++) inventory.add(MC.player.getInventory().getItem(i).copy());
        require(inventory.size() == 41, "Player slot boundary differs");
        for (int i = 0; i < 27; i++) {
            Slot slot = screen.getMenu().getSlot(i);
            require(slot.getClass() == Slot.class && slot.index == i && slot.getContainerSlot() == i
                    && slot.container != MC.player.getInventory() && slot.isActive() && !slot.isFake()
                    && slot.mayPickup(MC.player) && slot.allowModification(MC.player), "Nonstandard chest slot encountered");
            chest.add(slot.getItem().copy());
        }
        ItemStack cursor = screen.getMenu().getCarried().copy();
        List<CompoundTag> owned = new ArrayList<>();
        for (ItemStack stack : inventory) if (!stack.isEmpty()) owned.add(stackTag(stack));
        for (ItemStack stack : chest) if (!stack.isEmpty()) owned.add(stackTag(stack));
        if (!cursor.isEmpty()) owned.add(stackTag(cursor));
        return new NativeView(inventory, chest, cursor, screen.getMenu().containerId, totals(owned));
    }
    private static void snapshot(String name, NativeView view) throws Exception {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("scope", "Actual standard chest client view; authoritative dedicated baseline/closed/reopened block and player audits are separate");
        data.put("synthetic_data_only", true); data.put("actual_run", run); data.put("commit", commit);
        data.put("screen_class", screenName()); data.put("container_id", view.menuId());
        data.put("player_inventory", view.inventory().stream().map(s -> s.saveOptional(MC.level.registryAccess()).toString()).toList());
        data.put("chest_slots", view.chest().stream().map(s -> s.saveOptional(MC.level.registryAccess()).toString()).toList());
        data.put("cursor", view.cursor().saveOptional(MC.level.registryAccess()).toString());
        data.put("owned_component_totals", printableTotals(view.totals()));
        data.put("ownership_accounting", "All 41 player inventory slots plus 27 chest slots plus cursor; native Storage cube remains empty and unchanged");
        Files.writeString(output.resolve("snapshots/" + name + ".json"), JSON.toJson(data) + "\n");
    }
    private static boolean same(List<ItemStack> left, List<ItemStack> right) {
        if (left.size() != right.size()) return false;
        for (int i = 0; i < left.size(); i++) if (!ItemStack.matches(left.get(i), right.get(i))) return false;
        return true;
    }
    private static void pointPlayer(String name, int inventorySlot) {
        delay(name, 18, () -> point(container().getMenu().slots.stream()
                .filter(s -> s.container == MC.player.getInventory() && s.getContainerSlot() == inventorySlot)
                .findFirst().orElseThrow(() -> new IllegalStateException("Real player slot missing: " + inventorySlot))));
        verify(name + "-actual-hover", ChestWheelScreenOffDriver::verifyHover);
    }
    private static void pointMenu(String name, int menuSlot) {
        delay(name, 18, () -> point(container().getMenu().getSlot(menuSlot)));
        verify(name + "-actual-hover", ChestWheelScreenOffDriver::verifyHover);
    }
    private static void point(Slot slot) throws Exception {
        require(slot.isActive(), "Target slot inactive");
        target = slot;
        int left = (Integer) field(container(), "leftPos"), top = (Integer) field(container(), "topPos");
        ParityX11.move(left + slot.x + 8, top + slot.y + 8);
        event("physical-slot-target", Map.of("menu_slot", slot.index, "inventory_slot", slot.getContainerSlot(),
                "slot_class", slot.getClass().getName(), "relative_x", slot.x, "relative_y", slot.y));
    }
    private static void verifyHover() throws Exception {
        require(field(container(), "hoveredSlot") == target, "Rendered native hovered slot differs from physical target");
        event("physical-hover-confirmed", Map.of("menu_slot", target.index, "slot_class", target.getClass().getName()));
    }
    private static Object field(Object object, String name) throws Exception {
        for (Class<?> type = object.getClass(); type != null; type = type.getSuperclass()) {
            try { Field field = type.getDeclaredField(name); field.setAccessible(true); return field.get(object); }
            catch (NoSuchFieldException ignored) {}
        }
        throw new NoSuchFieldException(name);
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
    private static void mousePressed(ScreenEvent.MouseButtonPressed.Pre event) { input("mouse_pressed", Map.of("button", event.getButton(), "canceled", event.isCanceled())); }
    private static void mouseReleased(ScreenEvent.MouseButtonReleased.Pre event) { input("mouse_released", Map.of("button", event.getButton(), "canceled", event.isCanceled())); }
    private static void mouseDragged(ScreenEvent.MouseDragged.Pre event) { input("mouse_dragged", Map.of("x", event.getMouseX(), "y", event.getMouseY(), "canceled", event.isCanceled())); }
    private static void mouseScrolled(ScreenEvent.MouseScrolled.Pre event) {
        if (!initialized || finished) return;
        try {
            Slot hovered = MC.screen instanceof AbstractContainerScreen<?> screen ? (Slot) field(screen, "hoveredSlot") : null;
            Map<String, Object> row = Map.of("phase", wheelPhase, "delta_y", event.getScrollDeltaY(),
                    "canceled", event.isCanceled(), "hovered_menu_slot", hovered == null ? -1 : hovered.index,
                    "tick", ticks, "screen", screenName());
            WHEEL_EVENTS.add(row); input("mouse_scrolled", row);
        } catch (Exception failure) { throw new IllegalStateException("Could not observe actual wheel event", failure); }
    }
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
        if (kind.equals("step-start")) System.out.println("FLOW_CHEST_WHEEL_SCREEN_OFF " + LINE.toJson(row));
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
        value.put("server", "Separate unchanged approved NeoForge dedicated server; no Inventory Flow or diagnostic server mod");
        value.put("integrated_server", false); value.put("full_pack_parity", false); value.put("removal_clearance", false);
        value.put("scope", "One exact ui.1 native wheel-down blocked only by Chests / barrels per-screen Items off, global Wheel still on; retained enabled control, exact components and authoritative close/reopen conservation");
        value.put("chest_wheel_screen_off", true); value.put("chest_wheel_named", false); value.put("chest_wheel_up", false);
        value.put("chest_wheel_full", false); value.put("normal_inventory_sort_off", false); value.put("normal_inventory_sort_repeat", false); value.put("chest_wheel", false); value.put("chest_sort", false); value.put("storage_movement", false); value.put("normal_inventory_sort", false);
        value.put("ui_inventory_regression", false); value.put("native_distribution", false);
        value.put("limitations", List.of(
                "No Accessories or Anya Storage sorting is enabled or invoked; native custom slots retain their existing behavior",
                "The exact enabled ordinary wheel control and all previously passed named/downward/upward/global-OFF/full-destination wheel, sorting, Accessories, Storage, UI, integrated, legacy and headless checks are retained, not rerun",
                "One ordinary chest downward notch with the documented per-screen Items toggle off; other screen toggles, drag/sort/movement suppression, repeated notches, reverse preference, overlays, latency and full-pack parity are outside this case",
                "Console setup is unchanged and synthetic; all later queries are read-only and all inventory actions including fixture transfers use physical XTEST input",
                "Relative pointer input aims at the existing chest; actual block ray and right-click establish origin; no pose writes or artificial opening tokens",
                "Public product getters only observe configuration/status/origin; physical clicks select the documented per-screen setting and restore it; global Wheel and unrelated preferences stay unchanged; no scrollAt call, item mutation or diagnostic packet construction",
                "Keep all four legacy mods in the user's pack; this isolated candidate run does not confer replacement or removal parity"));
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
