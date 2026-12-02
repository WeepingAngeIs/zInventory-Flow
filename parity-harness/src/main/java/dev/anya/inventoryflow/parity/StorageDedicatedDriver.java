package dev.anya.inventoryflow.parity;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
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

/**
 * One external-JAR native gesture against an unmodified dedicated distribution.
 * No production imports/calls, inventory writes, synthetic screen dispatch, server
 * driver mod, or direct game packet construction. All inventory actions use XTEST.
 * Console writes are restricted to synthetic setup; later requests are read-only.
 */
final class StorageDedicatedDriver {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson LINE = new Gson();
    private static Minecraft MC;
    private static final String SCREEN = "dev.anya.storage.Client$Screen";
    private static final String CASE = "storage-native-one-item-withdrawal-close-reopen";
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
    private static int menuId, revision, receivingSlot = -1;
    private static CompoundTag targetIdentity;
    private static List<String> protectedControlIds;
    private static String requestName;
    private static List<Map<String, Object>> results = new ArrayList<>();

    @FunctionalInterface private interface Work { void run() throws Exception; }
    @FunctionalInterface private interface Ready { boolean get() throws Exception; }
    private record Step(String name, Work start, Ready ready, int timeout) {}
    private record Ledger(Map<Integer, CompoundTag> player, Map<Integer, CompoundTag> cube,
                          Map<Integer, CompoundTag> chest, CompoundTag cubeMetadata,
                          CompoundTag chestMetadata, Map<CompoundTag, Integer> totals) {}

