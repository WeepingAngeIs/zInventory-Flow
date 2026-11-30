package dev.anya.inventoryflow.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import dev.anya.inventoryflow.config.FlowConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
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
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Source-only, GitHub-hosted optional-mod probe; excluded from the playable JAR.
 * Opens registered third-party screens through their real integrated-server APIs.
 * A pass establishes safe refusal and the specific native controls exercised here,
 * never replacement parity or generic support for these custom inventories.
 */
public final class CompatCiHarness {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson JSON_LINE = new Gson();
    private static final String EXPERIMENTAL = "io.wispforest.accessories.client.gui.AccessoriesExperimentalScreen";
    private static final String ORIGINAL = "io.wispforest.accessories.client.gui.AccessoriesScreen";
    private static final String STORAGE = "dev.anya.storage.Client$Screen";
    private static final String WORLD = "inventoryflow-compat-disposable";
    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<Map<String, Object>> CHECKS = new ArrayList<>();
    private static final Map<String, String> VERSIONS = new LinkedHashMap<>();
    private static Path evidence;
    private static UUID playerId;
    private static BlockPos storagePos;
    private static CompletableFuture<?> serverWork;
    private static List<ItemStack> initialServerItems;
    private static List<ItemStack> finalServerItems;
    private static List<String> initialServerData;
    private static List<String> finalServerData;
    private static int ticks, stepTick, index;
    private static long started;
    private static boolean initialized, creating, planned, entered, finished, holdingW;
    private static boolean inputReady, customScreensPassed, overlayStarted;
    private static boolean expectedCrafting;
    private static int firstStorageSlot;
    private static double startX, startZ;
    private static EditBox search;

    private CompatCiHarness() {}

    @FunctionalInterface private interface Work { void run() throws Exception; }
    @FunctionalInterface private interface Ready { boolean get() throws Exception; }
    private record Step(String name, Work start, Ready ready) {}

    public static void tick() {
        if (finished || !Boolean.getBoolean("inventoryflow.ci.compat")) return;
        Minecraft mc = Minecraft.getInstance();
        try {
            if (!initialized) initialize(mc);
            ticks++;
            if (System.currentTimeMillis() - started > 540_000) throw new IllegalStateException("Optional fixture timed out");
            if (holdingW) assertNoMovement(mc);
            if (!creating) {
                if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
                creating = true;
                GameRules rules = new GameRules();
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                rules.getRule(GameRules.RULE_SPAWN_CHUNK_RADIUS).set(0, null);
                LevelSettings settings = new LevelSettings(WORLD, GameType.SURVIVAL, false,
                        Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
                event("world-creation", Map.of("world", WORLD, "gamemode", "survival", "disposable", true));
                mc.createWorldOpenFlows().createFreshLevel(WORLD, settings,
                        new WorldOptions(1211249L, false, false), WorldPresets::createNormalWorldDimensions, new TitleScreen());
                return;
            }
            if (!planned) {
                if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.player.tickCount < 60) return;
                require(mc.gameMode != null && !mc.gameMode.hasInfiniteItems(), "Compatibility assertions must run in survival");
                playerId = mc.player.getUUID();
                plan(mc);
                planned = true;
            }
            if (index == STEPS.size()) {
                // Overlay sorting intentionally reorders inventory. Preserve the strict
                // custom-screen equality result before beginning that separate scenario.
                customScreensPassed = true;
                if (ModList.get().isLoaded("emi") || ModList.get().isLoaded("jei")) {
                    if (!overlayStarted) {
                        overlayStarted = true;
                        OverlayCiProbe.start(evidence);
                    }
                    if (!OverlayCiProbe.tick()) return;
                }
                finish(mc, null);
                return;
            }
            Step step = STEPS.get(index);
            if (!entered) {
                entered = true; stepTick = ticks;
                event("step-start", Map.of("step", step.name()));
                step.start().run();
            }
            if (ticks - stepTick > 800) throw new IllegalStateException("Timed out: " + step.name() + "; screen=" + screenName(mc));
            if (step.ready().get()) {
                event("step-pass", Map.of("step", step.name(), "ticks", ticks - stepTick));
                CHECKS.add(Map.of("check", step.name(), "status", "passed"));
                entered = false; index++;
            }
        } catch (Throwable failure) {
            finish(mc, failure);
        }
    }

