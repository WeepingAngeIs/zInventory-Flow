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
 * One exact external-JAR normal-inventory sort against the approved dedicated fixture.
 * No production action calls, inventory writes, synthetic screen dispatch, server
 * driver mod, or direct game packet construction. All inventory actions use XTEST.
 * Console writes are restricted to synthetic setup; later requests and product getters are read-only.
 */
final class InventorySortDriver {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson LINE = new Gson();
    private static Minecraft MC;
    private static final String SCREEN = "net.minecraft.client.gui.screens.inventory.InventoryScreen";
    private static final String CASE = "ui1-normal-inventory-middle-sort";
    private static final String ADDRESS = "127.0.0.1:25566";
    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<Map<String, Object>> CAPTURES = new ArrayList<>();
    private static final Map<String, Long> INPUTS = new LinkedHashMap<>();
    private static final Map<String, Object> METRICS = new LinkedHashMap<>();
    private static Map<String, Object> identity;
    private static Map<String, Long> measuredInputs;
    private static long beforeOperation;
    private static int maximumPlannedClicks;
    private static Path evidence, output;
    private static String run, commit;
    private static int ticks, enteredTick, index;
    private static long started, heartbeat;
    private static boolean initialized, entered, finished, physicalReady, complete;
    private static Slot target;
    private static NativeView before, after;
    private static JsonObject serverBefore, serverAfter, serverResync;
    private static Map<Integer, CompoundTag> authoritativeBefore, authoritativeAfter;
    private static String requestName;
    private static List<Map<String, Object>> results = new ArrayList<>();

    @FunctionalInterface private interface Work { void run() throws Exception; }
    @FunctionalInterface private interface Ready { boolean get() throws Exception; }
    private record Step(String name, Work start, Ready ready, int timeout) {}
    private record NativeView(List<ItemStack> inventory, List<ItemStack> craft, ItemStack result,
                              ItemStack cursor, int menuId, Map<CompoundTag, Integer> totals) {}