    StorageDedicatedDriver() {
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, StorageDedicatedDriver::mousePressed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, StorageDedicatedDriver::mouseReleased);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, StorageDedicatedDriver::mouseDragged);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, StorageDedicatedDriver::keyPressed);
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
            require(Boolean.getBoolean("flowparity.storageDedicated"), "Storage case flag missing");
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
            targetIdentity = identity(before.cube().get(0));
            METRICS.put("authoritative_before_client_match", true);
        });
        open("open-storage-through-physical-block-use");
        request(4, "before-gesture");
        verify("record-real-storage-before", () -> {
            Ledger opened = ledger("04-before-gesture");
            require(before.player().equals(opened.player()) && before.cube().equals(opened.cube())
                    && before.chest().equals(opened.chest()), "Opening changed owned item state");
            require(opened.player().equals(inventoryFromClient()), "Opened player disagrees with server");
            before = opened;
            nativeScope();
            require(container().getMenu().getSlot(0).getItem().is(Items.DIAMOND)
                    && container().getMenu().getSlot(0).getItem().getCount() == 7,
                    "Rendered native source differs");
            menuId = container().getMenu().containerId;
            revision = nativeInt("revision");
            protectedControlIds = controlIdentities();
            snapshot("storage-before", before);
            capture("storage-before", "Real dedicated physical cube before native right-click withdrawal; source 7");
        });
        delay("hover-exact-native-storage-cell", 15, () -> {
            nativeScope();
            double[] at = boxCenter("chestCellBounds", 0);
            ParityX11.move(at[0], at[1]);
            event("physical-native-cell-target", Map.of("cell_ordinal", 0, "menu_slot", 0,
                    "screen_x", at[0], "screen_y", at[1], "native_bounds_api", "chestCellBounds"));
        });
        verify("begin-one-native-input", () -> {
            require(container().getMenu().containerId == menuId && nativeInt("firstSlot") == 0,
                    "Native menu/viewport changed before click");
            measuredInputs = new LinkedHashMap<>(INPUTS);
        });
        delay("physical-right-click-take-one", 65, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_RIGHT));
        request(5, "after-gesture");
        verify("authoritative-native-withdrawal", () -> {
            after = ledger("05-after-gesture");
            checkWithdrawal(after);
            nativeScope();
            require(container().getMenu().containerId == menuId && nativeInt("revision") > revision,
                    "Native server did not advance the same menu revision");
            require(container().getMenu().getSlot(0).getItem().getCount() == 6
                    && container().getMenu().getSlot(0).getItem().is(Items.DIAMOND),
                    "Native source view did not acknowledge exactly one withdrawal");
            require(after.player().equals(inventoryFromClient()), "Native client player differs from server");
            require(controlIdentities().equals(protectedControlIds), "Native control IDs changed");
            Map<String, Long> counts = inputDelta();
            require(counts.getOrDefault("mouse_pressed", 0L) == 1
                    && counts.getOrDefault("mouse_released", 0L) == 1
                    && counts.getOrDefault("mouse_dragged", 0L) == 0
                    && counts.getOrDefault("key_pressed", 0L) == 0
                    && counts.getOrDefault("right_pressed_uncanceled", 0L) == 1,
                    "Exactly one uncanceled native physical right-click was not observed");
            METRICS.put("physical_event_counts", counts);
            METRICS.put("native_display_slots_remain_locked", true);
            METRICS.put("native_controls_unchanged", true);
            METRICS.put("native_cursor_empty", true);
            METRICS.put("authoritative_after_client_match", true);
            METRICS.put("source_count_before", 7); METRICS.put("source_count_after", 6);
            METRICS.put("withdrawn_count", 1); METRICS.put("receiving_player_slot", receivingSlot);
            METRICS.put("native_menu_revision_before", revision);
            METRICS.put("native_menu_revision_after", nativeInt("revision"));
            METRICS.put("scope_intentionally_native", "Right-click takes one through Storage's own server-validated transfer; Flow never treats proxy cells as vanilla inventory slots");
            METRICS.put("native_destination_policy", "Storage selects an available ordinary player slot; its automatic-deposit protection is not a manual-withdrawal rule");
            snapshot("storage-after", after);
            capture("storage-after", "Actual native right-click acknowledged: cube source 6, player gained exactly 1 matching item");
            writeResult(null);
        });
        close("close-storage-with-physical-Escape");
        delay("closed-server-settle", 35, () -> {});
        request(6, "after-close");
        verify("authoritative-storage-close", () -> {
            Ledger closed = ledger("06-after-close");
            require(sameLedger(after, closed), "Normal close changed owned items or native metadata");
            require(closed.player().equals(inventoryFromClient()) && MC.player.containerMenu.getCarried().isEmpty(),
                    "Closed client/cursor differs from dedicated server");
            METRICS.put("close_matches_authoritative_after", true);
            snapshot("storage-after-close", closed);
            capture("storage-after-close", "Actual game after physical Storage close; authoritative ledger unchanged");
        });
        open("reopen-same-owned-physical-cube");
        request(7, "after-resync");
        verify("authoritative-storage-native-reopen", () -> {
            Ledger reopened = ledger("07-after-resync");
            require(sameLedger(after, reopened), "Native reopen duplicated, lost or altered items/metadata");
            require(reopened.player().equals(inventoryFromClient()), "Reopened player has a ghost discrepancy");
            nativeScope();
            require(container().getMenu().containerId != menuId, "Reopen did not create a new server menu");
            require(container().getMenu().getSlot(0).getItem().is(Items.DIAMOND)
                    && container().getMenu().getSlot(0).getItem().getCount() == 6,
                    "Reopened cube source differs from server");
            require(controlIdentities().equals(protectedControlIds), "Reopened native control IDs changed");
            METRICS.put("full_native_reopen_matches_server", true);
            METRICS.put("server_component_totals_equal", before.totals().equals(reopened.totals()));
            METRICS.put("server_protected_slots_unchanged", true);
            METRICS.put("server_cube_other_slots_unchanged", true);
            METRICS.put("server_cube_ownership_metadata_unchanged", true);
            METRICS.put("physical_chest_unchanged", true);
            METRICS.put("no_ground_item_created", true);
            METRICS.put("server_before_totals", printableTotals(before.totals()));
            METRICS.put("server_after_totals", printableTotals(reopened.totals()));
            METRICS.put("server_item_count_before", before.totals().values().stream().mapToInt(Integer::intValue).sum());
            METRICS.put("server_item_count_after", reopened.totals().values().stream().mapToInt(Integer::intValue).sum());
            METRICS.put("server_component_identities", reopened.totals().size());
            METRICS.put("server_player_count_before", count(before.player()));
            METRICS.put("server_player_count_after", count(reopened.player()));
            METRICS.put("server_cube_count_before", count(before.cube()));
            METRICS.put("server_cube_count_after", count(reopened.cube()));
            METRICS.put("server_inventory_flow_installed", false);
            METRICS.put("server_diagnostic_mod_installed", false);
            snapshot("storage-after-resync", reopened);
            capture("storage-after-resync", "Real Storage cube reopened: source 6, player +1, authoritative counts/components and protected stacks preserved");
        });
        close("final-storage-close");
        verify("final-release-and-result", () -> {
            ParityX11.releaseAll();
            require(GLFW.glfwGetMouseButton(MC.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_RIGHT) != GLFW.GLFW_PRESS
                    && GLFW.glfwGetMouseButton(MC.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS,
                    "Physical button still held");
            require(MC.getSingleplayerServer() == null && MC.screen == null, "Final menu/connection changed");
            METRICS.put("physical_inputs_released", true);
            METRICS.put("guard_observed", true); METRICS.put("function_observed", true);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", CASE); row.put("screen_class", SCREEN); row.put("input_method", "physical_x11");
            row.put("outcome", new LinkedHashMap<>(METRICS));
            row.put("conservation_passed", true); row.put("protected_unchanged", true);
            row.put("before", "candidate/snapshots/storage-before.json");
            row.put("after", "candidate/snapshots/storage-after.json");
            row.put("after_close", "candidate/snapshots/storage-after-close.json");
            row.put("after_resync", "candidate/snapshots/storage-after-resync.json");
            row.put("actual_run", run); row.put("commit", commit); row.put("captures", List.copyOf(CAPTURES));
            results.add(row);
        });
    }

    private static void open(String name) {
        step(name + "-actual-cube-ray", () -> {}, () -> MC.screen == null
                && MC.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(CUBE), 400);
        delay(name + "-physical-right-click", 50, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_RIGHT));
        step(name + "-real-native-menu", () -> {}, () -> screenName().equals(SCREEN)
                && nativeBool("chestView") && nativeBool("cubeView") && nativeInt("shownSlots") > 0, 500);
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
    private static void checkWithdrawal(Ledger observed) {
        Map<Integer, CompoundTag> expectedCube = new TreeMap<>(before.cube());
        CompoundTag source = before.cube().get(0).copy(); source.putInt("count", 6); expectedCube.put(0, source);
        require(expectedCube.equals(observed.cube()), "Cube changed beyond the one-item native source decrement");
        require(before.cubeMetadata().equals(observed.cubeMetadata()) && before.chestMetadata().equals(observed.chestMetadata())
                && before.chest().equals(observed.chest()), "Native metadata or unrelated chest changed");
        for (Map.Entry<Integer, CompoundTag> entry : before.player().entrySet())
            require(entry.getValue().equals(observed.player().get(entry.getKey())),
                    "Existing/protected player slot changed: " + entry.getKey());
        List<Integer> gained = observed.player().keySet().stream().filter(i -> !before.player().containsKey(i)).toList();
        require(gained.size() == 1 && gained.getFirst() >= 0 && gained.getFirst() < 36,
                "Native withdrawal must add one previously empty ordinary player slot");
        receivingSlot = gained.getFirst();
        require(observed.player().get(receivingSlot).equals(targetIdentity), "Received stack components/count differ from exact source");
        require(before.totals().equals(observed.totals()) && count(observed.player()) == 36 && count(observed.cube()) == 21,
                "Authoritative combined item/component conservation failed");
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
        value.put("scope", "One native Storage right-click withdrawal, authoritative player/cube conservation before/after close and native reopen");
        value.put("limitations", List.of(
                "No complete Unyielding pack, legacy relaunch, new latency injection, or new headless checks",
                "Storage owns this manual one-item withdrawal; no Flow drag, wheel transfer, sort, remote/tablet or permission-denial parity is claimed",
                "The current server cursor is not exposed by vanilla console commands; real native observations are reconciled with authoritative inventory after close and reopen",
                "A physical block placement establishes cube ownership; ordinary operator commands only seed synthetic items before observation; the measured native click uses X11 input",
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
