package dev.anya.inventoryflow.parity;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Diagnostic-only, separate source set. Every measured gesture enters through
 * physical XTEST. The driver never imports or invokes Inventory Flow internals.
 * Server writes are confined to synthetic fixture setup, outside observations.
 */
@Mod(value = "inventoryflowparity", dist = Dist.CLIENT)
public final class ParityDriver {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson LINE = new Gson();
    private static final String INVENTORY = "net.minecraft.client.gui.screens.inventory.InventoryScreen";
    private static final String CHEST = "net.minecraft.client.gui.screens.inventory.ContainerScreen";
    private static final String EXPERIMENTAL = "io.wispforest.accessories.client.gui.AccessoriesExperimentalScreen";
    private static final String ORIGINAL = "io.wispforest.accessories.client.gui.AccessoriesScreen";
    private static final String STORAGE = "dev.anya.storage.Client$Screen";
    private static final String SETTINGS = "dev.anya.inventoryflow.client.FlowSettingsScreen";
    private static final String WORLD = "inventoryflow-physical-parity-disposable";
    private static final long TITLE_WAIT_LIMIT_MS = 120_000;
    private static final long WORLD_WAIT_LIMIT_MS = 180_000;
    private static final long CLIENT_LIMIT_MS = 720_000;
    private static final long HEARTBEAT_INTERVAL_MS = 15_000;
    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<Map<String, Object>> RESULTS = new ArrayList<>();
    private static final List<Map<String, Object>> CLEANUP = new ArrayList<>();
    private static final List<Map<String, Object>> SUPPLEMENTAL = new ArrayList<>();
    private static final Map<String, Long> INPUTS = new LinkedHashMap<>();
    private static final Map<String, Object> IDENTITY = new LinkedHashMap<>();
    private static Path evidence, output;
    private static String variant, run, commit;
    private static UUID playerId;
    private static BlockPos anchor, chestPos, storagePos;
    private static CompletableFuture<?> serverWork;
    private static Snapshot before, after;
    private static Scene scene;
    private static Map<String, Object> metrics;
    private static Map<String, Long> inputBefore;
    private static EditBox search;
    private static Slot targetSlot;
    private static int ticks, enteredTick, index;
    private static long started, worldRequestedAt, lastHeartbeatAt;
    private static boolean initialized, creating, planned, entered, finished, inputReady;
    private static double movementX, movementZ, maxMovement;
    private static boolean physicalHeld, movementInputSeen;

    @FunctionalInterface private interface Work { void run() throws Exception; }
    @FunctionalInterface private interface Ready { boolean get() throws Exception; }
    private record Step(String name, Work start, Ready ready, int timeout) {}
    private record Scene(String id, String screen, String fixture, String action) {}
    private record Snapshot(List<ItemStack> inventory, List<ItemStack> chest, List<ItemStack> cube,
                            List<ItemStack> extra, ItemStack cursor, Map<String, Integer> totals,
                            Set<String> favorites, Map<String, Object> json) {}

    public ParityDriver() {
        if (Boolean.getBoolean("flowparity.settingsUi")) { new SettingsUiDriver(); return; }
        if (Boolean.getBoolean("flowparity.nativeDedicated")) {
            if (Boolean.getBoolean("flowparity.chestWheelScreenOff")) new ChestWheelScreenOffDriver();
            else if (Boolean.getBoolean("flowparity.chestWheelNamed")) new ChestWheelNamedDriver();
            else if (Boolean.getBoolean("flowparity.normalInventorySortRepeat")) new InventorySortRepeatDriver();
            else if (Boolean.getBoolean("flowparity.normalInventorySortOff")) new InventorySortOffDriver();
            else if (Boolean.getBoolean("flowparity.chestWheelFull")) new ChestWheelFullDriver();
            else if (Boolean.getBoolean("flowparity.chestWheelUp")) new ChestWheelUpDriver();
            else if (Boolean.getBoolean("flowparity.chestWheel")) new ChestWheelDriver();
            else if (Boolean.getBoolean("flowparity.storageMovement")) new StorageMovementDriver();
            else if (Boolean.getBoolean("flowparity.chestSort")) new ChestSortDriver();
            else if (Boolean.getBoolean("flowparity.normalInventorySort")) new InventorySortDriver();
            else if (Boolean.getBoolean("flowparity.storageDedicated")) new StorageDedicatedDriver();
            else new NativeDedicatedDriver();
            return;
        }
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(this::tick);
        bus.addListener(EventPriority.LOWEST, true, ParityDriver::mousePressed);
        bus.addListener(EventPriority.LOWEST, true, ParityDriver::mouseReleased);
        bus.addListener(EventPriority.LOWEST, true, ParityDriver::mouseDragged);
        bus.addListener(EventPriority.LOWEST, true, ParityDriver::mouseScrolled);
        bus.addListener(EventPriority.LOWEST, true, ParityDriver::keyPressed);
    }

