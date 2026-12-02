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
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.components.Button;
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
 * One external-JAR native gesture against an unmodified dedicated distribution.
 * No production imports/calls, inventory writes, synthetic screen dispatch, server
 * driver mod, or direct game packet construction. All inventory actions use XTEST.
 * Console writes are restricted to synthetic setup; later requests are read-only.
 */
final class NativeDedicatedDriver {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson LINE = new Gson();
    private static Minecraft MC;
    private static final String SCREEN = "io.wispforest.accessories.client.gui.AccessoriesExperimentalScreen";
    private static final boolean UI_REGRESSION = Boolean.getBoolean("flowparity.uiInventoryRegression");
    private static final boolean DISTRIBUTION = Boolean.getBoolean("flowparity.nativeDistribution");
    private static final String SETTINGS = "dev.anya.inventoryflow.client.FlowSettingsScreen";
    private static final String CASE = DISTRIBUTION ? "ui1-accessories-dedicated-right-distribution"
            : UI_REGRESSION ? "ui1-settings-return-accessories-protected-gather"
            : "accessories-experimental-protected-slot-crossing";
    private static final String ADDRESS = "127.0.0.1:25566";
    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<Map<String, Object>> CAPTURES = new ArrayList<>();
    private static final Map<String, Long> INPUTS = new LinkedHashMap<>();
    private static final Map<String, Object> METRICS = new LinkedHashMap<>();
    private static Map<String, Object> identity;
    private static Map<String, Long> measuredInputs;
    private static JsonElement settingsConfigBefore;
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