    private static void initialize(Minecraft mc) throws Exception {
        require("true".equals(System.getenv("GITHUB_ACTIONS"))
                        && "github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT")),
                "Compatibility harness is restricted to GitHub-hosted Actions");
        Path workspace = Path.of(System.getenv("GITHUB_WORKSPACE")).toRealPath();
        Path runtime = mc.gameDirectory.toPath().toRealPath();
        require(runtime.equals(workspace.resolve("run-compat")), "Refusing a non-CI game directory");
        require(!Files.exists(runtime.resolve("saves").resolve(WORLD)), "Refusing to reuse a saved world");
        evidence = workspace.resolve("evidence");
        Files.createDirectories(evidence.resolve("compat-screenshots"));
        require(Files.isRegularFile(evidence.resolve("compat-fixture-provenance.json")), "Fixture provenance missing");
        for (var mod : ModList.get().getMods()) {
            VERSIONS.put(mod.getModId(), mod.getVersion().toString());
            String id = mod.getModId().toLowerCase(java.util.Locale.ROOT);
            require(!id.contains("mousetweak") && !id.startsWith("invmove"), "An old replacement mod is still installed: " + id);
        }
        exactVersion("accessories", "1.1.0-beta.53+1.21.1");
        exactVersion("owo", "0.12.15.5-beta.1+1.21");
        exactVersion("anyastorage", "0.3.0-beta.9-camera");
        exactVersion("minecraft", "1.21.1");
        exactVersion("neoforge", "21.1.249");
        CiX11Input.focus();
        inputReady = true;
        NeoForge.EVENT_BUS.addListener(CompatCiHarness::renderLabel);
        FlowConfig.get().dragEnabled = FlowConfig.get().scrollEnabled = FlowConfig.get().sortEnabled = true;
        FlowConfig.get().movementEnabled = true; // In-memory CI preference; not saved to any user profile.
        started = System.currentTimeMillis();
        initialized = true;
        event("fixture-start", Map.of("versions", VERSIONS, "scope", "safe fallback, not full-pack parity"));
    }

    private static void plan(Minecraft mc) {
        step("prepare-owned-server-fixtures", () -> serverWork = server(() -> {
            ServerPlayer p = serverPlayer();
            p.setGameMode(GameType.SURVIVAL);
            int x = p.blockPosition().getX(), z = p.blockPosition().getZ(), y = Math.max(90, p.blockPosition().getY() + 2);
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                p.serverLevel().setBlockAndUpdate(new BlockPos(x + dx, y - 1, z + dz), Blocks.STONE.defaultBlockState());
                for (int dy = 0; dy < 4; dy++) p.serverLevel().setBlockAndUpdate(new BlockPos(x + dx, y + dy, z + dz), Blocks.AIR.defaultBlockState());
            }
            p.connection.teleport(x + 0.5, y, z + 0.5, 0, 0);
            p.getInventory().setItem(9, named(Items.DIAMOND, 13, "Server fixture: components remain intact"));
            p.getInventory().setItem(10, new ItemStack(Items.APPLE, 7));
            storagePos = new BlockPos(x + 2, y, z);
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("anyastorage", "uwu_cube"));
            require(block != Blocks.AIR, "Exact Anya cube block is not registered");
            p.serverLevel().setBlockAndUpdate(storagePos, block.defaultBlockState());
            // Ordinary placement callback assigns ownership to this fixture's actual player.
            block.setPlacedBy(p.serverLevel(), storagePos, block.defaultBlockState(), p, new ItemStack(block));
            Container cube = storageContainer(p);
            require(cube.getContainerSize() == 216, "Unexpected Anya physical cube capacity");
            for (int i = 0; i < cube.getContainerSize(); i++) {
                cube.setItem(i, named(i % 2 == 0 ? Items.DIAMOND : Items.APPLE, i % 17 + 1, "Fixture slot " + i));
            }
            p.inventoryMenu.broadcastChanges();
            initialServerItems = serverItems(p);
            initialServerData = initialServerItems.stream().map(stack -> stack.saveOptional(p.registryAccess()).toString()).toList();
        }), CompatCiHarness::serverDone);

        step("open-actual-accessories-experimental", () -> serverWork = server(() -> openAccessories("EXPERIMENTAL_V1")),
                () -> serverDone() && isScreen(EXPERIMENTAL) && elapsed(30));
        verify("accessories-experimental-all-slots-denied", () -> probeDenied(container(), "accessories-experimental"));
        step("accessories-native-crafting-toggle", () -> {
            var screen = container();
            boolean before = (Boolean) screen.getClass().getMethod("showCraftingGrid").invoke(screen);
            Object control = screen.getClass().getMethod("component", Class.class, String.class).invoke(screen,
                    Class.forName("io.wispforest.owo.ui.component.ButtonComponent"), "crafting_grid_button");
            require(control instanceof Button, "Actual Accessories crafting-grid button is unavailable");
            Button button = (Button) control;
            expectedCrafting = !before;
            click(screen, button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, 0);
        }, () -> elapsed(12) && (Boolean) container().getClass().getMethod("showCraftingGrid").invoke(container()) == expectedCrafting);
        verify("accessories-experimental-screenshot", () -> screenshot("accessories-experimental-safe-fallback"));
        movementStep("accessories-held-movement-denied");
        step("close-accessories-experimental", () -> mc.player.closeContainer(), () -> mc.screen == null && elapsed(8));
        step("open-actual-accessories-original", () -> serverWork = server(() -> openAccessories("ORIGINAL")),
                () -> serverDone() && isScreen(ORIGINAL) && elapsed(25));
        verify("accessories-original-all-slots-denied", () -> {
            probeDenied(container(), "accessories-original"); screenshot("accessories-original-safe-fallback");
        });
        step("close-accessories-original", () -> mc.player.closeContainer(), () -> mc.screen == null && elapsed(8));

        step("open-actual-anya-storage-cube", () -> serverWork = server(() -> {
            ServerPlayer p = serverPlayer();
            Class<?> entity = Class.forName("dev.anya.storage.StorageEntity");
            Class.forName("dev.anya.storage.StoreMenu").getMethod("container", ServerPlayer.class, entity)
                    .invoke(null, p, p.serverLevel().getBlockEntity(storagePos));
        }), () -> serverDone() && isScreen(STORAGE) && elapsed(35)
                && (Boolean) container().getMenu().getClass().getMethod("chestView").invoke(container().getMenu()));
        verify("anya-storage-all-proxy-slots-denied", () -> {
            probeDenied(container(), "anya-storage-cube");
            for (Slot slot : container().getMenu().slots) {
                require(!slot.mayPickup(mc.player) && !slot.mayPlace(new ItemStack(Items.APPLE)), "A Storage proxy unexpectedly accepted vanilla ownership");
            }
            screenshot("anya-storage-actual-cube-safe-fallback");
        });
        step("anya-native-middle-click-favorite", () -> {
            require(!container().getMenu().getSlot(0).getItem().isEmpty(), "Anya first displayed cell is empty");
            double[] at = boxCenter(container(), "chestCellBounds", 0);
            click(container(), at[0], at[1], 2);
        }, () -> elapsed(20));
        step("anya-server-confirms-native-favorite", () -> serverWork = server(() -> {
            require(favorites(serverPlayer()).contains("minecraft:diamond"), "Native middle click did not reach Storage favorites");
        }), CompatCiHarness::serverDone);
        step("anya-native-middle-click-restores-favorite", () -> {
            double[] at = boxCenter(container(), "chestCellBounds", 0);
            click(container(), at[0], at[1], 2);
        }, () -> elapsed(20));
        step("anya-server-confirms-favorite-restored", () -> serverWork = server(() -> {
            require(!favorites(serverPlayer()).contains("minecraft:diamond"), "Second native middle click did not restore favorite state");
        }), CompatCiHarness::serverDone);
        step("anya-native-wheel-remains-grid-navigation", () -> {
            firstStorageSlot = storageFirstSlot();
            double[] at = boxCenter(container(), "chestCellBounds", 0);
            var event = new ScreenEvent.MouseScrolled.Pre(container(), at[0], at[1], 0, -1);
            NeoForge.EVENT_BUS.post(event);
            require(!event.isCanceled(), "Inventory Flow intercepted Anya's native wheel");
            require(container().mouseScrolled(at[0], at[1], 0, -1), "Actual Storage screen did not handle its grid wheel");
        }, () -> elapsed(15) && storageFirstSlot() > firstStorageSlot);
        verify("anya-native-search-focus", () -> {
            double[] at = boxCenter(container(), "chestSearchBounds");
            click(container(), at[0], at[1], 0);
            search = container().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Exact beta9 search widget is absent from children"));
            require(search.isFocused(), "Native Storage search click did not focus text");
            require(TextFocusGuard.blocks(container()), "Storage text focus must block Inventory Flow gameplay input");
        });
        movementStep("anya-typing-w-keeps-player-still");
        verify("anya-native-text-received-without-gameplay", () -> {
            require(search.getValue().toLowerCase(java.util.Locale.ROOT).contains("w"), "The actual focused Storage search did not receive physical W input");
            require(search.isFocused(), "Storage search lost focus while typing");
            screenshot("anya-storage-typing-safe-fallback");
            var key = new ScreenEvent.KeyPressed.Pre(container(), GLFW.GLFW_KEY_A, 0, GLFW.GLFW_MOD_CONTROL);
            NeoForge.EVENT_BUS.post(key);
            require(!key.isCanceled(), "Inventory Flow intercepted Storage select-all");
            container().keyPressed(GLFW.GLFW_KEY_A, 0, GLFW.GLFW_MOD_CONTROL);
            container().keyPressed(GLFW.GLFW_KEY_BACKSPACE, 0, 0);
        });
        step("anya-clear-search-settles", () -> {}, () -> elapsed(20));
        verify("anya-native-settings-drawer", () -> {
            double[] at = boxCenter(container(), "chestDrawerBounds");
            click(container(), at[0], at[1], 0);
            require((Boolean) container().getClass().getMethod("chestDrawerOpen").invoke(container()), "Native Storage settings drawer did not open");
        });
        step("anya-drawer-screenshot-settles", () -> {}, () -> elapsed(8));
        verify("anya-native-controls-screenshot", () -> screenshot("anya-storage-native-controls-preserved"));
        step("close-anya-storage", () -> mc.player.closeContainer(), () -> mc.screen == null && elapsed(10));
        step("server-verifies-all-item-components-and-totals-unchanged", () -> serverWork = server(() -> {
            ServerPlayer p = serverPlayer();
            finalServerItems = serverItems(p);
            finalServerData = finalServerItems.stream().map(stack -> stack.saveOptional(p.registryAccess()).toString()).toList();
            require(sameItems(initialServerItems, finalServerItems), "Optional probe changed authoritative item stacks/components");
        }), CompatCiHarness::serverDone);
        verify("optional-probe-issued-no-inventory-flow-clicks", () -> {
            require(!FlowRuntime.get().executor().isBusy() && FlowRuntime.get().executor().completedClicks() == 0,
                    "Inventory Flow executed a click on an unsupported screen");
            require(!mc.options.keyUp.isDown() && !mc.player.input.up && !mc.player.input.jumping,
                    "Held movement state leaked after optional screen close");
        });
    }

    private static void probeDenied(AbstractContainerScreen<?> screen, String label) throws Exception {
        require(Minecraft.getInstance().screen == screen && Minecraft.getInstance().player.containerMenu == screen.getMenu(),
                "Probe is not the actual current server-backed menu");
        if (screen.getClass().getName().startsWith("io.wispforest.accessories.")) {
            require((Boolean) screen.getMenu().getClass().getMethod("isValidMenu").invoke(screen.getMenu()),
                    "Accessories menu has not received a valid server synchronization");
        }
        FlowConfig.get().movementScreens.add(screen.getClass().getName());
        require(!FlowConfig.get().itemsEnabledFor(screen) && !FlowConfig.get().movementEnabledFor(screen),
                "Unknown screen gained permission through a preference entry");
        require(RegionPolicy.resolve(screen) == null, "Unsupported menu gained an inventory region");
        List<ItemStack> before = screen.getMenu().slots.stream().map(s -> s.getItem().copy()).toList();
        ItemStack cursor = screen.getMenu().getCarried().copy();
        FlowRuntime runtime = FlowRuntime.get();
        int protectedCount = 0;
        for (Slot slot : screen.getMenu().slots) {
            require(!runtime.sortAt(screen, slot), "Sorting accepted a custom slot");
            require(!runtime.scrollAt(screen, slot, 1) && !runtime.scrollAt(screen, slot, -1), "Wheel accepted a custom slot");
            for (int button = 0; button <= 1; button++) {
                require(!runtime.beginDrag(screen, slot, button, false) && !runtime.beginDrag(screen, slot, button, true),
                        "Drag accepted a custom slot");
            }
            if (slot.getClass() != Slot.class || !slot.isActive() || !slot.mayPickup(Minecraft.getInstance().player)) protectedCount++;
        }
        runtime.endDrag();
        require(!runtime.executor().isBusy(), "Denied gestures queued a transaction");
        require(ItemStack.matches(cursor, screen.getMenu().getCarried()), "Denied gestures changed carried stack");
        require(sameItems(before, screen.getMenu().slots.stream().map(s -> s.getItem().copy()).toList()), "Denied gestures changed client slots");
        event("screen-denial", Map.of("screen", screen.getClass().getName(), "menu", screen.getMenu().getClass().getName(),
                "label", label, "slots_checked", before.size(), "custom_or_inactive_or_take_protected_slots", protectedCount,
                "sort_and_drag_and_both_scroll_directions_denied", true, "movement_enabled_globally", true,
                "movement_on_this_screen", false));
    }

    private static void movementStep(String label) {
        step(label, () -> {
            Minecraft mc = Minecraft.getInstance();
            require(mc.isWindowActive(), "Hosted game window is not focused");
            startX = mc.player.getX(); startZ = mc.player.getZ();
            CiX11Input.press(GLFW.GLFW_KEY_W); holdingW = true;
        }, () -> {
            if (!elapsed(12)) return false;
            Minecraft mc = Minecraft.getInstance();
            require(InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_W), "Hosted physical W was not held");
            assertNoMovement(mc);
            CiX11Input.release(GLFW.GLFW_KEY_W); holdingW = false;
            return true;
        });
        step(label + "-released", () -> {}, () -> elapsed(6));
    }

    private static void assertNoMovement(Minecraft mc) {
        require(mc.player != null && mc.screen != null, "Movement probe lost its optional screen");
        var input = mc.player.input;
        require(!input.up && !input.down && !input.left && !input.right && !input.jumping
                        && input.forwardImpulse == 0 && input.leftImpulse == 0,
                "Gameplay input became active on an unsupported/text screen");
        require(Math.abs(mc.player.getX() - startX) < 0.04 && Math.abs(mc.player.getZ() - startZ) < 0.04,
                "Player moved while an optional screen owned input");
    }

    private static void click(Screen screen, double x, double y, int button) {
        var press = new ScreenEvent.MouseButtonPressed.Pre(screen, x, y, button);
        NeoForge.EVENT_BUS.post(press);
        require(!press.isCanceled(), "Inventory Flow consumed a native optional-screen control");
        require(screen.mouseClicked(x, y, button), "Actual optional screen did not accept the native control");
        var release = new ScreenEvent.MouseButtonReleased.Pre(screen, x, y, button);
        NeoForge.EVENT_BUS.post(release);
        require(!release.isCanceled(), "Inventory Flow consumed a native optional-screen release");
        screen.mouseReleased(x, y, button);
    }

    private static double[] boxCenter(Screen screen, String method, Object... args) throws Exception {
        Object box = args.length == 0 ? screen.getClass().getMethod(method).invoke(screen)
                : screen.getClass().getMethod(method, int.class).invoke(screen, args[0]);
        int x = (Integer) box.getClass().getMethod("x").invoke(box);
        int y = (Integer) box.getClass().getMethod("y").invoke(box);
        int w = (Integer) box.getClass().getMethod("width").invoke(box);
        int h = (Integer) box.getClass().getMethod("height").invoke(box);
        require(w > 0 && h > 0, "Native optional-screen control has no visible bounds: " + method);
        return new double[]{x + w / 2.0, y + h / 2.0};
    }

    private static int storageFirstSlot() throws Exception {
        return (Integer) container().getMenu().getClass().getMethod("firstSlot").invoke(container().getMenu());
    }

    private static void openAccessories(String variantName) throws Exception {
        ServerPlayer player = serverPlayer();
        Class<?> variant = Class.forName("io.wispforest.accessories.menu.AccessoriesMenuVariant");
        Object choice = variant.getField(variantName).get(null);
        Class.forName("io.wispforest.accessories.Accessories")
                .getMethod("openAccessoriesMenu", Player.class, variant, LivingEntity.class)
                .invoke(null, player, choice, null);
    }

    @SuppressWarnings("unchecked")
    private static Set<String> favorites(ServerPlayer p) throws Exception {
        Object state = Class.forName("dev.anya.storage.Profiles").getMethod("of", ServerPlayer.class).invoke(null, p);
        return (Set<String>) state.getClass().getField("favorites").get(state);
    }

    private static Container storageContainer(ServerPlayer p) {
        Object entity = p.serverLevel().getBlockEntity(storagePos);
        require(entity != null && entity.getClass().getName().equals("dev.anya.storage.StorageEntity") && entity instanceof Container,
                "The owned Storage fixture block entity is unavailable");
        return (Container) entity;
    }

    private static List<ItemStack> serverItems(ServerPlayer p) {
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) items.add(p.getInventory().getItem(i).copy());
        Container cube = storageContainer(p);
        for (int i = 0; i < cube.getContainerSize(); i++) items.add(cube.getItem(i).copy());
        items.add(p.containerMenu.getCarried().copy());
        return List.copyOf(items);
    }

    private static ItemStack named(net.minecraft.world.item.Item item, int count, String name) {
        ItemStack stack = new ItemStack(item, count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static boolean sameItems(List<ItemStack> left, List<ItemStack> right) {
        if (left.size() != right.size()) return false;
        for (int i = 0; i < left.size(); i++) if (!ItemStack.matches(left.get(i), right.get(i))) return false;
        return true;
    }

    private static CompletableFuture<Void> server(Work work) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        require(server != null, "Optional fixture must use its disposable integrated server");
        return server.submit(() -> {
            try { work.run(); } catch (Exception e) { throw new IllegalStateException("Optional server fixture failed", e); }
        });
    }

    private static ServerPlayer serverPlayer() {
        var server = Minecraft.getInstance().getSingleplayerServer();
        ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(playerId);
        require(p != null, "The actual synthetic fixture player is not on the integrated server");
        return p;
    }

    private static boolean serverDone() {
        if (serverWork == null || !serverWork.isDone()) return false;
        serverWork.join();
        return true;
    }

    private static void exactVersion(String id, String expected) {
        require(expected.equals(VERSIONS.get(id)), "Expected exact " + id + " " + expected + ", got " + VERSIONS.get(id));
    }
    private static boolean elapsed(int count) { return ticks - stepTick >= count; }
    private static boolean isScreen(String name) { return name.equals(screenName(Minecraft.getInstance())); }
    private static String screenName(Minecraft mc) { return mc.screen == null ? "none" : mc.screen.getClass().getName(); }
    private static AbstractContainerScreen<?> container() {
        require(Minecraft.getInstance().screen instanceof AbstractContainerScreen<?>, "Expected an actual container screen");
        return (AbstractContainerScreen<?>) Minecraft.getInstance().screen;
    }
    private static void step(String name, Work start, Ready ready) { STEPS.add(new Step(name, start, ready)); }
    private static void verify(String name, Work work) { step(name, work, () -> true); }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }

    private static void screenshot(String name) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(evidence.resolve("compat-screenshots").resolve(name + ".png"));
        }
        event("screenshot", Map.of("file", "compat-screenshots/" + name + ".png", "screen", screenName(mc),
                "claim", "Actual optional-mod screen with Inventory Flow safely disabled"));
    }

    private static void renderLabel(ScreenEvent.Render.Post event) {
        if (finished || !initialized || overlayStarted) return;
        var mc = Minecraft.getInstance();
        String label = "Hosted compatibility probe: native screen / Inventory Flow safe fallback";
        event.getGuiGraphics().fill(0, 0, event.getScreen().width, 13, 0xE0181525);
        event.getGuiGraphics().drawString(mc.font, mc.font.plainSubstrByWidth(label, event.getScreen().width - 8), 4, 3, 0xFFEAD7FF, false);
    }

    private static void event(String kind, Map<String, ?> detail) throws Exception {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("event", kind); row.put("tick", ticks); row.putAll(detail);
        Files.writeString(evidence.resolve("compat-events.jsonl"), JSON_LINE.toJson(row) + "\n",
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private static void finish(Minecraft mc, Throwable failure) {
        if (finished) return;
        finished = true;
        String inputCleanupFailure = null;
        try {
            if (inputReady) CiX11Input.releaseAll();
        } catch (Throwable cleanupFailure) {
            inputCleanupFailure = cleanupFailure.toString();
        }
        try {
            holdingW = false;
            MovementController.releaseAll();
            if (evidence != null) {
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("status", failure == null ? "passed_safe_fallback" : "failed");
                result.put("scope", "Actual optional screens; safe refusal and named native controls only");
                result.put("custom_screen_fallback_status", customScreensPassed ? "passed" : "failed");
                result.put("full_pack_parity", false);
                result.put("ready_to_remove_old_mods", false);
                result.put("server", "Disposable integrated NeoForge server with exact Accessories/owo/Anya Storage");
                result.put("dedicated_server_without_inventory_flow", "Separate main hosted scenario; not claimed by this fixture");
                result.put("versions", VERSIONS);
                result.put("checks", CHECKS);
                result.put("server_item_snapshots_equal", initialServerItems != null && finalServerItems != null && sameItems(initialServerItems, finalServerItems));
                if (initialServerData != null) {
                    Map<String, Object> snapshots = new LinkedHashMap<>();
                    snapshots.put("order", "Player inventory including equipment/offhand, then physical cube slots, then cursor");
                    snapshots.put("format", "Authoritative server ItemStack.saveOptional SNBT, including counts and components");
                    snapshots.put("before", initialServerData);
                    snapshots.put("after", finalServerData);
                    Files.writeString(evidence.resolve("compat-server-stacks.json"), JSON.toJson(snapshots) + "\n");
                    result.put("server_item_evidence", "compat-server-stacks.json");
                }
                result.put("input_method", "Real server-opened screens; NeoForge/native screen mouse dispatch; physical hosted W via xdotool XTEST");
                if (inputCleanupFailure != null) result.put("input_cleanup_error", inputCleanupFailure);
                result.put("overlay_probe", overlayStarted ? OverlayCiProbe.summary()
                        : Map.of("status", "not_run", "scope", "Separate focused EMI/JEI scenario"));
                result.put("limitations", List.of("No Inventory Flow transfers or sorting are supported on these custom screens",
                        "No full Unyielding instance or Accessories Compatibility Layer is loaded; overlay evidence is reported separately",
                        "Storage physical cube, search, favorites, wheel and drawer are exercised; tablet and other proprietary views are unverified",
                        "Artifact version matches the uploaded profile log; installed-file hash was not supplied"));
                result.put("commit", System.getProperty("inventoryflow.ci.commit", "unknown"));
                if (failure != null) {
                    result.put("error", failure.toString());
                    result.put("failed_stage", overlayStarted ? "overlay-probe" : index < STEPS.size() ? STEPS.get(index).name() : "startup");
                    result.put("screen", screenName(mc));
                    try {
                        screenshot("failure-observed-frame");
                        result.put("failure_screenshot", "compat-screenshots/failure-observed-frame.png");
                    } catch (Throwable captureFailure) {
                        result.put("failure_screenshot_error", captureFailure.toString());
                    }
                    failure.printStackTrace();
                }
                Files.writeString(evidence.resolve("compat-result.json"), JSON.toJson(result) + "\n");
            } else if (failure != null) failure.printStackTrace();
        } catch (Throwable reportingFailure) {
            reportingFailure.printStackTrace();
        } finally {
            mc.stop();
        }
    }
}