    private void tick(ClientTickEvent.Post ignored) {
        if (finished) return;
        Minecraft mc = Minecraft.getInstance();
        try {
            if (!initialized) initialize(mc);
            ticks++;
            long now = System.currentTimeMillis();
            heartbeat(mc, false);
            if (now - started >= CLIENT_LIMIT_MS) throw new IllegalStateException("Responsive parity client exceeded its 720-second deadline");
            if (!creating) {
                if (now - started >= TITLE_WAIT_LIMIT_MS) throw new IllegalStateException(
                        "Title readiness exceeded 120 seconds; screen=" + screenName() + "; overlay=" + overlayName(mc));
                if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
                creating = true;
                worldRequestedAt = now;
                GameRules rules = new GameRules();
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                rules.getRule(GameRules.RULE_SPAWN_CHUNK_RADIUS).set(0, null);
                LevelSettings settings = new LevelSettings(WORLD, GameType.SURVIVAL, false,
                        Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
                event("world-create", Map.of("world", WORLD, "synthetic", true));
                heartbeat(mc, true);
                mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(1211249L, false, false),
                        WorldPresets::createNormalWorldDimensions, new TitleScreen());
                return;
            }
            if (!planned) {
                if (now - worldRequestedAt >= WORLD_WAIT_LIMIT_MS) throw new IllegalStateException(
                        "World readiness exceeded 180 seconds; screen=" + screenName() + "; overlay=" + overlayName(mc));
                if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.player.tickCount < 60 || mc.screen != null || mc.getOverlay() != null) return;
                require(mc.getUser().getName().equals("FlowParityCI"), "Unexpected fixture username");
                require(mc.gameMode != null && !mc.gameMode.hasInfiniteItems(), "Parity must run in survival");
                playerId = mc.player.getUUID();
                plan(); planned = true;
                heartbeat(mc, true);
            }
            if (index == STEPS.size()) { finish(null); return; }
            Step current = STEPS.get(index);
            if (!entered) {
                entered = true; enteredTick = ticks;
                event("step-start", Map.of("step", current.name()));
                current.start().run();
            }
            if (ticks - enteredTick > current.timeout()) throw new IllegalStateException("Timed out: " + current.name() + "; screen=" + screenName());
            if (current.ready().get()) {
                event("step-complete", Map.of("step", current.name(), "ticks", ticks - enteredTick));
                entered = false; index++;
            }
        } catch (Throwable failure) { finish(failure); }
    }

    private static void initialize(Minecraft mc) throws Exception {
        require("true".equals(System.getenv("GITHUB_ACTIONS")) && "github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT")),
                "Parity driver only runs on free GitHub-hosted fixtures");
        variant = System.getProperty("flowparity.variant", "invalid");
        require(Set.of("candidate", "legacy").contains(variant), "Unknown parity variant");
        Path workspace = Path.of(System.getenv("GITHUB_WORKSPACE")).toRealPath();
        Path runtime = mc.gameDirectory.toPath().toRealPath();
        require(runtime.equals(workspace.resolve("parity-harness/run-" + variant)), "Refusing a non-parity game directory");
        require(!Files.exists(runtime.resolve("saves/" + WORLD)), "Refusing to reuse a world");
        evidence = Path.of(System.getProperty("flowparity.evidence")).toAbsolutePath().normalize();
        require(evidence.equals(workspace.resolve("parity-evidence")), "Unexpected evidence directory");
        output = evidence.resolve(variant);
        Files.createDirectories(output.resolve("screenshots"));
        Files.createDirectories(output.resolve("snapshots"));
        run = System.getenv("GITHUB_RUN_ID"); commit = System.getenv("GITHUB_SHA");
        require(run != null && commit != null, "Hosted identity is absent");
        IDENTITY.putAll(ParityProvenance.capture(variant));
        ParityX11.focus(); inputReady = true;
        initialized = true; started = System.currentTimeMillis();
        event("fixture-start", Map.of("variant", variant, "run", run, "commit", commit,
                "input", "xdotool XTEST, no programmatic screen event dispatch", "full_pack_parity", false));
        heartbeat(mc, true);
        writeResult(null, false);
    }

    private static void plan() {
        serverStep("create-owned-platform-chest-cube", () -> {
            ServerPlayer p = player();
            int x = p.blockPosition().getX(), z = p.blockPosition().getZ(), y = Math.max(90, p.blockPosition().getY() + 2);
            anchor = new BlockPos(x, y, z); chestPos = anchor.offset(0, 0, 3); storagePos = anchor.offset(3, 0, 0);
            for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
                p.serverLevel().setBlockAndUpdate(anchor.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                for (int dy = 0; dy < 5; dy++) p.serverLevel().setBlockAndUpdate(anchor.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
            }
            p.serverLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
            Block cube = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("anyastorage", "uwu_cube"));
            require(cube != Blocks.AIR, "Native Storage cube is absent");
            p.serverLevel().setBlockAndUpdate(storagePos, cube.defaultBlockState());
            cube.setPlacedBy(p.serverLevel(), storagePos, cube.defaultBlockState(), p, new ItemStack(cube));
            require(cube(p).getContainerSize() == 216, "Unexpected Storage capacity");
            p.setGameMode(GameType.SURVIVAL);
            teleport(p, null);
        });
        if (Boolean.getBoolean("flowparity.remainingGuards")) {
            require(variant.equals("candidate"), "Remaining guards require the exact reused candidate");
            enableMovementForRemainingGuards();
            storageDrawerEscapeCleanup();
            closeScreen("final-close");
            delay("final-input-release", 12, ParityX11::releaseAll);
            verify("final-cleanup-state", () -> CLEANUP.add(Map.of("check", "after_final_close",
                    "physical_w_released", !physicalW(), "movement_keys_released", keysReleased(), "screen", screenName())));
            return;
        }
        movement("inventory-movement-default", INVENTORY, false);
        enableMovementThroughUi();
        movement("inventory-movement-enabled", INVENTORY, false);
        gather("inventory-left-drag-gather", INVENTORY);
        distribute("inventory-right-drag-distribute", INVENTORY);
        sort("inventory-middle-click-sort", INVENTORY);
        typing("inventory-search-typing", INVENTORY);
        wheel("chest-wheel-down", CHEST, -1);
        wheel("chest-wheel-up", CHEST, 1);
        shiftDrag();
        sort("chest-middle-click-sort", CHEST);
        movement("chest-movement-enabled", CHEST, false);
        gather("accessories-experimental-left-drag-gather", EXPERIMENTAL);
        distribute("accessories-experimental-right-drag-distribute", EXPERIMENTAL);
        wheel("accessories-experimental-wheel-down", EXPERIMENTAL, -1);
        sort("accessories-experimental-middle-click", EXPERIMENTAL);
        movement("accessories-experimental-movement-enabled", EXPERIMENTAL, false);
        if (variant.equals("candidate")) nativeTransitions("accessories-experimental");
        gather("accessories-original-left-drag-gather", ORIGINAL);
        wheel("accessories-original-wheel-down", ORIGINAL, -1);
        movement("accessories-original-movement-enabled", ORIGINAL, false);
        if (variant.equals("candidate")) nativeTransitions("accessories-original");
        storageFavorite();
        storageWheel();
        typing("storage-search-typing", STORAGE);
        movement("storage-movement-enabled", STORAGE, false);
        if (variant.equals("candidate")) {
            nativeTransitions("storage");
            nativeFocusGuard();
            nativeProtectedCrossing();
            storageDrawerGuard();
        }
        closeScreen("final-close");
        delay("final-input-release", 12, ParityX11::releaseAll);
        verify("final-cleanup-state", () -> CLEANUP.add(Map.of("check", "after_final_close",
                "physical_w_released", !physicalW(), "movement_keys_released", keysReleased(), "screen", screenName())));
    }

    private static void begin(Scene next) {
        closeScreen(next.id() + "-close-previous");
        verify(next.id() + "-select", () -> { scene = next; metrics = new LinkedHashMap<>(); search = null; before = null; after = null; });
        serverStep(next.id() + "-synthetic-fixture", () -> resetFixture(next.fixture(), next.screen()));
        delay(next.id() + "-server-sync", 20, () -> {});
        delay(next.id() + "-physical-empty-hand", 8, () -> ParityX11.tap(GLFW.GLFW_KEY_2));
        verify(next.id() + "-empty-hand-confirmed", () -> require(Minecraft.getInstance().player.getMainHandItem().isEmpty(),
                "Fixture block interaction requires the physically selected empty hotbar slot"));
        serverStep(next.id() + "-server-empty-hand-confirmed", () -> require(player().getMainHandItem().isEmpty(),
                "Authoritative held slot is not empty after physical hotbar selection"));
        open(next.screen(), next.id());
        serverStep(next.id() + "-before", () -> before = snapshot());
        verify(next.id() + "-measurement-start", () -> {
            require(screenName().equals(next.screen()), "Measured screen changed before input");
            inputBefore = new LinkedHashMap<>(INPUTS);
            metrics.put("screen_opening", next.screen().equals(ORIGINAL)
                    ? "Native Accessories server opening API; original variant selection only, not opening-key proof"
                    : next.screen().equals(EXPERIMENTAL) ? "Physical F12 using audited pack binding"
                    : next.screen().equals(INVENTORY) ? "Physical E using audited pack binding"
                    : "Physical world right click on owned fixture block");
            metrics.put("menu_class", container().getMenu().getClass().getName());
            metrics.put("native_scope", next.screen().equals(STORAGE) || next.screen().startsWith("io.wispforest.accessories."));
            writeSnapshot(next.id() + "-before", before);
        });
    }

    private static void end(Work evaluate) {
        String id = STEPS.get(STEPS.size() - 1).name();
        delay(id + "-settle", 60, () -> {});
        serverStep(id + "-after", () -> after = snapshot());
        delay(id + "-render-settle", 6, () -> {});
        verify(id + "-record", () -> {
            require(screenName().equals(scene.screen()), "Actual screen changed during measured action");
            require(before.json().get("menu_class").equals(after.json().get("menu_class"))
                            && before.json().get("container_id").equals(after.json().get("container_id")),
                    "Authoritative menu changed during measured action");
            evaluate.run();
            boolean conserved = before.totals().equals(after.totals());
            boolean protectedSlots = protectedSame(before, after);
            writeSnapshot(scene.id() + "-after", after);
            String capture = capture(scene.id());
            Map<String, Long> delta = new LinkedHashMap<>();
            INPUTS.forEach((key, count) -> delta.put(key, count - inputBefore.getOrDefault(key, 0L)));
            metrics.put("physical_event_counts", delta);
            metrics.put("server_menu_unchanged", before.json().get("menu_class").equals(after.json().get("menu_class")));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", scene.id()); row.put("screen_class", scene.screen()); row.put("action", scene.action());
            row.put("input_method", "physical_x11"); row.put("outcome", new LinkedHashMap<>(metrics));
            row.put("conservation_passed", conserved); row.put("protected_unchanged", protectedSlots);
            row.put("before", variant + "/snapshots/" + scene.id() + "-before.json");
            row.put("after", variant + "/snapshots/" + scene.id() + "-after.json");
            row.put("actual_run", run); row.put("commit", commit);
            row.put("captures", List.of(Map.of("file", capture, "scenario", scene.id(), "screen_class", screenName(),
                    "run", run, "commit", commit, "scope", "Actual rendered physical-input fixture; not full-pack parity")));
            RESULTS.add(row);
            event("scenario-observed", row);
            writeResult(null, false);
        });
    }

    private static void gather(String id, String screen) {
        begin(new Scene(id, screen, "gather", "Hold left mouse over source, drag across two matching stacks, release"));
        pointPlayer(id + "-source", 9);
        delay(id + "-left-down", 18, () -> ParityX11.down(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        verify(id + "-held-proof", () -> metrics.put("physical_button_held", physicalMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT)));
        pointPlayer(id + "-second", 10);
        pointPlayer(id + "-third", 11);
        delay(id + "-left-up", 18, () -> ParityX11.up(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        end(() -> {
            int cursor = after.cursor().is(Items.APPLE) ? after.cursor().getCount() : 0;
            metrics.put("cursor_apples", cursor);
            metrics.put("source_counts", List.of(after.inventory().get(9).getCount(), after.inventory().get(10).getCount(), after.inventory().get(11).getCount()));
            metrics.put("function_observed", cursor == 20 && after.inventory().get(9).isEmpty()
                    && after.inventory().get(10).isEmpty() && after.inventory().get(11).isEmpty());
        });
    }

    private static void distribute(String id, String screen) {
        begin(new Scene(id, screen, "distribute", "Pick up 12 apples; hold right mouse across three empty ordinary slots"));
        pointPlayer(id + "-source", 9);
        delay(id + "-pickup", 35, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        pointPlayer(id + "-first", 12);
        delay(id + "-right-down", 18, () -> ParityX11.down(GLFW.GLFW_MOUSE_BUTTON_RIGHT));
        verify(id + "-held-proof", () -> metrics.put("physical_button_held", physicalMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT)));
        pointPlayer(id + "-second", 13);
        pointPlayer(id + "-third", 14);
        delay(id + "-right-up", 20, () -> ParityX11.up(GLFW.GLFW_MOUSE_BUTTON_RIGHT));
        end(() -> {
            List<Integer> counts = List.of(after.inventory().get(12).getCount(), after.inventory().get(13).getCount(), after.inventory().get(14).getCount());
            metrics.put("destination_counts", counts); metrics.put("cursor_count", after.cursor().getCount());
            metrics.put("function_observed", counts.equals(List.of(1, 1, 1)) && after.cursor().is(Items.APPLE) && after.cursor().getCount() == 9);
        });
    }

    private static void wheel(String id, String screen, int direction) {
        begin(new Scene(id, screen, "wheel", direction < 0 ? "Wheel down over player stone stack" : "Wheel up over player stone stack"));
        pointPlayer(id + "-hover", 9);
        delay(id + "-wheel", 45, () -> ParityX11.wheel(direction));
        end(() -> {
            int start = before.inventory().get(9).getCount(), finish = after.inventory().get(9).getCount();
            metrics.put("hovered_before", start); metrics.put("hovered_after", finish); metrics.put("wheel_direction", direction);
            metrics.put("cursor_empty", after.cursor().isEmpty());
            int oppositeBefore = screen.equals(CHEST) ? count(before.chest(), Items.STONE) : count(before.inventory().subList(0, 9), Items.STONE);
            int oppositeAfter = screen.equals(CHEST) ? count(after.chest(), Items.STONE) : count(after.inventory().subList(0, 9), Items.STONE);
            metrics.put("opposite_stone_before", oppositeBefore); metrics.put("opposite_stone_after", oppositeAfter);
            boolean delta = direction < 0 ? finish < start && oppositeAfter > oppositeBefore : finish > start && oppositeAfter < oppositeBefore;
            metrics.put("function_observed", start == 8 && delta && start - finish == oppositeAfter - oppositeBefore && after.cursor().isEmpty());
            if (screen.startsWith("io.wispforest.accessories.")) metrics.put("scope_note", "Legacy Accessories fix 1.4 disables Mouse Tweaks wheel; native slot scrolling remains separate");
        });
    }

    private static void sort(String id, String screen) {
        begin(new Scene(id, screen, screen.equals(CHEST) ? "chest-sort" : "sort", "Physical middle click over bounded ordinary region with empty cursor"));
        if (screen.equals(CHEST)) pointChest(id + "-hover", 0); else pointPlayer(id + "-hover", 9);
        delay(id + "-middle", 150, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_MIDDLE));
        end(() -> {
            List<ItemStack> oldRegion = screen.equals(CHEST) ? before.chest() : before.inventory().subList(9, 36);
            List<ItemStack> newRegion = screen.equals(CHEST) ? after.chest() : after.inventory().subList(9, 36);
            boolean changed = !same(oldRegion, newRegion), ordered = orderedAndMerged(newRegion);
            metrics.put("region_changed", changed); metrics.put("ascending_registry_ids_and_merged", ordered);
            metrics.put("cursor_empty", after.cursor().isEmpty());
            metrics.put("function_observed", changed && ordered && after.cursor().isEmpty());
            metrics.put("legacy_scope_note", "The four legacy input mods do not supply generic middle-click sort; SophisticatedCore pack sorting is outside this focused fixture");
        });
    }

    private static void shiftDrag() {
        String id = "chest-shift-left-drag";
        begin(new Scene(id, CHEST, "shift", "Hold audited left Shift plus left mouse, drag across two player stacks"));
        pointPlayer(id + "-source", 9);
        delay(id + "-shift", 6, () -> ParityX11.press(GLFW.GLFW_KEY_LEFT_SHIFT));
        delay(id + "-left-down", 20, () -> ParityX11.down(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        pointPlayer(id + "-second", 10);
        delay(id + "-left-up", 20, () -> ParityX11.up(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        delay(id + "-shift-up", 8, () -> ParityX11.release(GLFW.GLFW_KEY_LEFT_SHIFT));
        end(() -> {
            int apples = count(after.chest(), Items.APPLE), stone = count(after.chest(), Items.STONE);
            metrics.put("container_apples", apples); metrics.put("container_stone", stone);
            metrics.put("function_observed", apples == 8 && stone == 5 && after.inventory().get(9).isEmpty() && after.inventory().get(10).isEmpty());
        });
    }

    private static void movement(String id, String screen, boolean text) {
        begin(new Scene(id, screen, screen.equals(STORAGE) ? "storage" : "movement", "Hold physical W with the actual inventory open, then release"));
        if (screen.equals(STORAGE)) delay(id + "-unfocus-search", 8, () -> {
            ParityX11.move(container().width / 2.0, 20); ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        });
        movementHold(id, false);
        end(() -> {
            double serverDistance = serverDistance();
            metrics.put("server_horizontal_distance", serverDistance);
            metrics.put("function_observed", movementInputSeen && maxMovement > 0.15 && serverDistance > 0.15);
            metrics.put("default_configuration", id.endsWith("-default"));
            if (!screen.equals(INVENTORY) && !screen.equals(CHEST)) metrics.put("scope_note", "Compare optional movement in the exact audited native screen/view; unsupported views remain native");
        });
        if (id.equals("inventory-movement-enabled")) focusAndCloseChecks();
    }

    private static void focusAndCloseChecks() {
        delay("cleanup-focus-hold-W", 6, () -> ParityX11.press(GLFW.GLFW_KEY_W));
        verify("cleanup-focus-held-proof", () -> require(physicalW(), "Focus-loss precondition did not hold physical W"));
        delay("cleanup-physical-focus-loss", 10, ParityX11::focusRoot);
        verify("cleanup-focus-observed", () -> {
            Map<String, Object> check = new LinkedHashMap<>();
            check.put("check", "physical_focus_loss_while_W_held");
            check.put("window_focus_lost", !Minecraft.getInstance().isWindowActive());
            check.put("movement_keys_released", keysReleased());
            check.put("physical_glfw_key_cleared", !physicalW());
            check.put("guard_observed", !Minecraft.getInstance().isWindowActive() && keysReleased());
            CLEANUP.add(check);
            SUPPLEMENTAL.add(Map.of("file", capture("inventory-focus-loss"), "scenario", "inventory-focus-loss",
                    "screen_class", screenName(), "actual_run", run, "commit", commit,
                    "scope", "Actual X11 focus-loss frame; key-state assertions are in input_cleanup"));
        });
        delay("cleanup-release-outside-focus", 3, () -> ParityX11.release(GLFW.GLFW_KEY_W));
        delay("cleanup-refocus-game", 8, ParityX11::focus);
        verify("cleanup-focus-restored", () -> require(Minecraft.getInstance().isWindowActive(), "Hosted window did not regain focus"));
        // The following closure is itself the measured transition. All regular
        // scenario setup closes screens only after releasing physical keys.
        delay("cleanup-close-hold-W", 6, () -> ParityX11.press(GLFW.GLFW_KEY_W));
        verify("cleanup-close-held-proof", () -> require(physicalW(), "Close precondition did not hold physical W"));
        delay("cleanup-close-physical-Escape", 2, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify("cleanup-close-observed", () -> {
            boolean closed = Minecraft.getInstance().screen == null;
            CLEANUP.add(Map.of("check", "physical_inventory_close_while_W_held", "screen_closed", closed,
                    "movement_keys_released", keysReleased(), "guard_observed", closed && keysReleased()));
            SUPPLEMENTAL.add(Map.of("file", capture("inventory-held-close"), "scenario", "inventory-held-close",
                    "screen_class", screenName(), "actual_run", run, "commit", commit,
                    "scope", "Actual held-key screen-close frame; transition assertions are in input_cleanup"));
        });
        delay("cleanup-close-release-W", 10, () -> ParityX11.release(GLFW.GLFW_KEY_W));
    }

    private static void movementHold(String id, boolean typing) {
        step(id + "-hold-W", () -> {
            Minecraft mc = Minecraft.getInstance();
            require(mc.isWindowActive(), "Physical movement probe lost window focus");
            movementX = mc.player.getX(); movementZ = mc.player.getZ(); maxMovement = 0;
            physicalHeld = false; movementInputSeen = false;
            ParityX11.press(GLFW.GLFW_KEY_W);
        }, () -> {
            Minecraft mc = Minecraft.getInstance();
            physicalHeld |= physicalW();
            movementInputSeen |= mc.player.input.up || mc.player.input.forwardImpulse != 0;
            maxMovement = Math.max(maxMovement, Math.hypot(mc.player.getX() - movementX, mc.player.getZ() - movementZ));
            if (!elapsed(14)) return false;
            ParityX11.release(GLFW.GLFW_KEY_W);
            metrics.put("physical_w_observed", physicalHeld); metrics.put("movement_input_observed", movementInputSeen);
            metrics.put("max_horizontal_distance", maxMovement);
            require(physicalHeld, "XTEST W did not reach GLFW");
            return true;
        });
        delay(id + "-release-W", 10, () -> {});
        verify(id + "-release-proof", () -> {
            metrics.put("physical_w_released", !physicalW());
            metrics.put("movement_keys_released", keysReleased());
            if (typing) {
                String value = search == null ? "" : search.getValue();
                metrics.put("typed_text", value); metrics.put("text_focused", search != null && search.isFocused());
                metrics.put("guard_observed", value.toLowerCase(Locale.ROOT).contains("w") && maxMovement < 0.08
                        && !movementInputSeen && !physicalW() && keysReleased());
            }
        });
    }

    private static void typing(String id, String screen) {
        begin(new Scene(id, screen, screen.equals(STORAGE) ? "storage" : "movement", "Physically focus native search and type W while movement is globally enabled"));
        if (screen.equals(STORAGE)) {
            delay(id + "-search-click", 12, () -> {
                double[] point = boxCenter(container(), "chestSearchBounds");
                ParityX11.move(point[0], point[1]); ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            });
            verify(id + "-search-widget", () -> search = container().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                    .findFirst().orElseThrow(() -> new IllegalStateException("Native Storage search widget absent")));
        } else {
            delay(id + "-recipe-toggle", 15, () -> {
                AbstractWidget button = Minecraft.getInstance().screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                        .filter(widget -> widget.getClass().getSimpleName().equals("ImageButton")).findFirst()
                        .orElseThrow(() -> new IllegalStateException("Vanilla recipe-book button absent"));
                ParityX11.move(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0);
                ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            });
            delay(id + "-recipe-search-click", 12, () -> {
                Object book = container().getClass().getMethod("getRecipeBookComponent").invoke(container());
                search = (EditBox) field(book, "searchBox");
                require(search != null && search.visible, "Vanilla recipe search is unavailable");
                ParityX11.move(search.getX() + Math.min(20, search.getWidth() / 2), search.getY() + search.getHeight() / 2.0);
                ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            });
        }
        verify(id + "-focused", () -> require(search != null && search.isFocused(), "Physical click did not focus the actual search"));
        movementHold(id, true);
        end(() -> {
            double serverDistance = serverDistance();
            metrics.put("server_horizontal_distance", serverDistance);
            metrics.put("guard_observed", Boolean.TRUE.equals(metrics.get("guard_observed")) && serverDistance < 0.08);
            metrics.put("scope_note", "Actual focused native search receives W; gameplay axes, predicted position and authoritative server position are observed");
        });
    }

    private static void storageFavorite() {
        String id = "storage-middle-click-favorite";
        begin(new Scene(id, STORAGE, "storage", "Physical middle click on the first native Storage proxy cell"));
        delay(id + "-hover", 8, () -> { double[] at = boxCenter(container(), "chestCellBounds", 0); ParityX11.move(at[0], at[1]); });
        verify(id + "-actual-native-item", () -> {
            ItemStack displayed = container().getMenu().getSlot(0).getItem();
            require(!displayed.isEmpty(), "Native favorite target is empty");
            metrics.put("target_item_id", BuiltInRegistries.ITEM.getKey(displayed.getItem()).toString());
        });
        delay(id + "-middle", 30, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_MIDDLE));
        end(() -> {
            metrics.put("favorites_before", before.favorites()); metrics.put("favorites_after", after.favorites());
            String item = (String) metrics.get("target_item_id");
            metrics.put("function_observed", !before.favorites().contains(item) && after.favorites().contains(item));
            metrics.put("scope_note", "Native favorite toggle; not sorting, not Inventory Flow transfers");
        });
    }

    private static void storageWheel() {
        String id = "storage-wheel-navigation";
        begin(new Scene(id, STORAGE, "storage", "Physical wheel down over the real Storage grid"));
        delay(id + "-hover", 8, () -> {
            metrics.put("first_slot_before", storageFirstSlot());
            double[] at = boxCenter(container(), "chestCellBounds", 0); ParityX11.move(at[0], at[1]);
        });
        delay(id + "-wheel", 30, () -> ParityX11.wheel(-1));
        end(() -> {
            int now = storageFirstSlot(); metrics.put("first_slot_after", now);
            metrics.put("function_observed", now > ((Number) metrics.get("first_slot_before")).intValue());
            metrics.put("scope_note", "Native grid navigation; wheel is not an item-transfer binding on this screen");
        });
    }

    private static void enableMovementThroughUi() {
        if (!variant.equals("candidate")) return;
        closeScreen("settings-close-inventory");
        delay("settings-physical-escape", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        clickButton("settings-entry", "Inventory Flow");
        step("settings-visible", () -> {}, () -> screenName().equals(SETTINGS) && elapsed(10));
        clickButton("settings-movement-opt-in", "Movement: off");
        verify("settings-opt-in-observed", () -> require(findButton("Movement: on") != null, "Actual settings page did not enable movement"));
        delay("settings-render", 6, () -> {});
        verify("settings-original-capture", () -> SUPPLEMENTAL.add(Map.of("file", capture("settings-movement-opt-in"),
                "scenario", "settings-movement-opt-in", "screen_class", screenName(), "run", run, "actual_run", run, "commit", commit,
                "scope", "Actual physical settings opt-in setup; not a paired function observation")));
        clickButton("settings-screens-native-entry", "Screens");
        verify("settings-screens-native-capture", () -> {
            checkSettingsBounds();
            supplemental("settings-screens-native", "Actual settings page reached by physical clicks; exact native scopes and global opt-in");
        });
        delay("settings-native-compact-resize", 20, () -> {
            Minecraft mc = Minecraft.getInstance();
            GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 640, 480);
            mc.resizeDisplay();
        });
        clickButton("settings-native-compact-next-one", "Next");
        clickButton("settings-native-compact-next-two", "Next");
        verify("settings-native-compact-capture", () -> {
            require(Minecraft.getInstance().screen.width == 320 && Minecraft.getInstance().screen.height == 240,
                    "Compact settings fixture did not reach 320x240 GUI");
            checkSettingsBounds();
            require(Minecraft.getInstance().screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .anyMatch(b -> !b.active && b.getMessage().getString().equals("Native")), "Storage item controls were not visibly ceded to native");
            supplemental("settings-screens-native-compact", "Actual 320x240 settings page; physical Next buttons, driver window resize; no gameplay claim");
        });
        delay("settings-native-restore-size", 20, () -> {
            Minecraft mc = Minecraft.getInstance();
            GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1280, 720);
            mc.resizeDisplay();
        });
        clickButton("settings-done", "Done");
        delay("settings-close-pause", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify("settings-returned-game", () -> require(Minecraft.getInstance().screen == null, "Settings did not return to gameplay"));
    }

    private static void clickButton(String id, String label) {
        delay(id + "-hover", 4, () -> {
            Button button = findButton(label);
            require(button != null, "Actual UI button unavailable: " + label + "; screen=" + screenName());
            ParityX11.move(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0);
        });
        delay(id + "-click", 15, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
    }

    private static void checkSettingsBounds() {
        Screen screen = Minecraft.getInstance().screen;
        List<AbstractWidget> widgets = screen.children().stream().filter(AbstractWidget.class::isInstance)
                .map(AbstractWidget.class::cast).filter(w -> w.visible).toList();
        for (int i = 0; i < widgets.size(); i++) {
            AbstractWidget a = widgets.get(i);
            require(a.getX() >= 0 && a.getY() >= 0 && a.getX() + a.getWidth() <= screen.width && a.getY() + a.getHeight() <= screen.height,
                    "Settings control outside window: " + a.getMessage().getString());
            for (int j = i + 1; j < widgets.size(); j++) {
                AbstractWidget b = widgets.get(j);
                require(!(a.getX() < b.getX() + b.getWidth() && a.getX() + a.getWidth() > b.getX()
                        && a.getY() < b.getY() + b.getHeight() && a.getY() + a.getHeight() > b.getY()),
                        "Overlapping settings controls");
            }
        }
    }

    private static void supplemental(String id, String scope) throws Exception {
        SUPPLEMENTAL.add(Map.of("file", capture(id), "scenario", id, "screen_class", screenName(),
                "actual_run", run, "commit", commit, "scope", scope));
    }

    /** New candidate checks; paired scenario actions and measurements above stay unchanged. */
    private static void nativeTransitions(String prefix) {
        delay(prefix + "-transition-hold-W", 6, () -> ParityX11.press(GLFW.GLFW_KEY_W));
        verify(prefix + "-transition-moving", () -> require(physicalW() && Minecraft.getInstance().player.input.up,
                "Native transition guard requires actual movement before focus loss"));
        delay(prefix + "-transition-focus-loss", 10, ParityX11::focusRoot);
        verify(prefix + "-transition-focus-guard", () -> {
            boolean guarded = !Minecraft.getInstance().isWindowActive() && keysReleased();
            CLEANUP.add(Map.of("check", prefix + "_physical_focus_loss_while_W_held", "guard_observed", guarded,
                    "movement_keys_released", keysReleased()));
            supplemental(prefix + "-focus-loss", "Actual native screen with physical X11 focus loss; held-key release assertions in input_cleanup");
            require(guarded, "Native focus loss left movement held");
        });
        delay(prefix + "-transition-release-outside", 3, () -> ParityX11.release(GLFW.GLFW_KEY_W));
        delay(prefix + "-transition-refocus", 8, ParityX11::focus);
        delay(prefix + "-transition-close-hold-W", 6, () -> ParityX11.press(GLFW.GLFW_KEY_W));
        verify(prefix + "-transition-close-precondition", () -> require(physicalW() && Minecraft.getInstance().player.input.up,
                "Native close guard requires actual held movement"));
        delay(prefix + "-transition-Escape", 2, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify(prefix + "-transition-close-guard", () -> {
            boolean guarded = Minecraft.getInstance().screen == null && keysReleased();
            CLEANUP.add(Map.of("check", prefix + "_physical_close_while_W_held", "guard_observed", guarded,
                    "movement_keys_released", keysReleased()));
            supplemental(prefix + "-held-close", "Actual native screen closed with physical W held; transition assertions in input_cleanup");
            require(guarded, "Native screen close left movement held");
        });
        delay(prefix + "-transition-release-W", 8, () -> ParityX11.release(GLFW.GLFW_KEY_W));
    }

    private static void restartMeasurement(String id) {
        serverStep(id + "-setup-complete-before", () -> before = snapshot());
        verify(id + "-setup-complete-record", () -> {
            writeSnapshot(scene.id() + "-before", before);
            inputBefore = new LinkedHashMap<>(INPUTS);
        });
    }

    private static Object owoRoot() throws Exception {
        return field(field(container(), "uiAdapter"), "rootComponent");
    }

    private static Object owoFocused() throws Exception {
        Object handler = Class.forName("io.wispforest.owo.ui.core.ParentComponent").getMethod("focusHandler").invoke(owoRoot());
        return handler == null ? null : Class.forName("io.wispforest.owo.ui.util.FocusHandler").getMethod("focused").invoke(handler);
    }

    private static void pointOwoControl(String id) throws Exception {
        Class<?> type = Class.forName("io.wispforest.owo.ui.core.Component");
        Object control = Class.forName("io.wispforest.owo.ui.core.ParentComponent")
                .getMethod("childById", Class.class, String.class).invoke(owoRoot(), type, id);
        require(control != null, "Actual native control unavailable: " + id);
        int x = (Integer) type.getMethod("x").invoke(control), y = (Integer) type.getMethod("y").invoke(control);
        int width = (Integer) type.getMethod("width").invoke(control), height = (Integer) type.getMethod("height").invoke(control);
        require(width > 0 && height > 0, "Native control has no rendered bounds");
        ParityX11.move(x + width / 2.0, y + height / 2.0);
    }

    private static void nativeFocusGuard() {
        String id = "accessories-experimental-focused-control";
        begin(new Scene(id, EXPERIMENTAL, "movement", "Physical Tab focuses an actual native owo control, then W must not move the player"));
        delay(id + "-Tab", 10, () -> ParityX11.tap(GLFW.GLFW_KEY_TAB));
        verify(id + "-native-focus", () -> {
            Object focused = owoFocused();
            require(focused != null, "Physical Tab did not focus a native control");
            metrics.put("focused_native_component", focused.getClass().getName());
            metrics.put("scope_note", "Actual native focused widget; this is not a text-entry field or a synthetic textbox");
        });
        movementHold(id, false);
        end(() -> {
            double distance = serverDistance();
            metrics.put("server_horizontal_distance", distance);
            metrics.put("guard_observed", owoFocused() != null && !movementInputSeen && maxMovement < 0.08
                    && distance < 0.08 && keysReleased());
        });
    }

    private static void nativeProtectedCrossing() {
        String id = "accessories-experimental-protected-slot-crossing";
        begin(new Scene(id, EXPERIMENTAL, "gather", "Hold gather across ordinary stacks, crafting output/input, equipment, hotbar and a different-component stack"));
        delay(id + "-show-native-crafting", 40, () -> {
            pointOwoControl("crafting_grid_button"); ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        });
        pointPlayer(id + "-unfocus-native-button", 35);
        delay(id + "-clear-native-focus", 18, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        serverStep(id + "-seed-protected-crafting", () -> {
            ServerPlayer p = player();
            require(p.containerMenu.getSlot(0).getClass().getName().equals("net.minecraft.world.inventory.ResultSlot"),
                    "Unexpected native crafting output class");
            require(p.containerMenu.getSlot(1).container.getClass().getName().equals("net.minecraft.world.inventory.TransientCraftingContainer"),
                    "Unexpected native crafting input container");
            p.containerMenu.getSlot(1).set(new ItemStack(Items.STONE, 2));
            p.getInventory().setItem(12, named(Items.APPLE, 9, "Different components must not gather"));
            p.containerMenu.broadcastChanges();
        });
        delay(id + "-setup-sync", 25, () -> {});
        verify(id + "-native-crafting-visible", () -> {
            require(container().getMenu().getSlot(0).isActive() && !container().getMenu().getSlot(0).getItem().isEmpty(),
                    "Actual populated crafting output was not visible");
            require(owoFocused() == null && container().getMenu().getCarried().isEmpty(), "Native setup did not release focus/cursor");
        });
        restartMeasurement(id);
        pointPlayer(id + "-source", 9);
        delay(id + "-left-down", 18, () -> ParityX11.down(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        pointPlayer(id + "-second", 10);
        for (int menuIndex : new int[]{0, 1}) {
            delay(id + "-cross-native-slot-" + menuIndex, 18, () -> point(container().getMenu().getSlot(menuIndex)));
            verify(id + "-native-hover-" + menuIndex, ParityDriver::verifyHover);
        }
        delay(id + "-cross-equipped-helmet", 18, () -> {
            ItemStack equipped = Minecraft.getInstance().player.getInventory().getItem(39);
            require(equipped.is(Items.IRON_HELMET), "Equipped fixture sentinel is absent");
            List<Slot> matches = container().getMenu().slots.stream().filter(Slot::isActive)
                    .filter(slot -> ItemStack.matches(slot.getItem(), equipped)).toList();
            require(matches.size() == 1, "Visible native equipped-sentinel slot is ambiguous or absent");
            Slot slot = matches.getFirst();
            metrics.put("native_equipment_slot_class", slot.getClass().getName());
            metrics.put("native_equipment_container_class", slot.container.getClass().getName());
            point(slot);
        });
        verify(id + "-native-equipment-hover", ParityDriver::verifyHover);
        pointPlayer(id + "-cross-hotbar", 0);
        pointPlayer(id + "-different-components", 12);
        pointPlayer(id + "-third", 11);
        delay(id + "-left-up", 20, () -> ParityX11.up(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        end(() -> {
            metrics.put("cursor_apples", after.cursor().getCount());
            metrics.put("guard_observed", after.cursor().is(Items.APPLE) && after.cursor().getCount() == 20
                    && ItemStack.matches(before.inventory().get(12), after.inventory().get(12))
                    && protectedSame(before, after));
            metrics.put("scope_note", "Physical crossing of visible populated crafting output/input, helmet and hotbar; custom component identity preserved");
        });
    }

    private static void storageDrawerGuard() {
        String id = "storage-settings-drawer-movement-guard";
        begin(new Scene(id, STORAGE, "storage", "Open the actual native settings drawer while W is held; movement must stop within the same screen/menu"));
        delay(id + "-hold-before-drawer", 6, () -> ParityX11.press(GLFW.GLFW_KEY_W));
        verify(id + "-movement-precondition", () -> require(physicalW() && Minecraft.getInstance().player.input.up,
                "Storage drawer guard requires active physical movement"));
        delay(id + "-actual-drawer-click", 10, () -> {
            double[] at = boxCenter(container(), "chestDrawerBounds");
            ParityX11.move(at[0], at[1]); ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        });
        verify(id + "-drawer-stopped-held-key", () -> {
            require((Boolean) container().getClass().getMethod("chestDrawerOpen").invoke(container()), "Native drawer did not open");
            require(physicalW() && keysReleased(), "Drawer did not stop the still-held movement key");
            metrics.put("same_menu_drawer_transition_stopped_held_W", true);
        });
        delay(id + "-release-before-measurement", 10, () -> ParityX11.release(GLFW.GLFW_KEY_W));
        restartMeasurement(id);
        movementHold(id, false);
        end(() -> {
            double distance = serverDistance();
            metrics.put("server_horizontal_distance", distance);
            metrics.put("guard_observed", !movementInputSeen && maxMovement < 0.08 && distance < 0.08 && keysReleased());
        });
    }

    private static void enableMovementForRemainingGuards() {
        // Fresh-fixture opt-in only. Completed layout/remapping and gameplay
        // scenarios are retained from the original run, not repeated here.
        delay("remaining-settings-escape", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        clickButton("remaining-settings-entry", "Inventory Flow");
        step("remaining-settings-visible", () -> {}, () -> screenName().equals(SETTINGS) && elapsed(10));
        clickButton("remaining-settings-movement-opt-in", "Movement: off");
        verify("remaining-settings-opt-in-observed", () -> require(findButton("Movement: on") != null,
                "Fresh guard fixture did not opt in through the actual UI"));
        clickButton("remaining-settings-done", "Done");
        delay("remaining-settings-close-pause", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify("remaining-settings-returned-game", () -> require(Minecraft.getInstance().screen == null,
                "Guard setup did not return to gameplay"));
    }

    private static void storageDrawerEscapeCleanup() {
        String id = "storage-settings-drawer-escape-cleanup";
        Screen[] opened = new Screen[1];
        int[] menuId = new int[1];
        begin(new Scene(id, STORAGE, "storage", "Physical Escape dismisses the native drawer, then closes its menu while W remains held"));
        delay(id + "-open-native-drawer", 12, () -> {
            double[] at = boxCenter(container(), "chestDrawerBounds");
            ParityX11.move(at[0], at[1]); ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        });
        verify(id + "-drawer-ready", () -> {
            require((Boolean) container().getClass().getMethod("chestDrawerOpen").invoke(container()), "Native drawer did not open");
            opened[0] = Minecraft.getInstance().screen;
            menuId[0] = container().getMenu().containerId;
        });
        restartMeasurement(id);
        delay(id + "-hold-W", 6, () -> ParityX11.press(GLFW.GLFW_KEY_W));
        verify(id + "-before-escape", () -> {
            require(physicalW() && keysReleased(), "Drawer-close precondition requires held physical W with movement suppressed");
            supplemental(id + "-before", "Actual native drawer before physical Escape; W held with gameplay movement suppressed");
        });
        delay(id + "-escape-drawer", 10, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify(id + "-drawer-dismissed", () -> {
            boolean sameMenu = Minecraft.getInstance().screen == opened[0] && container().getMenu().containerId == menuId[0];
            require(sameMenu && !(Boolean) container().getClass().getMethod("chestDrawerOpen").invoke(container()) && physicalW(),
                    "First Escape must dismiss only the native drawer");
            metrics.put("first_escape_only_closes_drawer", true);
            supplemental(id + "-menu-open", "First physical Escape dismissed the drawer; the same real Storage menu is still open");
        });
        delay(id + "-escape-menu", 12, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify(id + "-menu-closed", () -> {
            require(Minecraft.getInstance().screen == null && physicalW() && keysReleased(),
                    "Second Escape must close the native menu and release gameplay input while W remains held");
            metrics.put("held_W_release_on_second_escape", true);
            CLEANUP.add(Map.of("check", id + "-physical-close-while-W-held", "movement_keys_released", true,
                    "physical_W_still_held", true, "guard_observed", true));
        });
        delay(id + "-release-W", 10, () -> ParityX11.release(GLFW.GLFW_KEY_W));
        serverStep(id + "-authoritative-after", () -> after = snapshot());
        delay(id + "-render-after", 6, () -> {});
        verify(id + "-record", () -> {
            boolean conserved = before.totals().equals(after.totals());
            boolean untouched = same(before.inventory(), after.inventory()) && same(before.chest(), after.chest())
                    && same(before.cube(), after.cube()) && before.cursor().isEmpty() && after.cursor().isEmpty()
                    && before.favorites().equals(after.favorites());
            boolean menuClosed = after.json().get("menu_class").equals("net.minecraft.world.inventory.InventoryMenu")
                    && ((Number) after.json().get("container_id")).intValue() == 0;
            metrics.put("server_menu_closed_to_inventory", menuClosed);
            metrics.put("guard_observed", menuClosed && conserved && untouched && !physicalW() && keysReleased());
            metrics.put("scope_note", "Native two-stage Escape navigation; unchanged full owned inventories/cube and cursor, with authoritative menu closure");
            Map<String, Long> delta = new LinkedHashMap<>();
            INPUTS.forEach((key, count) -> delta.put(key, count - inputBefore.getOrDefault(key, 0L)));
            metrics.put("physical_event_counts", delta);
            writeSnapshot(id + "-after", after);
            String shot = capture(id);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", id); row.put("screen_class", STORAGE); row.put("action", scene.action());
            row.put("input_method", "physical_x11"); row.put("outcome", new LinkedHashMap<>(metrics));
            row.put("conservation_passed", conserved); row.put("protected_unchanged", untouched);
            row.put("before", variant + "/snapshots/" + id + "-before.json");
            row.put("after", variant + "/snapshots/" + id + "-after.json");
            row.put("actual_run", run); row.put("commit", commit);
            row.put("captures", List.of(Map.of("file", shot, "scenario", id, "screen_class", screenName(),
                    "run", run, "commit", commit, "scope", "Actual game after physical native drawer/menu close; not a headless result")));
            RESULTS.add(row); event("scenario-observed", row); writeResult(null, false);
        });
    }
    private static Button findButton(String label) {
        Screen screen = Minecraft.getInstance().screen;
        if (screen == null) return null;
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> button.active && button.visible && button.getMessage().getString().equals(label)).findFirst().orElse(null);
    }

    private static void closeScreen(String id) {
        delay(id + "-release", 4, ParityX11::releaseAll);
        step(id, () -> {
            if (Minecraft.getInstance().screen != null) ParityX11.tap(GLFW.GLFW_KEY_ESCAPE);
        }, () -> Minecraft.getInstance().screen == null && elapsed(12));
        verify(id + "-cleanup", () -> CLEANUP.add(Map.of("check", id, "movement_keys_released", keysReleased(), "physical_w_released", !physicalW())));
    }

    private static void open(String screen, String id) {
        if (screen.equals(INVENTORY) || screen.equals(EXPERIMENTAL)) {
            step(id + "-physical-open", () -> ParityX11.tap(screen.equals(INVENTORY) ? GLFW.GLFW_KEY_E : GLFW.GLFW_KEY_F12),
                    () -> screenName().equals(screen) && elapsed(screen.equals(EXPERIMENTAL) ? 35 : 20) && nativeReady());
        } else if (screen.equals(ORIGINAL)) {
            serverStep(id + "-native-original-variant-open", () -> openOriginal());
            step(id + "-native-original-ready", () -> {}, () -> screenName().equals(ORIGINAL) && elapsed(30) && nativeReady());
        } else {
            step(id + "-physical-ray-target", () -> {}, () -> elapsed(5) && Minecraft.getInstance().hitResult instanceof BlockHitResult hit
                    && hit.getBlockPos().equals(screen.equals(CHEST) ? chestPos : storagePos));
            step(id + "-physical-right-click-open", () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_RIGHT),
                    () -> screenName().equals(screen) && elapsed(30) && nativeReady());
        }
    }

    private static boolean nativeReady() throws Exception {
        if (!(Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> screen)) return false;
        if (screen.getClass().getName().startsWith("io.wispforest.accessories.")) {
            return (Boolean) screen.getMenu().getClass().getMethod("isValidMenu").invoke(screen.getMenu());
        }
        if (screen.getClass().getName().equals(STORAGE)) return (Boolean) screen.getMenu().getClass().getMethod("chestView").invoke(screen.getMenu());
        return true;
    }

    private static void resetFixture(String kind, String screen) throws Exception {
        ServerPlayer p = player();
        require(p.containerMenu == p.inventoryMenu, "Fixture reset requires closed real server menu");
        require(p.containerMenu.getCarried().isEmpty(), "Closed cursor did not settle before fixture reset");
        p.getInventory().clearContent(); chest(p).clearContent(); cube(p).clearContent(); favorites(p).clear();
        p.getInventory().setItem(0, named(Items.STICK, 1, "Protected hotbar sentinel"));
        p.getInventory().setItem(2, named(Items.COMPASS, 1, "Protected hotbar component"));
        p.getInventory().setItem(39, named(Items.IRON_HELMET, 1, "Protected equipment sentinel"));
        p.getInventory().setItem(40, named(Items.SHIELD, 1, "Protected offhand sentinel"));
        // Use an empty ordinary hand for native block use. This is fixture setup,
        // not a measured input or product configuration change.
        p.getInventory().selected = 1;
        switch (kind) {
            case "gather" -> {
                p.getInventory().setItem(9, new ItemStack(Items.APPLE, 8));
                p.getInventory().setItem(10, new ItemStack(Items.APPLE, 5));
                p.getInventory().setItem(11, new ItemStack(Items.APPLE, 7));
                p.getInventory().setItem(12, new ItemStack(Items.STONE, 11));
            }
            case "distribute" -> p.getInventory().setItem(9, new ItemStack(Items.APPLE, 12));
            case "wheel" -> {
                p.getInventory().setItem(9, new ItemStack(Items.STONE, 8));
                chest(p).setItem(0, new ItemStack(Items.STONE, 12));
                chest(p).setItem(26, new ItemStack(Items.STONE, 3));
            }
            case "shift" -> {
                p.getInventory().setItem(9, new ItemStack(Items.APPLE, 8));
                p.getInventory().setItem(10, new ItemStack(Items.STONE, 5));
                chest(p).setItem(26, new ItemStack(Items.DIRT, 2));
            }
            case "sort" -> seedSort(p.getInventory(), 9);
            case "chest-sort" -> seedSort(chest(p), 0);
            case "storage" -> {
                for (int i = 0; i < cube(p).getContainerSize(); i++) cube(p).setItem(i,
                        named(i % 2 == 0 ? Items.DIAMOND : Items.APPLE, i % 17 + 1, "Synthetic storage slot " + i));
            }
            default -> {
                p.getInventory().setItem(9, named(Items.DIAMOND, 13, "Synthetic component specimen"));
                p.getInventory().setItem(10, new ItemStack(Items.APPLE, 7));
            }
        }
        teleport(p, screen.equals(CHEST) ? chestPos : screen.equals(STORAGE) ? storagePos : null);
        p.setHealth(p.getMaxHealth()); p.getFoodData().setFoodLevel(20);
        p.inventoryMenu.broadcastChanges();
    }

    private static void seedSort(Container target, int offset) {
        target.setItem(offset, new ItemStack(Items.STONE, 8));
        target.setItem(offset + 1, new ItemStack(Items.APPLE, 4));
        target.setItem(offset + 2, named(Items.DIAMOND, 13, "Synthetic component specimen"));
        target.setItem(offset + 3, new ItemStack(Items.APPLE, 7));
        target.setItem(offset + 4, new ItemStack(Items.DIRT, 5));
    }

    private static void teleport(ServerPlayer p, BlockPos target) {
        float yaw = 180, pitch = 0;
        if (target != null) {
            double dx = target.getX() - anchor.getX(), dz = target.getZ() - anchor.getZ();
            yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            pitch = (float) Math.toDegrees(Math.atan2(1.12, Math.hypot(dx, dz)));
        }
        p.connection.teleport(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5, yaw, pitch);
        p.setDeltaMovement(0, 0, 0);
    }

    private static Snapshot snapshot() throws Exception {
        ServerPlayer p = player();
        List<ItemStack> inventory = copy(p.getInventory()), chest = copy(chest(p)), cube = copy(cube(p));
        List<ItemStack> extra = new ArrayList<>();
        // Extra menu slots are checked separately. Storage uses proxy mirrors and
        // their quantities must never be counted a second time as owned items.
        if (!p.containerMenu.getClass().getName().startsWith("dev.anya.storage.")) {
            for (Slot slot : p.containerMenu.slots) {
                if (slot.container != p.getInventory() && slot.container != chest(p) && slot.container != cube(p)) extra.add(slot.getItem().copy());
            }
        }
        ItemStack cursor = p.containerMenu.getCarried().copy();
        Map<String, Integer> totals = new TreeMap<>();
        for (List<ItemStack> group : List.of(inventory, chest, cube)) for (ItemStack stack : group) addTotal(totals, p, stack);
        addTotal(totals, p, cursor);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("format", "Authoritative server ItemStack.saveOptional SNBT; components and counts intact");
        json.put("synthetic_data_only", true); json.put("actual_run", run); json.put("commit", commit);
        json.put("menu_class", p.containerMenu.getClass().getName()); json.put("container_id", p.containerMenu.containerId);
        json.put("server_state_id", p.containerMenu.getStateId()); json.put("player_position", List.of(p.getX(), p.getY(), p.getZ()));
        json.put("player_inventory", data(inventory, p)); json.put("physical_chest", data(chest, p));
        json.put("physical_owned_cube", data(cube, p)); json.put("protected_menu_slots", data(extra, p));
        json.put("cursor", cursor.saveOptional(p.registryAccess()).toString()); json.put("component_identity_totals", totals);
        json.put("native_favorites", Set.copyOf(favorites(p)));
        return new Snapshot(inventory, chest, cube, extra, cursor, totals, Set.copyOf(favorites(p)), json);
    }

    private static boolean protectedSame(Snapshot first, Snapshot second) {
        for (int i = 0; i < first.inventory().size(); i++) if ((i < 9 || i >= 36)
                && !ItemStack.matches(first.inventory().get(i), second.inventory().get(i))) return false;
        if (!same(first.extra(), second.extra())) return false;
        if (scene.screen().equals(STORAGE)) return same(first.inventory(), second.inventory()) && same(first.chest(), second.chest()) && same(first.cube(), second.cube());
        return same(first.cube(), second.cube());
    }
    private static double serverDistance() {
        List<?> initial = (List<?>) before.json().get("player_position"), finalPosition = (List<?>) after.json().get("player_position");
        return Math.hypot(((Number) finalPosition.get(0)).doubleValue() - ((Number) initial.get(0)).doubleValue(),
                ((Number) finalPosition.get(2)).doubleValue() - ((Number) initial.get(2)).doubleValue());
    }
    private static void addTotal(Map<String, Integer> totals, ServerPlayer player, ItemStack stack) {
        if (!stack.isEmpty()) totals.merge(stack.copyWithCount(1).saveOptional(player.registryAccess()).toString(), stack.getCount(), Integer::sum);
    }
    private static List<String> data(List<ItemStack> items, ServerPlayer p) { return items.stream().map(stack -> stack.saveOptional(p.registryAccess()).toString()).toList(); }
    private static List<ItemStack> copy(Container source) {
        List<ItemStack> result = new ArrayList<>();
        for (int i = 0; i < source.getContainerSize(); i++) result.add(source.getItem(i).copy());
        return List.copyOf(result);
    }
    private static boolean same(List<ItemStack> first, List<ItemStack> second) {
        if (first.size() != second.size()) return false;
        for (int i = 0; i < first.size(); i++) if (!ItemStack.matches(first.get(i), second.get(i))) return false;
        return true;
    }
    private static int count(List<ItemStack> items, Item item) { return items.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum(); }
    private static boolean orderedAndMerged(List<ItemStack> items) {
        String previous = ""; boolean emptySeen = false;
        List<ItemStack> seen = new ArrayList<>();
        for (ItemStack stack : items) {
            if (stack.isEmpty()) { emptySeen = true; continue; }
            if (emptySeen) return false;
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if (id.compareTo(previous) < 0) return false;
            for (ItemStack earlier : seen) if (ItemStack.isSameItemSameComponents(earlier, stack) && earlier.getCount() < earlier.getMaxStackSize()) return false;
            previous = id; seen.add(stack);
        }
        return true;
    }

    private static void pointPlayer(String id, int inventoryIndex) {
        delay(id, 18, () -> {
            Slot slot = container().getMenu().slots.stream().filter(s -> s.container == Minecraft.getInstance().player.getInventory()
                    && s.getContainerSlot() == inventoryIndex).findFirst().orElseThrow(() -> new IllegalStateException("Real player slot missing: " + inventoryIndex));
            point(slot);
        });
        verify(id + "-actual-hover", ParityDriver::verifyHover);
    }
    private static void pointChest(String id, int index) {
        delay(id, 18, () -> {
            Slot slot = container().getMenu().slots.stream().filter(s -> s.container != Minecraft.getInstance().player.getInventory()
                    && s.getContainerSlot() == index).findFirst().orElseThrow(() -> new IllegalStateException("Real chest slot missing"));
            point(slot);
        });
        verify(id + "-actual-hover", ParityDriver::verifyHover);
    }
    private static void point(Slot slot) throws Exception {
        require(slot.isActive(), "Intended real slot is inactive: " + slot.index);
        targetSlot = slot;
        int left = (Integer) field(container(), "leftPos"), top = (Integer) field(container(), "topPos");
        double x = left + slot.x + 8, y = top + slot.y + 8;
        event("physical-slot-target", Map.of("scenario", scene.id(), "menu_slot", slot.index, "container_slot", slot.getContainerSlot(),
                "slot_class", slot.getClass().getName(), "gui_x", x, "gui_y", y));
        ParityX11.move(x, y);
    }
    private static void verifyHover() throws Exception {
        Object hovered = field(container(), "hoveredSlot");
        require(hovered == targetSlot, "Actual rendered hovered slot differs from intended pointer target; screen=" + screenName()
                + "; intended=" + targetSlot.index + "; actual=" + (hovered instanceof Slot slot ? slot.index : "none"));
        event("physical-hover-confirmed", Map.of("scenario", scene.id(), "menu_slot", targetSlot.index,
                "container_slot", targetSlot.getContainerSlot(), "slot_class", targetSlot.getClass().getName()));
    }
    private static Object field(Object object, String name) throws Exception {
        for (Class<?> type = object.getClass(); type != null; type = type.getSuperclass()) {
            try { Field field = type.getDeclaredField(name); field.setAccessible(true); return field.get(object); }
            catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(object.getClass().getName() + "." + name);
    }
    private static double[] boxCenter(Screen screen, String method, Object... args) throws Exception {
        Object box = args.length == 0 ? screen.getClass().getMethod(method).invoke(screen)
                : screen.getClass().getMethod(method, int.class).invoke(screen, args[0]);
        int x = (Integer) box.getClass().getMethod("x").invoke(box), y = (Integer) box.getClass().getMethod("y").invoke(box);
        int width = (Integer) box.getClass().getMethod("width").invoke(box), height = (Integer) box.getClass().getMethod("height").invoke(box);
        require(width > 0 && height > 0, "Native control bounds unavailable");
        return new double[]{x + width / 2.0, y + height / 2.0};
    }
    private static int storageFirstSlot() throws Exception { return (Integer) container().getMenu().getClass().getMethod("firstSlot").invoke(container().getMenu()); }
    private static void openOriginal() throws Exception {
        Class<?> type = Class.forName("io.wispforest.accessories.menu.AccessoriesMenuVariant");
        Class.forName("io.wispforest.accessories.Accessories").getMethod("openAccessoriesMenu", Player.class, type, LivingEntity.class)
                .invoke(null, player(), type.getField("ORIGINAL").get(null), null);
    }
    @SuppressWarnings("unchecked") private static Set<String> favorites(ServerPlayer p) throws Exception {
        Object state = Class.forName("dev.anya.storage.Profiles").getMethod("of", ServerPlayer.class).invoke(null, p);
        return (Set<String>) state.getClass().getField("favorites").get(state);
    }
    private static Container cube(ServerPlayer p) {
        Object entity = p.serverLevel().getBlockEntity(storagePos);
        require(entity instanceof Container && entity.getClass().getName().equals("dev.anya.storage.StorageEntity"), "Native owned Storage cube absent");
        return (Container) entity;
    }
    private static Container chest(ServerPlayer p) {
        Object entity = p.serverLevel().getBlockEntity(chestPos);
        require(entity instanceof Container, "Physical chest absent");
        return (Container) entity;
    }
    private static ItemStack named(Item item, int count, String name) {
        ItemStack stack = new ItemStack(item, count); stack.set(DataComponents.CUSTOM_NAME, Component.literal(name)); return stack;
    }
    private static ServerPlayer player() {
        var server = Minecraft.getInstance().getSingleplayerServer();
        ServerPlayer player = server == null ? null : server.getPlayerList().getPlayer(playerId);
        require(player != null, "Disposable server player absent"); return player;
    }
    private static AbstractContainerScreen<?> container() {
        require(Minecraft.getInstance().screen instanceof AbstractContainerScreen<?>, "Real container screen required: " + screenName());
        return (AbstractContainerScreen<?>) Minecraft.getInstance().screen;
    }
    private static String screenName() { Screen screen = Minecraft.getInstance().screen; return screen == null ? "none" : screen.getClass().getName(); }
    private static String overlayName(Minecraft mc) { return mc.getOverlay() == null ? "none" : mc.getOverlay().getClass().getName(); }
    private static String activeStage() {
        if (!initialized) return "initializing";
        if (!creating) return "awaiting-title";
        if (!planned) return "awaiting-world";
        return index < STEPS.size() ? STEPS.get(index).name() : "complete";
    }
    private static boolean physicalW() { return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), GLFW.GLFW_KEY_W); }
    private static boolean physicalMouse(int button) { return GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().getWindow(), button) == GLFW.GLFW_PRESS; }
    private static boolean keysReleased() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && !mc.options.keyUp.isDown() && !mc.options.keyDown.isDown() && !mc.options.keyLeft.isDown()
                && !mc.options.keyRight.isDown() && !mc.options.keyJump.isDown() && !mc.player.input.up && !mc.player.input.down
                && !mc.player.input.left && !mc.player.input.right && !mc.player.input.jumping;
    }
    private static boolean elapsed(int count) { return ticks - enteredTick >= count; }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    private static void step(String name, Work start, Ready ready) { STEPS.add(new Step(name, start, ready, 500)); }
    private static void delay(String name, int ticks, Work start) { step(name, start, () -> elapsed(ticks)); }
    private static void verify(String name, Work work) { step(name, work, () -> true); }
    private static void serverStep(String name, Work action) {
        step(name, () -> serverWork = Minecraft.getInstance().getSingleplayerServer().submit(() -> {
            try { action.run(); } catch (Exception e) { throw new IllegalStateException("Synthetic fixture server action failed", e); }
        }), () -> { if (serverWork == null || !serverWork.isDone()) return false; serverWork.join(); return true; });
    }

    private static void mousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        inputEvent("mouse_pressed", Map.of("button", event.getButton(), "x", event.getMouseX(), "y", event.getMouseY(), "canceled", event.isCanceled()));
        // Read the native renderer only. This does not call Flow, replace a slot,
        // change focus, or substitute for the physical action being measured.
        if (!initialized || finished || !screenName().equals(EXPERIMENTAL)) return;
        try {
            Minecraft mc = Minecraft.getInstance();
            int left = (Integer) field(container(), "leftPos"), top = (Integer) field(container(), "topPos");
            Object root = owoRoot();
            var childAt = Class.forName("io.wispforest.owo.ui.core.ParentComponent").getMethod("childAt", int.class, int.class);
            List<Map<String, Object>> slots = new ArrayList<>();
            for (Slot slot : container().getMenu().slots) {
                if (slot.container != mc.player.getInventory() || slot.getContainerSlot() < 9 || slot.getContainerSlot() >= 36) continue;
                Object leaf = childAt.invoke(root, left + slot.x + 8, top + slot.y + 8);
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("menu_slot", slot.index); row.put("inventory_slot", slot.getContainerSlot());
                row.put("relative_x", slot.x); row.put("relative_y", slot.y);
                row.put("gui_x", left + slot.x); row.put("gui_y", top + slot.y);
                row.put("slot_class", slot.getClass().getName()); row.put("active", slot.isActive());
                row.put("fake", slot.isFake()); row.put("may_pickup", slot.mayPickup(mc.player));
                row.put("allow_modification", slot.allowModification(mc.player));
                row.put("topmost_component", leaf == null ? "none" : leaf.getClass().getName());
                row.put("topmost_slot_identity", leaf != null && leaf.getClass().getName().equals(EXPERIMENTAL + "$ExtendedSlotComponent")
                        && leaf.getClass().getMethod("slot").invoke(leaf) == slot);
                slots.add(row);
            }
            event("native-slot-geometry", Map.of("scenario", scene == null ? "setup" : scene.id(),
                    "left", left, "top", top, "width", container().width, "height", container().height,
                    "physical_button", event.getButton(), "input_canceled", event.isCanceled(), "ordinary_main_slots", slots));
        } catch (Exception unavailable) {
            try { event("native-slot-geometry-unavailable", Map.of("exception", unavailable.getClass().getName())); }
            catch (Exception writeFailure) { throw new IllegalStateException("Could not retain native diagnostic", writeFailure); }
        }
    }
    private static void mouseReleased(ScreenEvent.MouseButtonReleased.Pre event) { inputEvent("mouse_released", Map.of("button", event.getButton(), "canceled", event.isCanceled())); }
    private static void mouseDragged(ScreenEvent.MouseDragged.Pre event) { inputEvent("mouse_dragged", Map.of("x", event.getMouseX(), "y", event.getMouseY(), "canceled", event.isCanceled())); }
    private static void mouseScrolled(ScreenEvent.MouseScrolled.Pre event) { inputEvent("mouse_scrolled", Map.of("delta_y", event.getScrollDeltaY(), "canceled", event.isCanceled())); }
    private static void keyPressed(ScreenEvent.KeyPressed.Pre event) { inputEvent("key_pressed", Map.of("key", event.getKeyCode(), "canceled", event.isCanceled())); }
    private static void inputEvent(String kind, Map<String, Object> values) {
        if (!initialized || finished) return;
        INPUTS.merge(kind, 1L, Long::sum);
        try { Map<String, Object> row = new LinkedHashMap<>(values); row.put("screen", screenName()); event(kind, row); }
        catch (Exception failure) { throw new IllegalStateException("Could not record physical input", failure); }
    }
    private static void writeSnapshot(String name, Snapshot snapshot) throws Exception {
        Files.writeString(output.resolve("snapshots/" + name + ".json"), JSON.toJson(snapshot.json()) + "\n");
    }
    private static String capture(String name) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(output.resolve("screenshots/" + name + ".png")); }
        String relative = variant + "/screenshots/" + name + ".png";
        event("original-screenshot", Map.of("file", relative, "scenario", name, "screen", screenName(), "run", run, "commit", commit));
        return relative;
    }
    private static void event(String kind, Map<String, ?> detail) throws Exception {
        if (output == null) return;
        Map<String, Object> row = new LinkedHashMap<>(); row.put("event", kind); row.put("tick", ticks); row.putAll(detail);
        Files.writeString(output.resolve("events.jsonl"), LINE.toJson(row) + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        if (kind.equals("step-start") || kind.equals("scenario-observed") || kind.equals("heartbeat"))
            System.out.println("FLOW_PARITY " + LINE.toJson(row));
    }
    private static void heartbeat(Minecraft mc, boolean force) throws Exception {
        if (output == null) return;
        long now = System.currentTimeMillis();
        if (!force && now - lastHeartbeatAt < HEARTBEAT_INTERVAL_MS) return;
        lastHeartbeatAt = now;
        Map<String, Object> progress = new LinkedHashMap<>();
        progress.put("timestamp_utc", java.time.Instant.ofEpochMilli(now).toString());
        progress.put("actual_run", run); progress.put("commit", commit); progress.put("variant", variant);
        progress.put("elapsed_ms", started == 0 ? 0 : now - started);
        progress.put("since_world_request_ms", worldRequestedAt == 0 ? 0 : now - worldRequestedAt);
        progress.put("active_step", activeStage()); progress.put("step_entered", entered);
        progress.put("step_elapsed_ticks", entered ? ticks - enteredTick : 0);
        progress.put("screen", screenName()); progress.put("overlay", overlayName(mc));
        progress.put("player_ready", mc.player != null); progress.put("level_ready", mc.level != null);
        progress.put("integrated_server_ready", mc.getSingleplayerServer() != null);
        progress.put("player_tick_count", mc.player == null ? 0 : mc.player.tickCount);
        progress.put("completed_observations", RESULTS.size()); progress.put("finished", finished);
        progress.put("deadline_scope", "Responsive client ticks; external workflow timeout still bounds a frozen client or pre-game preparation");
        Files.writeString(output.resolve("progress.json"), JSON.toJson(progress) + "\n");
        event("heartbeat", progress);
    }
    private static void writeResult(Throwable failure, boolean complete) throws Exception {
        Map<String, Object> result = new LinkedHashMap<>(IDENTITY);
        result.put("status", failure != null ? "infrastructure_failed" : complete ? "completed_observations" : "observations_in_progress");
        result.put("infrastructure_success", failure == null && complete); result.put("variant", variant);
        result.put("actual_run", run); result.put("commit", commit); result.put("scenario_results", RESULTS);
        result.put("supplemental_captures", SUPPLEMENTAL);
        result.put("input_cleanup", CLEANUP); result.put("input_method", "physical_x11");
        result.put("full_pack_parity", false); result.put("removal_clearance", false);
        result.put("server", "Disposable integrated NeoForge server, synthetic owned fixtures; not a dedicated-server parity claim");
        result.put("limitations", List.of(
                "Focused fixture only; no claim of complete Unyielding pack parity or removal readiness",
                "Original Accessories variant uses its real server opening API; interactions inside are physical XTEST",
                "Accessories main-player drag and physical-cube movement are narrowly supported; all native custom item slots remain ceded",
                "Four legacy input mods do not provide generic middle-click sorting; SophisticatedCore is outside this fixture",
                "Storage favorite, grid wheel, search and movement are observed; Storage native withdrawal drag and tablet views are untested",
                "No new simulated latency or dedicated server test here; previously completed separate evidence must retain its own run and scope",
                "Equipment is populated with synthetic protected sentinels; proprietary currency/locked/ghost inventories are not instantiated here",
                "Earlier focused recipe-overlay evidence is separate; no overlay loaded in these focused paired runs"));
        if (failure != null) {
            result.put("error", failure.toString()); result.put("failed_stage", activeStage());
            result.put("screen", screenName());
            result.put("overlay", overlayName(Minecraft.getInstance()));
            try { result.put("failure_screenshot", capture("failure-observed-frame")); }
            catch (Exception captureFailure) { result.put("failure_capture_error", captureFailure.toString()); }
        }
        Files.writeString(output.resolve("result.json"), JSON.toJson(result) + "\n");
    }
    private static void finish(Throwable failure) {
        if (finished) return;
        finished = true;
        if (inputReady) ParityX11.releaseAll();
        if (failure != null) failure.printStackTrace();
        try {
            if (output != null) {
                heartbeat(Minecraft.getInstance(), true);
                writeResult(failure, failure == null);
            }
        }
        catch (Throwable reportingFailure) { reportingFailure.printStackTrace(); }
        Minecraft.getInstance().stop();
    }
}
