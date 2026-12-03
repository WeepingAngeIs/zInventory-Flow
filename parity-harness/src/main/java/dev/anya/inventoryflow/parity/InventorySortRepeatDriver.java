package dev.anya.inventoryflow.parity;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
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

/**
 * One native second-sort idempotence sequence on exact ui.1; the first sort is necessary setup.
 * No production action calls, inventory writes, synthetic screen dispatch, server
 * driver mod, or direct game packet construction. All inventory actions use XTEST.
 * Console writes are restricted to synthetic setup; later requests and product getters are read-only.
 */
final class InventorySortRepeatDriver {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson LINE = new Gson();
    private static Minecraft MC;
    private static final String SCREEN = "net.minecraft.client.gui.screens.inventory.InventoryScreen";
    private static final String CASE = "ui1-normal-inventory-sort-idempotence";
    private static final String ADDRESS = "127.0.0.1:25566";
    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<Map<String, Object>> CAPTURES = new ArrayList<>();
    private static final Map<String, Long> INPUTS = new LinkedHashMap<>();
    private static final Map<String, Object> METRICS = new LinkedHashMap<>();
    private static Map<String, Object> identity;
    private static Map<String, Long> measuredInputs;
    private static long beforeOperation;
    private static int maximumPlannedClicks;
    private static long secondBeforeOperation;
    private static int secondBeforeCompletedClicks, secondBeforeStateId;
    private static JsonElement originalConfig;
    private static JsonObject reuse;
    private static String inputPhase = "none";
    private static final List<Map<String, Object>> MIDDLE_EVENTS = new ArrayList<>();
    private static Path evidence, output;
    private static String run, commit;
    private static int ticks, enteredTick, index;
    private static long started, heartbeat;
    private static boolean initialized, entered, finished, physicalReady, complete;
    private static Slot target;
    private static NativeView before, after, afterSecond;
    private static JsonObject serverBefore, serverAfter, serverResync;
    private static Map<Integer, CompoundTag> authoritativeBefore, authoritativeAfter;
    private static String requestName;
    private static List<Map<String, Object>> results = new ArrayList<>();

    @FunctionalInterface private interface Work { void run() throws Exception; }
    @FunctionalInterface private interface Ready { boolean get() throws Exception; }
    private record Step(String name, Work start, Ready ready, int timeout) {}
    private record NativeView(List<ItemStack> inventory, List<ItemStack> craft, ItemStack result,
                              ItemStack cursor, int menuId, Map<CompoundTag, Integer> totals) {}