    NativeDedicatedDriver() {
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, NativeDedicatedDriver::mousePressed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, NativeDedicatedDriver::mouseReleased);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, NativeDedicatedDriver::mouseDragged);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, NativeDedicatedDriver::keyPressed);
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
        require(!(UI_REGRESSION && DISTRIBUTION), "Only one dedicated diagnostic case is allowed");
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
        step("connect-unchanged-native-dedicated-server", () ->
                ConnectScreen.startConnecting(MC.screen, MC, ServerAddress.parseString(ADDRESS),
                        new ServerData("Disposable native fixture", ADDRESS, ServerData.Type.OTHER), false, null),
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
        verify("synthetic-setup-visible", () -> {
            require(MC.player.getMainHandItem().isEmpty(), "Selected hand not empty");
            for (int i = 9; i <= 11; i++) require(MC.player.getInventory().getItem(i).is(Items.APPLE), "Missing gather stack");
            require(MC.player.getInventory().getItem(9).getCount() == 8
                    && MC.player.getInventory().getItem(10).getCount() == 5
                    && MC.player.getInventory().getItem(11).getCount() == 7
                    && MC.player.getInventory().getItem(12).getCount() == 9
                    && MC.player.getInventory().getItem(13).is(Items.STONE)
                    && MC.player.getInventory().getItem(13).getCount() == 2
                    && MC.player.getInventory().getItem(39).is(Items.IRON_HELMET)
                    && MC.player.getInventory().getItem(40).is(Items.SHIELD), "Synthetic fixture differs from retained case");
        });
        request(2, "before-open");
        verify("authoritative-inventory-before-native-entry", () -> {
            serverBefore = response("02-before-open");
            authoritativeBefore = inventoryFromServer(serverBefore);
            require(authoritativeBefore.equals(inventoryFromClient()), "Client disagrees with dedicated inventory before opening");
            require(serverBefore.get("ground_items_absent").getAsBoolean(), "Unexpected ground item before gesture");
            METRICS.put("authoritative_before_client_match", true);
        });
        if (UI_REGRESSION) settingsReturn();
        open("open-native-with-physical-F12");
        delay("show-real-native-crafting-grid", 40, () -> {
            pointControl("crafting_grid_button"); ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        });
        pointPlayer("empty-slot-clears-native-button-focus", 35);
        delay("physical-clear-native-focus", 18, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        pointPlayer("pick-up-two-setup-stone", 13);
        delay("physical-setup-stone-pickup", 35, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        verify("setup-cursor-two-stone", () -> require(container().getMenu().getCarried().is(Items.STONE)
                && container().getMenu().getCarried().getCount() == 2, "Physical stone pickup failed"));
        pointMenu("place-setup-stone-in-real-crafting-input", 1);
        delay("physical-native-crafting-input-placement", 45, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        verify("record-native-before", () -> {
            require(container().getMenu().getSlot(0).getClass().getName().equals("net.minecraft.world.inventory.ResultSlot")
                    && container().getMenu().getSlot(0).isActive()
                    && container().getMenu().getSlot(0).getItem().is(Items.STONE_BUTTON), "Real populated crafting output absent");
            require(container().getMenu().getSlot(1).getItem().is(Items.STONE)
                    && container().getMenu().getSlot(1).getItem().getCount() == 2
                    && container().getMenu().getCarried().isEmpty() && focused() == null, "Native crafting setup not settled");
            before = view();
            require(before.totals().equals(totals(authoritativeBefore.values().stream().toList())),
                    "Physical native setup lost or duplicated owned items");
            snapshot("native-before", before);
            capture("native-before", DISTRIBUTION
                    ? "Exact ui.1 native menu before right distribution; original eight-apple source and populated protected slots"
                    : "Real dedicated Accessories screen before physical gather; populated protected slots");
            measuredInputs = new LinkedHashMap<>(INPUTS);
        });
        if (DISTRIBUTION) distribute(); else gather();
        close("close-native-menu-return-owned-cursor");
        delay("authoritative-cursor-and-crafting-return", 50, () -> {});
        request(3, "after-close");
        verify("authoritative-closed-inventory-conservation", () -> {
            serverAfter = response("03-after-close");
            authoritativeAfter = inventoryFromServer(serverAfter);
            require(totals(authoritativeBefore.values().stream().toList()).equals(totals(authoritativeAfter.values().stream().toList())),
                    "Dedicated server full component totals changed");
            require(authoritativeAfter.equals(inventoryFromClient()), "Client differs from dedicated inventory after close");
            if (DISTRIBUTION) {
                for (int slot : List.of(14, 15, 16)) require(authoritativeAfter.containsKey(slot)
                        && authoritativeAfter.get(slot).getString("id").equals("minecraft:apple")
                        && authoritativeAfter.get(slot).getInt("count") == 1, "Closed distribution slot differs: " + slot);
                METRICS.put("destination_counts_after_close", List.of(1, 1, 1));
            }
            for (int slot : List.of(0, 2, 12, 39, 40))
                require(java.util.Objects.equals(authoritativeBefore.get(slot), authoritativeAfter.get(slot)),
                        "Dedicated protected inventory slot changed: " + slot);
            require(TagParser.parseTag(serverBefore.get("chest_snbt").getAsString()).equals(
                    TagParser.parseTag(serverAfter.get("chest_snbt").getAsString())), "Dedicated physical chest changed");
            require(TagParser.parseTag(serverBefore.get("cube_snbt").getAsString()).equals(
                    TagParser.parseTag(serverAfter.get("cube_snbt").getAsString())), "Dedicated native cube changed");
            require(serverAfter.get("ground_items_absent").getAsBoolean(), "Dedicated gesture dropped an owned item");
            require(MC.player.containerMenu == MC.player.inventoryMenu && MC.player.containerMenu.getCarried().isEmpty(),
                    "Closed real menu retained a cursor");
            METRICS.put("server_component_totals_equal", true);
            METRICS.put("server_protected_slots_unchanged", true);
            METRICS.put("physical_chest_and_cube_unchanged", true);
            METRICS.put("no_ground_item_created", true);
            METRICS.put("authoritative_after_client_match", true);
            METRICS.put("server_before_totals", printableTotals(totals(authoritativeBefore.values().stream().toList())));
            METRICS.put("server_after_totals", printableTotals(totals(authoritativeAfter.values().stream().toList())));
            METRICS.put("server_before_inventory", printableInventory(authoritativeBefore));
            METRICS.put("server_after_inventory", printableInventory(authoritativeAfter));
            if (UI_REGRESSION || DISTRIBUTION) {
                METRICS.put("server_item_count_before", authoritativeBefore.values().stream().mapToInt(t -> t.getInt("count")).sum());
                METRICS.put("server_item_count_after_close", authoritativeAfter.values().stream().mapToInt(t -> t.getInt("count")).sum());
                METRICS.put("server_component_identities", totals(authoritativeBefore.values().stream().toList()).size());
                capture("native-after-close", "ui.1 native menu closed normally; authoritative cursor/crafting return reconciled");
            }
        });
        open("reopen-native-for-full-server-resync");
        delay("native-resync-settle", 35, () -> {});
        request(4, "after-resync");
        verify("authoritative-native-resync", () -> {
            serverResync = response("04-after-resync");
            require(authoritativeAfter.equals(inventoryFromServer(serverResync))
                    && authoritativeAfter.equals(inventoryFromClient()), "Native resync changed or ghosted inventory");
            require(container().getMenu().getCarried().isEmpty(), "Cursor survived full native reopen");
            for (int i = 0; i <= 4; i++) require(container().getMenu().getSlot(i).getItem().isEmpty(),
                    "Crafting input/output remained after server return");
            require(serverResync.get("ground_items_absent").getAsBoolean(), "Item appeared after native resync");
            METRICS.put("full_native_reopen_matches_server", true);
            if (DISTRIBUTION) METRICS.put("destination_counts_after_reopen", List.of(1, 1, 1));
            METRICS.put("cursor_and_crafting_returned_once", true);
            if (UI_REGRESSION || DISTRIBUTION) {
                METRICS.put("server_item_count_after_reopen", inventoryFromServer(serverResync).values().stream().mapToInt(t -> t.getInt("count")).sum());
                METRICS.put("server_reopened_inventory", printableInventory(inventoryFromServer(serverResync)));
            }
            METRICS.put("server_implementation", "Separate unchanged NeoForge 21.1.249 with exact approved native packages");
            METRICS.put("server_inventory_flow_installed", false);
            METRICS.put("server_diagnostic_mod_installed", false);
            snapshot("native-after-resync", view());
            capture("native-after-resync", "Actual native menu reopened from dedicated server; cursor/crafting empty and owned inventory reconciled");
        });
        close("final-native-close");
        verify("final-physical-release-and-result", () -> {
            ParityX11.releaseAll();
            require(GLFW.glfwGetMouseButton(MC.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS,
                    "Physical mouse still held");
            if (DISTRIBUTION) require(GLFW.glfwGetMouseButton(MC.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_RIGHT) != GLFW.GLFW_PRESS,
                    "Physical right button still held");
            require(MC.getSingleplayerServer() == null && MC.screen == null, "Unexpected final connection/screen");
            if (UI_REGRESSION) {
                require(settingsConfigBefore.equals(settingsConfig()), "Native gesture changed restored Flow settings");
                METRICS.put("settings_still_restored_after_native_reopen", true);
            }
            METRICS.put("guard_observed", true);
            METRICS.put("function_observed", true);
            METRICS.put("physical_inputs_released", true);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", CASE); row.put("input_method", "physical_x11");
            row.put("screen_class", SCREEN); row.put("outcome", new LinkedHashMap<>(METRICS));
            row.put("conservation_passed", true); row.put("protected_unchanged", true);
            row.put("before", "candidate/snapshots/native-before.json");
            row.put("after", "candidate/snapshots/native-after.json");
            row.put("server_before", "server/responses/02-before-open.json");
            row.put("server_after", "server/responses/03-after-close.json");
            row.put("server_resync", "server/responses/04-after-resync.json");
            row.put("actual_run", run); row.put("commit", commit); row.put("captures", List.copyOf(CAPTURES));
            results.add(row);
        });
    }

    private static void gather() {
        pointPlayer("gather-source", 9);
        delay("hold-left-mouse", 18, () -> ParityX11.down(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        verify("physical-button-held", () -> {
            require(GLFW.glfwGetMouseButton(MC.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS,
                    "Physical left button is not held");
            METRICS.put("physical_button_held", true);
        });
        pointPlayer("gather-second", 10);
        pointMenu("cross-populated-output", 0);
        pointMenu("cross-populated-crafting-input", 1);
        delay("cross-native-equipped-helmet", 18, () -> {
            ItemStack helmet = MC.player.getInventory().getItem(39);
            List<Slot> matches = container().getMenu().slots.stream().filter(Slot::isActive)
                    .filter(s -> ItemStack.matches(s.getItem(), helmet)).toList();
            require(matches.size() == 1, "Native equipped-sentinel slot ambiguous");
            Slot slot = matches.getFirst();
            METRICS.put("native_equipment_slot_class", slot.getClass().getName());
            METRICS.put("native_equipment_container_class", slot.container.getClass().getName());
            require(slot.getClass().getName().equals("io.wispforest.accessories.menu.AccessoriesArmorSlot"),
                    "Unexpected equipped wrapper");
            point(slot);
        });
        verify("actual-equipped-hover", NativeDedicatedDriver::verifyHover);
        pointPlayer("cross-protected-hotbar", 0);
        pointPlayer("cross-different-components", 12);
        pointPlayer("gather-third", 11);
        delay("release-left-mouse", 20, () -> ParityX11.up(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        delay("native-server-ack-settle", 60, () -> {});
        verify("record-native-after", () -> {
            after = view();
            require(before.menuId() == after.menuId(), "Menu changed during gesture");
            require(after.cursor().is(Items.APPLE) && after.cursor().getCount() == 20
                    && after.inventory().get(9).isEmpty() && after.inventory().get(10).isEmpty()
                    && after.inventory().get(11).isEmpty(), "Native gather did not match retained cursor/source counts");
            require(before.totals().equals(after.totals()), "Native mirror component totals changed");
            for (int i = 0; i < before.inventory().size(); i++)
                if (i < 9 || i > 11) require(ItemStack.matches(before.inventory().get(i), after.inventory().get(i)),
                        "Untouched inventory changed: " + i);
            require(same(before.craft(), after.craft()) && ItemStack.matches(before.result(), after.result()),
                    "Protected crafting input/output changed");
            Map<String, Long> delta = inputDelta();
            require(delta.getOrDefault("mouse_pressed", 0L) == 1
                    && delta.getOrDefault("mouse_released", 0L) == 1
                    && delta.getOrDefault("mouse_dragged", 0L) >= 7, "Native physical drag events missing");
            METRICS.put("physical_event_counts", delta);
            METRICS.put("cursor_apples", 20); METRICS.put("source_counts", List.of(0, 0, 0));
            METRICS.put("native_protected_slots_unchanged", true);
            METRICS.put("native_mirror_component_totals_equal", true);
            snapshot("native-after", after);
            capture("native-after", "Real dedicated Accessories screen after physical protected-slot gather; cursor 20");
            writeResult(null);
        });
    }

    /** One supported right-drag case on the same unchanged dedicated fixture. */
    private static void distribute() {
        pointPlayer("distribution-pick-up-eight-apples", 9);
        delay("physical-distribution-source-pickup", 35, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        verify("distribution-held-before", () -> {
            NativeView held = view();
            require(held.cursor().is(Items.APPLE) && held.cursor().getCount() == 8
                    && held.inventory().get(9).isEmpty(), "Physical eight-apple pickup failed");
            for (int slot : List.of(14, 15, 16)) require(held.inventory().get(slot).isEmpty(), "Distribution destination not empty");
            require(before.totals().equals(held.totals()), "Pickup changed component totals");
            require(same(before.craft(), held.craft()) && ItemStack.matches(before.result(), held.result()),
                    "Pickup changed protected crafting slots");
            METRICS.put("cursor_before_distribution", 8);
            snapshot("distribution-held-before", held);
            capture("distribution-held-before", "Physical pickup holds eight original apples before right drag; no synthetic cursor");
            measuredInputs = new LinkedHashMap<>(INPUTS);
        });
        pointPlayer("distribution-first-empty-slot", 14);
        delay("hold-right-mouse", 18, () -> ParityX11.down(GLFW.GLFW_MOUSE_BUTTON_RIGHT));
        verify("physical-right-button-held", () -> {
            require(GLFW.glfwGetMouseButton(MC.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS,
                    "Physical right button is not held");
            METRICS.put("physical_button_held", true);
        });
        pointPlayer("distribution-second-empty-slot", 15);
        pointMenu("distribution-cross-populated-output", 0);
        pointMenu("distribution-cross-populated-crafting-input", 1);
        delay("distribution-cross-native-equipped-helmet", 18, () -> {
            ItemStack helmet = MC.player.getInventory().getItem(39);
            List<Slot> matches = container().getMenu().slots.stream().filter(Slot::isActive)
                    .filter(slot -> ItemStack.matches(slot.getItem(), helmet)).toList();
            require(matches.size() == 1, "Native equipped-sentinel slot ambiguous");
            Slot slot = matches.getFirst();
            METRICS.put("native_equipment_slot_class", slot.getClass().getName());
            METRICS.put("native_equipment_container_class", slot.container.getClass().getName());
            require(slot.getClass().getName().equals("io.wispforest.accessories.menu.AccessoriesArmorSlot"),
                    "Unexpected equipped wrapper");
            point(slot);
        });
        verify("distribution-actual-equipped-hover", NativeDedicatedDriver::verifyHover);
        pointPlayer("distribution-cross-protected-hotbar", 0);
        pointPlayer("distribution-cross-different-components", 12);
        pointPlayer("distribution-third-empty-slot", 16);
        delay("release-right-mouse", 20, () -> ParityX11.up(GLFW.GLFW_MOUSE_BUTTON_RIGHT));
        delay("distribution-server-ack-settle", 60, () -> {});
        verify("record-distribution-after", () -> {
            after = view();
            require(before.menuId() == after.menuId(), "Menu changed during right distribution");
            require(after.cursor().is(Items.APPLE) && after.cursor().getCount() == 5
                    && after.inventory().get(9).isEmpty(), "Distribution cursor or source differs");
            for (int slot : List.of(14, 15, 16)) require(after.inventory().get(slot).is(Items.APPLE)
                    && after.inventory().get(slot).getCount() == 1, "Distribution destination differs: " + slot);
            require(before.totals().equals(after.totals()), "Distribution changed exact component totals");
            for (int i = 0; i < before.inventory().size(); i++)
                if (i != 9 && i != 14 && i != 15 && i != 16)
                    require(ItemStack.matches(before.inventory().get(i), after.inventory().get(i)), "Untouched inventory changed: " + i);
            require(same(before.craft(), after.craft()) && ItemStack.matches(before.result(), after.result()),
                    "Protected crafting input/output changed during distribution");
            Map<String, Long> delta = inputDelta();
            require(delta.getOrDefault("mouse_pressed", 0L) == 1 && delta.getOrDefault("mouse_released", 0L) == 1
                    && delta.getOrDefault("mouse_dragged", 0L) >= 7, "Native physical right-drag chain missing");
            METRICS.put("physical_event_counts", delta);
            METRICS.put("destination_inventory_slots", List.of(14, 15, 16));
            METRICS.put("destination_counts", List.of(1, 1, 1));
            METRICS.put("cursor_count", 5); METRICS.put("source_count", 0);
            METRICS.put("native_protected_slots_unchanged", true);
            METRICS.put("native_mirror_component_totals_equal", true);
            snapshot("native-after", after);
            capture("native-after", "Right drag deposited one apple in each of three ordinary slots; cursor five; protected slots unchanged");
            writeResult(null);
        });
    }

    /** One integration boundary, not a repeat of the two-scale visual matrix. */
    private static void settingsReturn() {
        verify("ui1-record-settings-before-entry", () -> {
            require(MC.screen == null, "Settings regression must start in the connected world");
            settingsConfigBefore = settingsConfig();
            require(settingsConfigBefore.getAsJsonObject().get("dragEnabled").getAsBoolean(), "Unexpected safe Drag default");
            measuredInputs = new LinkedHashMap<>(INPUTS);
            Files.writeString(output.resolve("snapshots/settings-before.json"), JSON.toJson(settingsConfigBefore) + "\n");
        });
        delay("ui1-physical-settings-pause-entry", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify("ui1-actual-pause-menu", () -> require(MC.screen instanceof PauseScreen, "Actual pause menu missing"));
        settingsClick("ui1-settings-entry", "Inventory Flow");
        verify("ui1-real-owned-settings", () -> require(screenName().equals(SETTINGS), "Owned settings entry failed"));
        settingsClick("ui1-disable-drag-through-ui", "Drag: on");
        verify("ui1-drag-disabled", () -> require(!settingsConfig().getAsJsonObject().get("dragEnabled").getAsBoolean(),
                "Physical control did not disable Drag"));
        settingsClick("ui1-restore-drag-through-ui", "Drag: off");
        delay("ui1-settings-clear-hover", 12, () -> ParityX11.move(2, 2));
        verify("ui1-settings-original-entry-capture", () -> {
            require(settingsConfigBefore.equals(settingsConfig()), "Physical control did not restore the original settings");
            capture("ui1-settings-before-native", "Exact packaged ui.1 settings after native Drag off/on; next action closes settings and opens Accessories");
        });
        settingsClick("ui1-settings-done", "Done");
        verify("ui1-settings-done-parent", () -> require(MC.screen instanceof PauseScreen, "Done failed to return to the real parent"));
        delay("ui1-physical-return-to-world", 18, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify("ui1-settings-returned-before-native-gesture", () -> {
            require(MC.screen == null && MC.player.containerMenu == MC.player.inventoryMenu
                    && MC.player.containerMenu.getCarried().isEmpty(), "Settings left a menu or cursor behind");
            require(settingsConfigBefore.equals(settingsConfig()), "Settings round trip changed safe defaults");
            require(authoritativeBefore.equals(inventoryFromClient()), "Settings navigation changed inventory before the gesture");
            for (int button : new int[]{GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_MOUSE_BUTTON_RIGHT, GLFW.GLFW_MOUSE_BUTTON_MIDDLE})
                require(GLFW.glfwGetMouseButton(MC.getWindow().getWindow(), button) != GLFW.GLFW_PRESS,
                        "A physical mouse button remained held across settings close");
            Map<String, Long> uiInputs = inputDelta();
            require(uiInputs.getOrDefault("mouse_pressed", 0L) == 4 && uiInputs.getOrDefault("mouse_released", 0L) == 4,
                    "Four real settings button clicks not observed");
            METRICS.put("settings_physical_event_counts", uiInputs);
            METRICS.put("settings_entry_native_physical", true);
            METRICS.put("settings_roundtrip_restored_drag", true);
            METRICS.put("settings_exit_released_physical_mouse", true);
            METRICS.put("settings_exit_inventory_unchanged", true);
            METRICS.put("settings_entry_path", "Physical Escape > Inventory Flow > Drag off/on > Done > Escape > native F12");
            Files.writeString(output.resolve("snapshots/settings-after.json"), JSON.toJson(settingsConfig()) + "\n");
        });
    }
    private static JsonElement settingsConfig() throws Exception {
        // Read-only observation; never invoke a product UI action or setter.
        return JSON.toJsonTree(Class.forName("dev.anya.inventoryflow.config.FlowConfig").getMethod("get").invoke(null));
    }
    private static void settingsClick(String name, String label) {
        delay(name + "-physical-hover", 4, () -> {
            require(MC.screen != null, "Settings click has no screen");
            Button button = MC.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(b -> b.visible && b.active && b.getMessage().getString().equals(label)).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Actual settings button absent: " + label));
            ParityX11.move(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0);
        });
        delay(name + "-physical-click", 15, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
    }

    private static void open(String name) {
        delay(name + "-physical-F12", 45, () -> ParityX11.tap(GLFW.GLFW_KEY_F12));
        step(name + "-real-native-screen", () -> {}, () -> screenName().equals(SCREEN)
                && (Boolean) container().getMenu().getClass().getMethod("isValidMenu").invoke(container().getMenu()), 400);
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
        data.put("scope", "Client view of native dedicated-server updates; authoritative pre-open/closed inventory audits are separate");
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
        verify(name + "-actual-hover", NativeDedicatedDriver::verifyHover);
    }
    private static void pointMenu(String name, int menuSlot) {
        delay(name, 18, () -> point(container().getMenu().getSlot(menuSlot)));
        verify(name + "-actual-hover", NativeDedicatedDriver::verifyHover);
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
    private static Object root() throws Exception { return field(field(container(), "uiAdapter"), "rootComponent"); }
    private static Object focused() throws Exception {
        Object handler = Class.forName("io.wispforest.owo.ui.core.ParentComponent").getMethod("focusHandler").invoke(root());
        return handler == null ? null : Class.forName("io.wispforest.owo.ui.util.FocusHandler").getMethod("focused").invoke(handler);
    }
    private static void pointControl(String id) throws Exception {
        Class<?> component = Class.forName("io.wispforest.owo.ui.core.Component");
        Object control = Class.forName("io.wispforest.owo.ui.core.ParentComponent")
                .getMethod("childById", Class.class, String.class).invoke(root(), component, id);
        require(control != null, "Native control absent");
        int x = (Integer) component.getMethod("x").invoke(control), y = (Integer) component.getMethod("y").invoke(control);
        int width = (Integer) component.getMethod("width").invoke(control), height = (Integer) component.getMethod("height").invoke(control);
        require(width > 0 && height > 0, "Native control bounds absent");
        ParityX11.move(x + width / 2.0, y + height / 2.0);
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
        if (kind.equals("step-start")) System.out.println("FLOW_NATIVE_DEDICATED " + LINE.toJson(row));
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
        value.put("scope", DISTRIBUTION
                ? "One exact ui.1 physical right distribution on connected Accessories with protected-slot crossing and authoritative close/reopen conservation"
                : UI_REGRESSION
                ? "Exact ui.1 settings-return boundary followed by one Accessories protected-slot gather, authoritative close/reopen conservation"
                : "One native protected-slot gather, authoritative pre-open and post-close conservation, full native reopen/resync");
        value.put("ui_inventory_regression", UI_REGRESSION);
        value.put("native_distribution", DISTRIBUTION);
        value.put("limitations", List.of(
                "No complete Unyielding pack, legacy relaunch, new latency injection, or new headless checks",
                "Anya Storage is loaded with its exact approved bytes and its physical cube is unchanged; no Storage gesture is exercised here",
                "The current server cursor is not exposed by vanilla console commands; real native observations are reconciled with authoritative inventory after close and reopen",
                "Inventory setup uses ordinary operator commands before observation; actual crafting setup and measured gestures use physical native input",
                "Previously completed integrated/native, vanilla dedicated, legacy and headless evidence keeps its original run and scope"));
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