    InventorySortDriver() {
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, InventorySortDriver::mousePressed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, InventorySortDriver::mouseReleased);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, InventorySortDriver::mouseDragged);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, InventorySortDriver::keyPressed);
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
        require(Boolean.getBoolean("flowparity.normalInventorySort")
                && !Boolean.getBoolean("flowparity.nativeDistribution")
                && !Boolean.getBoolean("flowparity.uiInventoryRegression")
                && !Boolean.getBoolean("flowparity.settingsUi")
                && !Boolean.getBoolean("flowparity.storageDedicated"), "Only the normal-inventory sort case is allowed");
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
                    && !MC.gameMode.hasInfiniteItems(), "Unexpected identity or creative state");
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
            Object config = Class.forName("dev.anya.inventoryflow.config.FlowConfig").getMethod("get").invoke(null);
            require(config.getClass().getField("sortEnabled").getBoolean(config), "Intended sort default disabled");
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
            snapshot("normal-before", before);
            capture("normal-before", "Exact ui.1 normal inventory: stone before fragmented apples; populated protected crafting and equipment");
            METRICS.put("normal_screen_opened_physically", true);
            METRICS.put("bounded_main_inventory_slots", List.of(9, 35));
            METRICS.put("sort_region_size", 27);
            METRICS.put("initial_main_region_unsorted", true);
        });
        // The original held-cursor guard passed. Retain its exact original
        // records; this continuation retries only the incomplete sort/reopen case.
        verify("reuse-recorded-held-cursor-negative-control", () -> {
            JsonObject prior = read(evidence.resolve("prior/candidate/result.json"));
            require(prior.get("actual_run").getAsString().equals("46960065778")
                    && prior.get("commit").getAsString().equals("0fa09df18e4de655f4a998e60e831cebb5661903")
                    && prior.get("failed_stage").getAsString().equals("authoritative-closed-conservation"),
                    "Unexpected retained interrupted case");
            JsonObject negative = prior.getAsJsonObject("observed_metrics").getAsJsonObject("held_cursor_negative_control");
            require(negative.get("held_count").getAsInt() == 8 && negative.get("unchanged").getAsBoolean()
                    && negative.get("operation_not_started").getAsBoolean()
                    && negative.get("status").getAsString().equals("Place the held stack before sorting"),
                    "Retained held-cursor guard was not established");
            require(read(evidence.resolve("prior/candidate/snapshots/sort-held-before.json")).equals(
                    read(evidence.resolve("prior/candidate/snapshots/sort-held-refused.json"))),
                    "Retained negative snapshots differ");
            JsonObject priorBefore = read(evidence.resolve("prior/candidate/snapshots/normal-before.json"));
            JsonObject currentBefore = read(output.resolve("snapshots/normal-before.json"));
            for (String key : List.of("player_inventory", "crafting_inputs", "crafting_output_preview", "cursor", "owned_component_totals"))
                require(priorBefore.get(key).equals(currentBefore.get(key)), "Unsorted fixture changed from interrupted case: " + key);
            METRICS.put("held_cursor_negative_control", negative);
            METRICS.put("held_cursor_negative_control_reused", true);
            METRICS.put("held_cursor_negative_control_run", "46960065778");
            METRICS.put("held_cursor_negative_control_commit", "0fa09df18e4de655f4a998e60e831cebb5661903");
            METRICS.put("held_cursor_negative_control_reexecuted", false);
        });
        pointPlayer("middle-sort-target-in-bounded-main-region", 9);
        verify("record-sort-operation-boundary", () -> {
            require(!busy() && view().cursor().isEmpty(), "Sort must start idle with empty cursor");
            beforeOperation = operationNumber();
            measuredInputs = new LinkedHashMap<>(INPUTS);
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
                    && delta.getOrDefault("mouse_dragged", 0L) == 0, "Measured middle-click sequence differs");
            int completed = ((Number) executorRead("completedClicks")).intValue();
            require(maximumPlannedClicks > 0 && completed == maximumPlannedClicks, "Not every planned click completed");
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
            snapshot("normal-after-sort", after);
            capture("normal-after-sort", "Physical middle click consolidated 20 plain apples, kept nine named apples separate, sorted stone; protected slots unchanged");
            writeResult(null);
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
            require(authoritativeAfter.equals(inventoryFromServer(read(evidence.resolve("prior/server/responses/03-after-close.json")))),
                    "Closed inventory differs from the original interrupted case");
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
            METRICS.put("closed_inventory_matches_retained_attempt", true);
            METRICS.put("server_before_totals", printableTotals(totals(authoritativeBefore.values().stream().toList())));
            METRICS.put("server_after_totals", printableTotals(totals(authoritativeAfter.values().stream().toList())));
            METRICS.put("server_before_inventory", printableInventory(authoritativeBefore));
            METRICS.put("server_after_inventory", printableInventory(authoritativeAfter));
            METRICS.put("server_item_count_before", authoritativeBefore.values().stream().mapToInt(t -> t.getInt("count")).sum());
            METRICS.put("server_item_count_after_close", authoritativeAfter.values().stream().mapToInt(t -> t.getInt("count")).sum());
            METRICS.put("server_component_identities", totals(authoritativeBefore.values().stream().toList()).size());
            capture("normal-after-close", "Normal inventory closed: one crafting stone returned exactly once; all 35 owned items reconciled");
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
            snapshot("normal-after-reopen", reopened);
            capture("normal-after-reopen", "Actual normal inventory reopened: apples 20 and named nine, stone two after normal crafting return; empty crafting/cursor; authoritative inventory matches");
        });
        close("final-normal-close");
        verify("final-physical-release-and-result", () -> {
            ParityX11.releaseAll();
            for (int button : List.of(GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_MOUSE_BUTTON_RIGHT, GLFW.GLFW_MOUSE_BUTTON_MIDDLE))
                require(GLFW.glfwGetMouseButton(MC.getWindow().getWindow(), button) != GLFW.GLFW_PRESS, "Physical button still held");
            require(MC.getSingleplayerServer() == null && MC.screen == null, "Unexpected final connection/screen");
            METRICS.put("guard_observed", true); METRICS.put("function_observed", true);
            METRICS.put("physical_inputs_released", true);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", CASE); row.put("input_method", "physical_x11");
            row.put("screen_class", SCREEN); row.put("outcome", new LinkedHashMap<>(METRICS));
            row.put("conservation_passed", true); row.put("protected_unchanged", true);
            row.put("before", "candidate/snapshots/normal-before.json");
            row.put("after", "candidate/snapshots/normal-after-sort.json");
            row.put("server_before", "server/responses/02-before-open.json");
            row.put("server_after", "server/responses/03-after-close.json");
            row.put("server_resync", "server/responses/04-after-resync.json");
            row.put("actual_run", run); row.put("commit", commit); row.put("captures", List.copyOf(CAPTURES));
            results.add(row);
        });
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
        verify(name + "-actual-hover", InventorySortDriver::verifyHover);
    }
    private static void pointMenu(String name, int menuSlot) {
        delay(name, 18, () -> point(container().getMenu().getSlot(menuSlot)));
        verify(name + "-actual-hover", InventorySortDriver::verifyHover);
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
        if (kind.equals("step-start")) System.out.println("FLOW_NORMAL_SORT " + LINE.toJson(row));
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
        value.put("scope", "One exact ui.1 physical middle-click sort in the ordinary player inventory, with the retained held-cursor refusal, populated protected slots and authoritative close/reopen conservation");
        value.put("normal_inventory_sort", true);
        value.put("ui_inventory_regression", false); value.put("native_distribution", false);
        value.put("limitations", List.of(
                "No Accessories or Storage sort is enabled or invoked; their native custom slots remain outside generic sorting",
                "The complete Unyielding pack, legacy relaunch, new latency injection and new headless checks are outside this check",
                "Approved Accessories and Anya Storage remain loaded; their menus and previously passing gestures are not repeated",
                "The held-cursor negative control is retained from run 46960065778 and not reexecuted; only the incomplete sort/reopen case is retried",
                "The earlier close assertion incorrectly expected an empty hotbar destination; observed vanilla crafting return merges into the main stone stack",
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