    InventorySortRepeatDriver() {
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, InventorySortRepeatDriver::mousePressed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, InventorySortRepeatDriver::mouseReleased);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, InventorySortRepeatDriver::mouseDragged);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, InventorySortRepeatDriver::keyPressed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, InventorySortRepeatDriver::mouseScrolled);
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
        require(Boolean.getBoolean("flowparity.normalInventorySortRepeat")
                && !Boolean.getBoolean("flowparity.normalInventorySort")
                && !Boolean.getBoolean("flowparity.normalInventorySortOff")
                && !Boolean.getBoolean("flowparity.chestSort")
                && !Boolean.getBoolean("flowparity.storageMovement")
                && !Boolean.getBoolean("flowparity.chestWheel")
                && !Boolean.getBoolean("flowparity.chestWheelUp")
                && !Boolean.getBoolean("flowparity.chestWheelFull")
                && !Boolean.getBoolean("flowparity.nativeDistribution")
                && !Boolean.getBoolean("flowparity.uiInventoryRegression")
                && !Boolean.getBoolean("flowparity.settingsUi")
                && !Boolean.getBoolean("flowparity.storageDedicated"), "Only the consecutive normal-inventory sort sequence is allowed");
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
                        new ServerData("Disposable normal-inventory fixture", ADDRESS, ServerData.Type.OTHER), false, null),
                () -> MC.player != null && MC.level != null && MC.getConnection() != null
                        && MC.screen == null && MC.getOverlay() == null && MC.player.tickCount > 40, 2400);
        verify("dedicated-client-identity", () -> {
            require(MC.getSingleplayerServer() == null, "Integrated server is forbidden in this case");
            require(MC.getUser().getName().equals("FlowParityCI") && MC.gameMode != null
                    && !MC.gameMode.hasInfiniteItems() && !MC.player.hasPermissions(2), "Unexpected identity or creative state");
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
            originalConfig = config();
            require(originalConfig.getAsJsonObject().get("sortEnabled").getAsBoolean(), "Intended sort default disabled");
            Files.writeString(output.resolve("config-before.json"), JSON.toJson(originalConfig) + "\n");
            reuse = read(evidence.resolve("normal-sort-repeat-reuse.json"));
            METRICS.put("ordinary_non_operator_player", true);
        });
        request(2, "before-open");
        verify("authoritative-inventory-before-entry", () -> {
            serverBefore = response("02-before-open");
            authoritativeBefore = inventoryFromServer(serverBefore);
            require(authoritativeBefore.equals(inventoryFromClient()), "Client disagrees with dedicated inventory before opening");
            require(serverBefore.get("ground_items_absent").getAsBoolean(), "Unexpected ground item before sort");
            METRICS.put("authoritative_before_client_match", true);
        });
        open("open-normal-inventory");
        // Rearrange only the approved existing items with physical clicks. One
        // stone populates crafting; the other precedes apples to require reordering.
        pointPlayer("pick-up-two-existing-stones", 13);
        delay("physical-stone-pickup", 35, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        verify("held-two-stones", () -> require(container().getMenu().getCarried().is(Items.STONE)
                && container().getMenu().getCarried().getCount() == 2, "Physical stone pickup failed"));
        pointMenu("one-stone-to-protected-crafting", 1);
        delay("physical-place-one-crafting-stone", 35, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_RIGHT));
        verify("one-stone-still-held", () -> require(container().getMenu().getCarried().is(Items.STONE)
                && container().getMenu().getCarried().getCount() == 1
                && container().getMenu().getSlot(1).getItem().getCount() == 1, "Physical crafting split failed"));
        pointPlayer("swap-existing-stone-before-apples", 9);
        delay("physical-stone-apple-swap", 35, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        verify("eight-original-apples-held", () -> require(container().getMenu().getCarried().is(Items.APPLE)
                && container().getMenu().getCarried().getCount() == 8, "Physical swap failed"));
        pointPlayer("return-eight-apples-to-empty-main-slot", 14);
        delay("physical-apple-placement", 35, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        verify("record-normal-before", () -> {
            before = view();
            require(before.cursor().isEmpty() && before.inventory().get(9).is(Items.STONE)
                    && before.inventory().get(9).getCount() == 1 && before.inventory().get(14).getCount() == 8,
                    "Main-region disorder not established through physical input");
            require(before.result().is(Items.STONE_BUTTON) && before.craft().getFirst().is(Items.STONE)
                    && before.craft().getFirst().getCount() == 1, "Populated protected crafting slots absent");
            require(before.totals().equals(totals(authoritativeBefore.values().stream().toList())),
                    "Physical setup changed exact owned components");
            require(before.totals().values().stream().mapToInt(Integer::intValue).sum() == 35
                    && before.totals().size() == 7, "Approved 35-item/seven-identity baseline differs");
            require(!orderedAndMerged(before.inventory().subList(9, 36)), "A real reorder must be necessary");
            snapshot("sort-repeat-before", before);
            capture("sort-repeat-before", "Exact ui.1 consecutive-sort sequence: five of 27 main slots occupied, fragmented apples after stone; protected crafting, hotbar, armor and offhand populated");
            METRICS.put("normal_screen_opened_physically", true);
            METRICS.put("bounded_main_inventory_slots", List.of(9, 35));
            METRICS.put("sort_region_size", 27);
            METRICS.put("initial_main_region_unsorted", true);
            long occupied = before.inventory().subList(9, 36).stream().filter(stack -> !stack.isEmpty()).count();
            require(occupied == 5, "Approved partially occupied inventory differs");
            METRICS.put("main_occupied_before", occupied); METRICS.put("main_empty_before", 27 - occupied);
        });
        verify("reuse-exact-enabled-and-cursor-controls", () -> {
            JsonObject positive = read(evidence.resolve(reuse.get("comparison_result").getAsString()));
            require(positive.get("actual_run").getAsString().equals("46962422019")
                    && positive.get("commit").getAsString().equals("55c8202c3e27741db93d703a1a66763adb17b9cf")
                    && positive.get("status").getAsString().equals("completed_observations"), "Retained enabled sort identity differs");
            JsonObject outcome = positive.getAsJsonArray("scenario_results").get(0).getAsJsonObject().getAsJsonObject("outcome");
            require(outcome.get("operation_delta").getAsInt() == 1 && outcome.get("server_confirmed_clicks").getAsInt() == 12
                    && outcome.get("protected_slots_unchanged_during_sort").getAsBoolean(), "Retained enabled sort incomplete");
            JsonObject negative = read(evidence.resolve(reuse.get("held_cursor_result").getAsString()));
            require(negative.get("actual_run").getAsString().equals("46960065778")
                    && negative.get("commit").getAsString().equals("0fa09df18e4de655f4a998e60e831cebb5661903")
                    && negative.get("failed_stage").getAsString().equals("authoritative-closed-conservation"), "Retained cursor guard identity differs");
            JsonObject guard = negative.getAsJsonObject("observed_metrics").getAsJsonObject("held_cursor_negative_control");
            require(guard.get("held_count").getAsInt() == 8 && guard.get("unchanged").getAsBoolean()
                    && guard.get("operation_not_started").getAsBoolean()
                    && guard.get("status").getAsString().equals("Place the held stack before sorting"), "Retained cursor guard incomplete");
            Path negativeDirectory = evidence.resolve(reuse.get("held_cursor_result").getAsString()).getParent();
            require(read(negativeDirectory.resolve("snapshots/sort-held-before.json")).equals(
                    read(negativeDirectory.resolve("snapshots/sort-held-refused.json"))), "Retained cursor guard snapshots differ");
            JsonObject enabledBefore = read(evidence.resolve(reuse.get("enabled_before_snapshot").getAsString()));
            JsonObject currentBefore = read(output.resolve("snapshots/sort-repeat-before.json"));
            for (String key : List.of("player_inventory", "crafting_inputs", "crafting_output_preview", "cursor", "owned_component_totals"))
                require(enabledBefore.get(key).equals(currentBefore.get(key)), "Sequence setup differs from retained enabled baseline: " + key);
            METRICS.put("exact_enabled_control_reused", true); METRICS.put("first_sort_repeated_as_sequence_setup", true);
            METRICS.put("enabled_control_run", "46962422019"); METRICS.put("enabled_control_commit", "55c8202c3e27741db93d703a1a66763adb17b9cf");
            METRICS.put("same_unsorted_fixture_as_retained_first_sort", true);
            METRICS.put("held_cursor_negative_control", guard); METRICS.put("held_cursor_negative_control_reused", true);
            METRICS.put("held_cursor_negative_control_run", "46960065778");
            METRICS.put("held_cursor_negative_control_commit", "0fa09df18e4de655f4a998e60e831cebb5661903");
            METRICS.put("held_cursor_negative_control_reexecuted", false);
        });
        pointPlayer("middle-sort-target-in-bounded-main-region", 9);
        verify("record-sort-operation-boundary", () -> {
            require(!busy() && view().cursor().isEmpty(), "Sort must start idle with empty cursor");
            beforeOperation = operationNumber();
            measuredInputs = new LinkedHashMap<>(INPUTS); inputPhase = "first_sort";
        });
        step("physical-middle-click-and-server-acknowledgements", () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_MIDDLE), () -> {
            long number = operationNumber();
            if (number == beforeOperation) {
                require(ticks - enteredTick < 60, "Physical middle click did not start the intended normal-inventory sort");
                return false;
            }
            require(number == beforeOperation + 1, "Unexpected additional sort operation");
            maximumPlannedClicks = Math.max(maximumPlannedClicks, ((Number) executorRead("totalClicks")).intValue());
            if (busy()) return false;
            require(status().startsWith("Complete") && ((Number) executorRead("completedClicks")).intValue() > 0,
                    "Sort stopped before server-confirmed completion: " + status());
            return true;
        }, 800);
        delay("normal-sort-server-settle", 35, () -> {});
        verify("record-normal-sort-after", () -> {
            after = view();
            require(before.menuId() == after.menuId() && after.cursor().isEmpty(), "Sort changed menu or retained a cursor");
            require(before.totals().equals(after.totals()), "Sort changed exact owned item/component totals");
            require(!same(before.inventory().subList(9, 36), after.inventory().subList(9, 36))
                    && orderedAndMerged(after.inventory().subList(9, 36)), "Normal region did not reorder and consolidate");
            require(after.inventory().get(9).getCount() == 20
                    && ItemStack.isSameItemSameComponents(after.inventory().get(9), before.inventory().get(10))
                    && after.inventory().get(10).getCount() == 9
                    && ItemStack.isSameItemSameComponents(after.inventory().get(10), before.inventory().get(12))
                    && after.inventory().get(11).getCount() == 1
                    && ItemStack.isSameItemSameComponents(after.inventory().get(11), before.inventory().get(9)),
                    "Sorted normal inventory differs from exact expected identities/counts");
            for (int i = 12; i < 36; i++) require(after.inventory().get(i).isEmpty(), "Unexpected remaining main stack: " + i);
            protectedEqual(before, after);
            Map<String, Long> delta = inputDelta();
            require(delta.getOrDefault("mouse_pressed", 0L) == 1 && delta.getOrDefault("mouse_released", 0L) == 1
                    && delta.getOrDefault("mouse_dragged", 0L) == 0 && delta.getOrDefault("mouse_scrolled", 0L) == 0
                    && delta.getOrDefault("key_pressed", 0L) == 0, "Measured middle-click sequence differs");
            int completed = ((Number) executorRead("completedClicks")).intValue();
            require(maximumPlannedClicks == 12 && completed == maximumPlannedClicks, "Expected first-sort plan did not fully complete");
            requireMiddle("first_sort", 1);
            require(after.inventory().subList(9, 36).stream().filter(stack -> !stack.isEmpty()).count() == 3,
                    "Sorted occupied region differs");
            METRICS.put("main_occupied_after_first", 3); METRICS.put("main_empty_after_first", 24);
            METRICS.put("physical_event_counts", delta);
            METRICS.put("server_confirmed_clicks", completed);
            METRICS.put("operation_delta", operationNumber() - beforeOperation);
            METRICS.put("sort_completion_status", status());
            METRICS.put("ascending_registry_ids_and_merged", true);
            METRICS.put("region_changed", true);
            METRICS.put("cursor_empty", true);
            METRICS.put("protected_slots_unchanged_during_sort", true);
            METRICS.put("owned_component_totals_equal", true);
            METRICS.put("sorted_main_counts", List.of(20, 9, 1));
            METRICS.put("sorted_main_identities", List.of("plain apples", "differently named apples", "stone"));
            snapshot("sort-repeat-first", after);
            capture("sort-repeat-first", "First native middle-click establishes the second-click precondition: plain apples twenty, distinct named apples nine, stone one; protected slots and components conserved");
            JsonObject priorAfter = read(evidence.resolve(reuse.get("comparison_result").getAsString()).getParent().resolve("snapshots/normal-after-sort.json"));
            JsonObject currentAfter = read(output.resolve("snapshots/sort-repeat-first.json"));
            for (String key : List.of("player_inventory", "crafting_inputs", "crafting_output_preview", "cursor", "owned_component_totals"))
                require(priorAfter.get(key).equals(currentAfter.get(key)), "First sort differs from retained exact result: " + key);
            METRICS.put("first_sort_matches_retained_result", true); inputPhase = "none";
            writeResult(null);
        });
        pointPlayer("second-middle-click-same-main-slot", 9);
        verify("record-second-sort-boundary", () -> {
            require(!busy() && config().equals(originalConfig) && equalView(after, view())
                    && view().cursor().isEmpty() && orderedAndMerged(view().inventory().subList(9, 36)),
                    "Second sort did not begin at the completed first-sort state");
            require(target.index == 9 && target.getContainerSlot() == 9 && target.container == MC.player.getInventory(),
                    "Second sort pointer left the ordinary main region");
            secondBeforeOperation = operationNumber();
            secondBeforeCompletedClicks = ((Number) executorRead("completedClicks")).intValue();
            secondBeforeStateId = container().getMenu().getStateId();
            measuredInputs = new LinkedHashMap<>(INPUTS); inputPhase = "second_sort";
        });
        step("physical-second-middle-click-idempotence", () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_MIDDLE), () -> {
            require(!busy() && operationNumber() == secondBeforeOperation
                    && ((Number) executorRead("completedClicks")).intValue() == secondBeforeCompletedClicks,
                    "Second sort started additional item interactions");
            if (ticks - enteredTick < 60) return false;
            require(status().equals("Sorting main inventory: nothing to move"), "Enabled second sort did not reach safe no-op: " + status());
            return true;
        }, 300);
        verify("record-second-sort-after", () -> {
            afterSecond = view(); require(equalView(after, afterSecond), "Second sort changed a slot, component or cursor");
            protectedEqual(before, afterSecond);
            require(container().getMenu().getStateId() == secondBeforeStateId && config().equals(originalConfig),
                    "Second sort changed the active server state or preferences");
            Map<String, Long> delta = inputDelta();
            require(delta.getOrDefault("mouse_pressed", 0L) == 1 && delta.getOrDefault("mouse_released", 0L) == 1
                    && delta.getOrDefault("mouse_dragged", 0L) == 0 && delta.getOrDefault("key_pressed", 0L) == 0
                    && delta.getOrDefault("mouse_scrolled", 0L) == 0, "Second native input sequence differs");
            requireMiddle("second_sort", 2);
            METRICS.put("second_physical_event_counts", delta); METRICS.put("middle_events", List.copyOf(MIDDLE_EVENTS));
            METRICS.put("second_operation_delta", operationNumber() - secondBeforeOperation);
            METRICS.put("second_completed_click_delta", ((Number) executorRead("completedClicks")).intValue() - secondBeforeCompletedClicks);
            METRICS.put("second_noop_observation_ticks", 60); METRICS.put("second_sort_status", status());
            METRICS.put("second_sort_idempotent", true); METRICS.put("second_all_slots_cursor_components_unchanged", true);
            METRICS.put("second_state_id_unchanged", true); METRICS.put("second_before_state_id", secondBeforeStateId);
            METRICS.put("second_after_state_id", container().getMenu().getStateId());
            METRICS.put("same_screen_and_menu_through_both_clicks", true);
            snapshot("sort-repeat-second", afterSecond);
            capture("sort-repeat-second", "Second native middle-click on the same enabled inventory reports nothing to move: zero new operations/clicks; all slots, components, protected crafting and cursor identical to the first result");
            inputPhase = "none"; writeResult(null);
        });
        close("close-normal-inventory");
        delay("normal-crafting-return-settle", 50, () -> {});
        request(3, "after-close");
        verify("authoritative-closed-conservation", () -> {
            serverAfter = response("03-after-close");
            authoritativeAfter = inventoryFromServer(serverAfter);
            require(totals(authoritativeBefore.values().stream().toList()).equals(totals(authoritativeAfter.values().stream().toList())),
                    "Dedicated authoritative component totals changed");
            require(authoritativeAfter.equals(inventoryFromClient()), "Client differs from authoritative closed inventory");
            Map<Integer, CompoundTag> expected = new TreeMap<>();
            for (int i = 0; i < after.inventory().size(); i++) if (!after.inventory().get(i).isEmpty())
                expected.put(i, stackTag(after.inventory().get(i)));
            // Vanilla returns crafting through Inventory.add, which merges the
            // stone into its compatible main stack before choosing an empty slot.
            CompoundTag returnedStone = expected.get(11).copy();
            require(returnedStone.getInt("count") == 1 && before.craft().getFirst().getCount() == 1,
                    "Unexpected crafting-return baseline");
            returnedStone.putInt("count", 2); // Expected record only; never assigned to a game inventory.
            expected.put(11, returnedStone);
            require(expected.equals(authoritativeAfter), "Normal close did not merge exactly the one returned crafting stone");
            require(authoritativeAfter.equals(inventoryFromServer(read(evidence.resolve(reuse.get("comparison_result").getAsString()).getParent().getParent().resolve("server/responses/03-after-close.json")))),
                    "Closed inventory differs from retained exact first-sort result");
            for (int slot : List.of(0, 2, 39, 40)) require(java.util.Objects.equals(authoritativeBefore.get(slot), authoritativeAfter.get(slot)),
                    "Protected occupied server slot changed: " + slot);
            require(serverBefore.get("chest_snbt").getAsString().equals(serverAfter.get("chest_snbt").getAsString())
                    && serverBefore.get("cube_snbt").getAsString().equals(serverAfter.get("cube_snbt").getAsString()),
                    "Physical chest or native Storage cube changed");
            require(serverAfter.get("ground_items_absent").getAsBoolean(), "Sort dropped an owned item");
            require(MC.player.containerMenu.getCarried().isEmpty(), "Closed inventory retained a cursor");
            METRICS.put("server_component_totals_equal", true);
            METRICS.put("server_protected_slots_unchanged", true);
            METRICS.put("physical_chest_and_cube_unchanged", true);
            METRICS.put("no_ground_item_created", true);
            METRICS.put("authoritative_after_client_match", true);
            METRICS.put("normal_crafting_returned_once", true);
            METRICS.put("crafting_return_merged_into_main_slot", 11);
            METRICS.put("stone_count_after_close", 2);
            METRICS.put("closed_inventory_matches_retained_first_sort", true);
            METRICS.put("server_before_totals", printableTotals(totals(authoritativeBefore.values().stream().toList())));
            METRICS.put("server_after_totals", printableTotals(totals(authoritativeAfter.values().stream().toList())));
            METRICS.put("server_before_inventory", printableInventory(authoritativeBefore));
            METRICS.put("server_after_inventory", printableInventory(authoritativeAfter));
            METRICS.put("server_item_count_before", authoritativeBefore.values().stream().mapToInt(t -> t.getInt("count")).sum());
            METRICS.put("server_item_count_after_close", authoritativeAfter.values().stream().mapToInt(t -> t.getInt("count")).sum());
            METRICS.put("server_component_identities", totals(authoritativeBefore.values().stream().toList()).size());
        });
        open("reopen-normal-inventory");
        delay("normal-reopen-server-settle", 35, () -> {});
        request(4, "after-resync");
        verify("authoritative-normal-reopen", () -> {
            serverResync = response("04-after-resync");
            require(authoritativeAfter.equals(inventoryFromServer(serverResync))
                    && authoritativeAfter.equals(inventoryFromClient()), "Reopen changed or ghosted inventory");
            NativeView reopened = view();
            require(reopened.cursor().isEmpty(), "Cursor survived inventory reopen");
            for (int i = 0; i <= 4; i++) require(container().getMenu().getSlot(i).getItem().isEmpty(), "Crafting survived close/reopen");
            require(same(after.inventory().subList(9, 11), reopened.inventory().subList(9, 11))
                    && same(after.inventory().subList(12, 36), reopened.inventory().subList(12, 36))
                    && ItemStack.isSameItemSameComponents(after.inventory().get(11), reopened.inventory().get(11))
                    && reopened.inventory().get(11).getCount() == 2
                    && orderedAndMerged(reopened.inventory().subList(9, 36)),
                    "Reopened main inventory differs after the single normal crafting return");
            require(serverResync.get("ground_items_absent").getAsBoolean(), "Ground item appeared after reopen");
            METRICS.put("reopened_inventory_matches_server", true);
            METRICS.put("sorted_order_preserved_after_reopen", true);
            METRICS.put("cursor_and_crafting_empty_after_reopen", true);
            METRICS.put("sorted_main_counts_after_reopen", List.of(20, 9, 2));
            METRICS.put("server_item_count_after_reopen", inventoryFromServer(serverResync).values().stream().mapToInt(t -> t.getInt("count")).sum());
            METRICS.put("server_reopened_inventory", printableInventory(inventoryFromServer(serverResync)));
            METRICS.put("server_inventory_flow_installed", false);
            METRICS.put("server_diagnostic_mod_installed", false);
            snapshot("sort-repeat-reopened", reopened);
            capture("sort-repeat-reopened", "Both native sorts followed by physical close/reopen: plain apples twenty, named apples nine, stone two after normal crafting return; protected slots and all thirty-five items match the dedicated server");
        });
        close("final-normal-close");
        verify("final-physical-release-and-result", () -> {
            ParityX11.releaseAll();
            for (int button : List.of(GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_MOUSE_BUTTON_RIGHT, GLFW.GLFW_MOUSE_BUTTON_MIDDLE))
                require(GLFW.glfwGetMouseButton(MC.getWindow().getWindow(), button) != GLFW.GLFW_PRESS, "Physical button still held");
            require(MC.getSingleplayerServer() == null && MC.screen == null, "Unexpected final connection/screen");
            require(config().equals(originalConfig) && inventoryFromClient().equals(authoritativeAfter), "Final preferences or player state changed");
            Files.writeString(output.resolve("config-after.json"), JSON.toJson(config()) + "\n");
            Files.writeString(output.resolve("middle-events.json"), JSON.toJson(MIDDLE_EVENTS) + "\n");
            METRICS.put("original_config_unchanged", true);
            METRICS.put("guard_observed", true); METRICS.put("function_observed", true);
            METRICS.put("physical_inputs_released", true);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", CASE); row.put("input_method", "physical_x11");
            row.put("screen_class", SCREEN); row.put("outcome", new LinkedHashMap<>(METRICS));
            row.put("conservation_passed", true); row.put("protected_unchanged", true);
            row.put("before", "candidate/snapshots/sort-repeat-before.json");
            row.put("after", "candidate/snapshots/sort-repeat-second.json");
            row.put("after_first", "candidate/snapshots/sort-repeat-first.json");
            row.put("after_reopen", "candidate/snapshots/sort-repeat-reopened.json");
            row.put("server_before", "server/responses/02-before-open.json");
            row.put("server_after", "server/responses/03-after-close.json");
            row.put("server_resync", "server/responses/04-after-resync.json");
            row.put("actual_run", run); row.put("commit", commit); row.put("captures", List.copyOf(CAPTURES));
            results.add(row);
        });
    }

    private static JsonElement config() throws Exception {
        return JSON.toJsonTree(Class.forName("dev.anya.inventoryflow.config.FlowConfig").getMethod("get").invoke(null));
    }
    private static void requireMiddle(String phase, int count) {
        require(MIDDLE_EVENTS.size() == count, "Unexpected middle-click count");
        Map<String, Object> observed = MIDDLE_EVENTS.getLast();
        require(phase.equals(observed.get("phase")) && Boolean.TRUE.equals(observed.get("canceled"))
                && Integer.valueOf(9).equals(observed.get("hovered_menu_slot")), "Enabled native sort input ownership differs");
    }
    private static boolean equalView(NativeView left, NativeView right) {
        return left.menuId() == right.menuId() && same(left.inventory(), right.inventory()) && same(left.craft(), right.craft())
                && ItemStack.matches(left.result(), right.result()) && ItemStack.matches(left.cursor(), right.cursor())
                && left.totals().equals(right.totals());
    }
    private static void protectedEqual(NativeView left, NativeView right) {
        for (int i = 0; i < left.inventory().size(); i++) if (i < 9 || i >= 36)
            require(ItemStack.matches(left.inventory().get(i), right.inventory().get(i)), "Protected player slot changed: " + i);
        require(same(left.craft(), right.craft()) && ItemStack.matches(left.result(), right.result()),
                "Protected crafting input/output changed");
    }
    private static boolean orderedAndMerged(List<ItemStack> region) {
        String priorId = ""; boolean empty = false;
        for (int i = 0; i < region.size(); i++) {
            ItemStack stack = region.get(i);
            if (stack.isEmpty()) { empty = true; continue; }
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if (empty || id.compareTo(priorId) < 0) return false;
            priorId = id;
            for (int j = i + 1; j < region.size(); j++) if (!region.get(j).isEmpty()
                    && ItemStack.isSameItemSameComponents(stack, region.get(j)) && stack.getCount() < stack.getMaxStackSize()) return false;
        }
        return true;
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
        delay(name + "-physical-E", 45, () -> ParityX11.tap(GLFW.GLFW_KEY_E));
        step(name + "-actual-InventoryScreen", () -> {}, () -> screenName().equals(SCREEN)
                && MC.player.containerMenu == MC.player.inventoryMenu
                && container().getMenu().getClass().getName().equals("net.minecraft.world.inventory.InventoryMenu")
                && container().getMenu().slots.size() == 46, 400);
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
        require(screen.getClass().getName().equals(SCREEN), "Native screen changed");
        List<ItemStack> inventory = new ArrayList<>(), craft = new ArrayList<>();
        for (int i = 0; i < MC.player.getInventory().getContainerSize(); i++) inventory.add(MC.player.getInventory().getItem(i).copy());
        for (int i = 1; i <= 4; i++) craft.add(screen.getMenu().getSlot(i).getItem().copy());
        ItemStack cursor = screen.getMenu().getCarried().copy();
        List<CompoundTag> owned = new ArrayList<>();
        for (ItemStack stack : inventory) if (!stack.isEmpty()) owned.add(stackTag(stack));
        for (ItemStack stack : craft) if (!stack.isEmpty()) owned.add(stackTag(stack));
        if (!cursor.isEmpty()) owned.add(stackTag(cursor));
        return new NativeView(inventory, craft, screen.getMenu().getSlot(0).getItem().copy(),
                cursor, screen.getMenu().containerId, totals(owned));
    }
    private static void snapshot(String name, NativeView view) throws Exception {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("scope", "Normal inventory client view; authoritative dedicated pre-open/closed inventory audits are separate");
        data.put("synthetic_data_only", true); data.put("actual_run", run); data.put("commit", commit);
        data.put("screen_class", screenName()); data.put("container_id", view.menuId());
        data.put("server_state_id", container().getMenu().getStateId());
        data.put("player_inventory", view.inventory().stream().map(s -> s.saveOptional(MC.level.registryAccess()).toString()).toList());
        data.put("crafting_inputs", view.craft().stream().map(s -> s.saveOptional(MC.level.registryAccess()).toString()).toList());
        data.put("crafting_output_preview", view.result().saveOptional(MC.level.registryAccess()).toString());
        data.put("cursor", view.cursor().saveOptional(MC.level.registryAccess()).toString());
        data.put("owned_component_totals", printableTotals(view.totals()));
        data.put("ownership_accounting", "Player inventory plus actual crafting inputs plus cursor; excludes output preview and duplicate equipment wrappers");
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
        verify(name + "-actual-hover", InventorySortRepeatDriver::verifyHover);
    }
    private static void pointMenu(String name, int menuSlot) {
        delay(name, 18, () -> point(container().getMenu().getSlot(menuSlot)));
        verify(name + "-actual-hover", InventorySortRepeatDriver::verifyHover);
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
    private static void mousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && initialized && !finished) {
            try {
                Slot hovered = screenName().equals(SCREEN) ? (Slot) field(container(), "hoveredSlot") : null;
                Map<String, Object> observed = Map.of("phase", inputPhase, "button", event.getButton(), "canceled", event.isCanceled(),
                        "tick", ticks, "hovered_menu_slot", hovered == null ? -1 : hovered.index, "screen", screenName());
                MIDDLE_EVENTS.add(observed);
            } catch (Exception error) { throw new IllegalStateException(error); }
        }
        input("mouse_pressed", Map.of("button", event.getButton(), "canceled", event.isCanceled()));
    }
    private static void mouseScrolled(ScreenEvent.MouseScrolled.Pre event) {
        input("mouse_scrolled", Map.of("delta_y", event.getScrollDeltaY(), "canceled", event.isCanceled()));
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
        if (kind.equals("step-start")) System.out.println("FLOW_NORMAL_SORT_REPEAT " + LINE.toJson(row));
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
        value.put("scope", "One consecutive native two-click sequence in partially occupied ordinary inventory: first sort is required setup, second must be idempotent; retained OFF/cursor/wheel/Storage cases are not rerun");
        value.put("normal_inventory_sort_repeat", true); value.put("normal_inventory_sort", false);
        value.put("normal_inventory_sort_off", false); value.put("chest_sort", false); value.put("storage_movement", false);
        value.put("chest_wheel", false); value.put("chest_wheel_up", false); value.put("chest_wheel_full", false);
        value.put("ui_inventory_regression", false); value.put("native_distribution", false);
        value.put("limitations", List.of(
                "No Accessories or Storage sort is enabled or invoked; their native custom slots remain outside generic sorting",
                "The complete Unyielding pack, legacy relaunch, new latency injection and new headless checks are outside this check",
                "Approved Accessories and Anya Storage remain loaded; their menus and previously passing gestures are not repeated",
                "A first native sort is necessary setup for the uncovered consecutive second-click boundary; the complete previous matrices and OFF/cursor controls are retained without rerun",
                "This is five occupied main slots consolidated to three, with an empty cursor; other occupancy layouts, rapid/in-flight clicks, custom slots and legacy parity are outside scope",
                "Console setup uses only approved synthetic items; all later queries are read-only and measured actions use physical XTEST input",
                "Public product getters observe operation status only; no direct sortAt call, game inventory write or driver-generated packet",
                "Previously completed inventory/native/integrated/legacy/headless evidence retains its exact original run and candidate"));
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
