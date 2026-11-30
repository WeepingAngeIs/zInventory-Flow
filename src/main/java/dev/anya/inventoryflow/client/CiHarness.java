package dev.anya.inventoryflow.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.anya.inventoryflow.config.FlowConfig;
import dev.anya.inventoryflow.mixin.ContainerScreenAccess;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.fml.ModList;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeX11;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/**
 * Disposable hosted integration fixture. This class and its nested classes must be excluded from
 * the test JAR delivered to users. It uses real server-created items and real vanilla click packets.
 * Gesture dispatch is programmatic; movement/focus checks use X11 keyboard input in the CI display.
 */
public final class CiHarness {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final boolean SETTINGS_ONLY = Boolean.getBoolean("inventoryflow.ci.settingsOnly");
    private static final Path EVIDENCE_ROOT = Path.of(System.getProperty("inventoryflow.ci.output", "../evidence")).toAbsolutePath();
    private static final Path OUTPUT = SETTINGS_ONLY ? EVIDENCE_ROOT.resolve("settings-visual") : EVIDENCE_ROOT;
    private static final Deque<Stage> STAGES = new ArrayDeque<>();
    private static final List<Map<String, Object>> CHECKS = new ArrayList<>();
    private static final Map<String, Object> SNAPSHOTS = new LinkedHashMap<>();
    private static final List<String> SCREENSHOTS = new ArrayList<>();
    private static final Map<String, Object> SCREENSHOT_METADATA = new LinkedHashMap<>();
    private static final List<Map<String, Object>> BOOTSTRAP_EVENTS = new ArrayList<>();
    private static boolean initialized;
    private static boolean finished;
    private static boolean entered;
    private static int totalTicks;
    private static int stageTicks;
    private static List<ItemStack> baseline;
    private static List<ItemStack> heldBaseline;
    private static List<ItemStack> anvilBaseline;
    private static Slot heldSource;
    private static Slot gatherSource;
    private static int heldCount;
    private static Vec3 position;
    private static InputConstants.Key originalSortKey;
    private static boolean divergenceObserved;
    private static String divergenceStopStatus;

    private CiHarness() {}

    /** Invoked once per ClientTickEvent.Post, only through the explicit hosted CI property. */
    public static void tick() {
        if (finished || !Boolean.getBoolean("inventoryflow.ci")) return;
        try {
            require("true".equals(System.getenv("GITHUB_ACTIONS")), "CI fixture may run only in GitHub Actions");
            if (!initialized) {
                Files.createDirectories(OUTPUT);
                initialize();
                initialized = true;
            }
            if (++totalTicks > 16_000) throw new IllegalStateException("Overall CI fixture tick limit exceeded");
            Stage stage = STAGES.peekFirst();
            if (stage == null) {
                finish(true, null);
                return;
            }
            if (!entered) {
                stageTicks = 0;
                stage.enter().run();
                entered = true;
                writeProgress(stage.name());
            }
            stageTicks++;
            if (stageTicks % 200 == 0) writeProgress(stage.name());
            if (MC.screen instanceof DisconnectedScreen && !stage.name().equals("title-ready")) {
                throw new IllegalStateException("Dedicated fixture disconnected during " + stage.name() + ": "
                        + MC.screen.getNarrationMessage().getString());
            }
            if (stageTicks > stage.timeoutTicks()) {
                throw new IllegalStateException("Timed out in " + stage.name() + "; runtime: " + runtime().executor().lastStatus());
            }
            if (stageTicks >= stage.settleTicks() && stage.ready().getAsBoolean()) {
                stage.verify().run();
                CHECKS.add(Map.of("name", stage.name(), "passed", true, "ticks", stageTicks));
                STAGES.removeFirst();
                entered = false;
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            finish(false, failure);
        }
    }

    private static void initialize() {
        step("title-ready", () -> {}, CiHarness::titleReady,
                () -> {}, 10, 2400);
        if (SETTINGS_ONLY) {
            step("settings-only-no-world", () -> {
                MC.options.pauseOnLostFocus = false;
                focusWindow();
            }, () -> MC.screen instanceof TitleScreen && MC.getOverlay() == null, CiHarness::requireNoWorld, 10, 200);
            settingsStages();
            step("settings-only-scope-confirmed", () -> {}, () -> true, () -> {
                requireNoWorld();
                require(SNAPSHOTS.isEmpty(), "Settings-only run must not create inventory evidence");
            }, 10, 100);
            return;
        }
        step("join-unmodified-dedicated-server", () -> {
            MC.options.pauseOnLostFocus = false;
            focusWindow();
            String address = System.getProperty("inventoryflow.ci.server", "127.0.0.1:25565");
            ConnectScreen.startConnecting(MC.screen, MC, ServerAddress.parseString(address),
                    new ServerData("Inventory Flow isolated vanilla fixture", address, ServerData.Type.OTHER), false, null);
        }, () -> MC.player != null && MC.level != null && MC.getConnection() != null && MC.screen == null, () -> {
            require(MC.getSingleplayerServer() == null, "Must use a real separate dedicated server");
            require("InventoryFlowCI".equals(MC.player.getGameProfile().getName()), "Unexpected account in CI fixture");
            require(!ModList.get().isLoaded("mousetweaks") && !ModList.get().isLoaded("invmove"),
                    "The original controllers must be absent from the replacement fixture");
        }, 30, 2400);

        step("server-created-component-fixtures", () -> {
            commands(
                    "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "time set day",
                    "fill -12 63 -12 12 63 12 minecraft:stone", "tp @s 0.5 64 0.5 0 0",
                    "gamemode survival @s", "clear @s",
                    "item replace entity @s hotbar.0 with minecraft:stick[minecraft:custom_name='\"Hotbar sentinel\"'] 1",
                    "item replace entity @s inventory.0 with minecraft:stone 20",
                    "item replace entity @s inventory.1 with minecraft:apple 17",
                    "item replace entity @s inventory.2 with minecraft:dirt 5",
                    "item replace entity @s inventory.3 with minecraft:apple 51",
                    "item replace entity @s inventory.4 with minecraft:apple[minecraft:custom_name='\"Named apple\"'] 7",
                    "item replace entity @s inventory.5 with minecraft:diamond_pickaxe[minecraft:damage=123,minecraft:enchantments={levels:{\"minecraft:unbreaking\":2}}] 1",
                    "item replace entity @s armor.head with minecraft:iron_helmet[minecraft:damage=33] 1",
                    "item replace entity @s weapon.offhand with minecraft:shield[minecraft:damage=19] 1");
        }, () -> MC.player.getInventory().getItem(9).is(Items.STONE)
                && MC.player.getInventory().getItem(12).getCount() == 51
                && MC.player.getInventory().getItem(14).getDamageValue() == 123,
                () -> require(MC.player.getInventory().getItem(13).get(DataComponents.CUSTOM_NAME) != null,
                        "Server fixture must include distinct item components"), 60, 800);

        step("inventory-before-sort", () -> MC.setScreen(new InventoryScreen(MC.player)),
                () -> MC.screen instanceof InventoryScreen, () -> {
                    baseline = capture();
                    snapshot("before-sort");
                    serverSnapshot("before-sort");
                    screenshot("inventory-before-sort.png");
                }, 15, 200);
        step("middle-click-player-sort", () -> {
            AbstractContainerScreen<?> screen = container();
            Slot slot = mainSlot(Items.STONE, -1);
            ContainerScreenAccess access = (ContainerScreenAccess) screen;
            ScreenEvent.MouseButtonPressed.Pre event = new ScreenEvent.MouseButtonPressed.Pre(screen,
                    access.flow$leftPos() + slot.x + 8, access.flow$topPos() + slot.y + 8, GLFW.GLFW_MOUSE_BUTTON_MIDDLE);
            NeoForge.EVENT_BUS.post(event);
            require(event.isCanceled(), "Bound middle click must be consumed on a supported ordinary slot");
        }, CiHarness::idle, () -> {
            require(MC.player.containerMenu.getCarried().isEmpty(), "Sorting must finish with empty cursor");
            requireConserved(baseline, capture(), "Player-region sort");
            for (int slot = 0; slot < 46; slot++) {
                if (slot < 9 || slot > 35) require(ItemStack.matches(baseline.get(slot), MC.player.containerMenu.getSlot(slot).getItem()),
                        "Sort changed protected/crafting/equipment/hotbar slot " + slot);
            }
            require(mainSlot(Items.APPLE, 64) != null && mainSlot(Items.APPLE, 4) != null,
                    "Plain apples should consolidate to 64 and 4");
            require(MC.player.containerMenu.getSlot(9).getItem().is(Items.APPLE), "Sorted main region should begin with apples");
            snapshot("after-sort");
            serverSnapshot("after-sort");
            screenshot("inventory-after-sort.png");
        }, 15, 1400);

        step("pickup-real-cursor-stack", () -> {
            heldSource = mainSlot(Items.STONE, -1);
            require(runtime().beginDrag(container(), heldSource, 0, false), "LMB pickup not accepted");
            runtime().endDrag();
        }, () -> idle() && !MC.player.containerMenu.getCarried().isEmpty(),
                () -> heldBaseline = capture(), 10, 500);
        step("held-cursor-sort-refusal", () -> runtime().sortAt(container(), mainSlot(Items.DIRT, -1)),
                CiHarness::idle, () -> requireSame(heldBaseline, capture(), "Sort with a held cursor must do nothing"), 15, 300);
        step("restore-held-cursor", CiHarness::restoreCursor,
                () -> idle() && MC.player.containerMenu.getCarried().isEmpty(),
                () -> requireConserved(baseline, capture(), "Held-cursor refusal/restore"), 10, 500);

        step("server-created-chest-fixture", () -> commands(
                "setblock 2 64 0 minecraft:chest",
                "item replace block 2 64 0 container.0 with minecraft:stone 11",
                "item replace block 2 64 0 container.1 with minecraft:apple 5",
                "item replace block 2 64 0 container.2 with minecraft:dirt 13"),
                () -> MC.level.getBlockState(new BlockPos(2, 64, 0)).is(Blocks.CHEST), () -> {}, 30, 500);
        step("open-real-chest", CiHarness::openChest,
                () -> MC.player.containerMenu instanceof ChestMenu && MC.screen instanceof AbstractContainerScreen<?>, () -> {
                    require(MC.player.containerMenu.getSlot(0).getItem().getCount() == 11, "Server chest fixture not received");
                    baseline = capture();
                    serverSnapshot("before-scroll");
                    snapshot("before-scroll");
                }, 20, 500);
        step("wheel-push-one-with-real-latency", () -> require(runtime().scrollAt(container(), MC.player.containerMenu.getSlot(0), -1),
                "Wheel push not accepted"), CiHarness::idle, () -> {
            require(MC.player.containerMenu.getSlot(0).getItem().getCount() == 10, "Wheel down must send exactly one");
            requireConserved(baseline, capture(), "Scroll push");
        }, 10, 500);
        step("wheel-pull-one-with-real-latency", () -> require(runtime().scrollAt(container(), MC.player.containerMenu.getSlot(0), 1),
                "Wheel pull not accepted"), CiHarness::idle, () -> {
            require(MC.player.containerMenu.getSlot(0).getItem().getCount() == 11, "Wheel up must retrieve exactly one");
            requireConserved(baseline, capture(), "Scroll pull");
            snapshot("after-scroll");
            serverSnapshot("after-scroll");
        }, 10, 500);
        step("bounded-chest-sort", () -> require(runtime().sortAt(container(), MC.player.containerMenu.getSlot(0)),
                "Chest sort not accepted"), CiHarness::idle, () -> {
            require(MC.player.containerMenu.getSlot(0).getItem().is(Items.APPLE), "Chest should begin with apple");
            require(MC.player.containerMenu.getSlot(1).getItem().is(Items.DIRT), "Chest should contain dirt second");
            require(MC.player.containerMenu.getSlot(2).getItem().is(Items.STONE), "Chest should contain stone third");
            for (int slot = 27; slot < 63; slot++) require(ItemStack.matches(baseline.get(slot), MC.player.containerMenu.getSlot(slot).getItem()),
                    "Chest sort changed player slot " + slot);
            requireConserved(baseline, capture(), "Bounded chest sort");
            screenshot("chest-after-sort.png");
            baseline = capture();
        }, 10, 900);

        step("drag-pickup-server-stack", () -> {
            heldSource = mainSlot(Items.STONE, -1);
            heldCount = heldSource.getItem().getCount();
            require(runtime().beginDrag(container(), heldSource, 0, false), "Drag pickup rejected");
            runtime().endDrag();
        }, () -> idle() && MC.player.containerMenu.getCarried().getCount() == heldCount, () -> {}, 10, 500);
        step("right-drag-three-slots", () -> {
            require(runtime().beginDrag(container(), MC.player.containerMenu.getSlot(3), 1, false), "Right drag rejected");
            runtime().dragOver(container(), MC.player.containerMenu.getSlot(4));
            runtime().dragOver(container(), MC.player.containerMenu.getSlot(5));
            runtime().endDrag();
        }, CiHarness::idle, () -> {
            for (int slot = 3; slot <= 5; slot++) require(MC.player.containerMenu.getSlot(slot).getItem().is(Items.STONE)
                    && MC.player.containerMenu.getSlot(slot).getItem().getCount() == 1, "Right drag must place one in visited slot " + slot);
            require(MC.player.containerMenu.getCarried().getCount() == heldCount - 3, "Right drag cursor amount incorrect");
            requireConserved(baseline, capture(), "Right drag");
        }, 15, 700);
        step("right-drag-restore-cursor", CiHarness::restoreCursor,
                () -> idle() && MC.player.containerMenu.getCarried().isEmpty(), () -> {
                    requireConserved(baseline, capture(), "Right drag with cursor restored");
                    snapshot("after-drag");
                    serverSnapshot("after-drag");
                    screenshot("chest-after-drag.png");
                    baseline = capture();
                }, 10, 500);

        step("gather-pickup-partial-stack", () -> {
            heldSource = mainSlot(Items.APPLE, 4);
            gatherSource = mainSlot(Items.APPLE, 64);
            require(runtime().beginDrag(container(), heldSource, 0, false), "Gather pickup rejected");
            runtime().endDrag();
        }, () -> idle() && MC.player.containerMenu.getCarried().getCount() == 4, () -> {}, 10, 500);
        step("left-drag-partial-gather", () -> {
            require(runtime().beginDrag(container(), heldSource, 0, false), "Held left drag rejected");
            runtime().dragOver(container(), gatherSource);
            runtime().endDrag();
        }, CiHarness::idle, () -> {
            require(MC.player.containerMenu.getCarried().getCount() == 64, "Gather should fill held exact-variant stack");
            require(gatherSource.getItem().getCount() == 4, "Gather should leave remainder in its source");
            requireConserved(baseline, capture(), "Partial gather with bounded temporary space");
        }, 15, 700);
        step("gather-restore-cursor", CiHarness::restoreCursor,
                () -> idle() && MC.player.containerMenu.getCarried().isEmpty(), () -> {
                    requireConserved(baseline, capture(), "Gather restored");
                    snapshot("after-gather");
                    serverSnapshot("after-gather");
                    baseline = capture();
                }, 10, 500);

        step("outside-click-interrupts-confirmed-pickup", () -> {
            // Gathering left the partial apple stack before its full sibling. Re-sort only the
            // player region so there is a real, nontrivial plan to interrupt after one reply.
            heldSource = mainSlot(Items.APPLE, 64);
            require(runtime().sortAt(container(), mainSlot(Items.APPLE, 4)), "Outside-click fixture needs an active sort");
        }, () -> !idle() && runtime().executor().completedClicks() > 0
                && !MC.player.containerMenu.getCarried().isEmpty(), () -> {
            requireConserved(baseline, capture(), "Confirmed pickup before competing outside click");
            heldBaseline = capture();
            ScreenEvent.MouseButtonPressed.Pre press = new ScreenEvent.MouseButtonPressed.Pre(container(), -10, -10, 0);
            NeoForge.EVENT_BUS.post(press);
            require(press.isCanceled(), "Busy outside click must be consumed before vanilla can drop the cursor");
            require(idle() && runtime().executor().lastStatus().startsWith("Stopped:"),
                    "Busy outside click must cancel remaining automation");
            requireSame(heldBaseline, capture(), "Outside-click guard must not predict a drop or alter the cursor");
            ScreenEvent.MouseButtonReleased.Pre release = new ScreenEvent.MouseButtonReleased.Pre(container(), -10, -10, 0);
            NeoForge.EVENT_BUS.post(release);
            require(release.isCanceled(), "The blocked press must also consume its matching release");
        }, 2, 500);
        step("outside-click-preserves-cursor-and-totals", () -> {}, CiHarness::idle, () -> {
            // Waiting beyond the proxy round-trip also catches a mistakenly sent drop packet.
            requireSame(heldBaseline, capture(), "Outside-click cancellation sent a late drop or other mutation");
            requireConserved(baseline, capture(), "Outside-click cancellation including held cursor");
        }, 25, 300);
        step("outside-click-cursor-restored", CiHarness::restoreCursor,
                () -> idle() && MC.player.containerMenu.getCarried().isEmpty(),
                () -> requireSame(baseline, capture(), "Manual cursor return must restore the interrupted prefix"), 10, 500);

        step("server-divergence-cancels-automation", () -> {
            require(runtime().sortAt(container(), MC.player.containerMenu.getSlot(0)), "Divergence test needs an active sort");
            command("item replace block 2 64 0 container.26 with minecraft:gold_ingot 3");
        }, () -> idle() && MC.player.containerMenu.getSlot(26).getItem().is(Items.GOLD_INGOT), () -> {
            String status = runtime().executor().lastStatus();
            require(status != null && status.startsWith("Stopped:"), "Authoritative divergence must cancel, not report success: " + status);
            divergenceStopStatus = status;
            require(MC.player.containerMenu.getSlot(26).getItem().getCount() == 3, "Authoritative mutation not received");
            List<ItemStack> expected = new ArrayList<>(baseline);
            // The extra stack came from an operator command on the server, not from client item writes.
            expected.add(MC.player.containerMenu.getSlot(26).getItem().copy());
            requireConserved(expected, capture(), "Server divergence, including exactly the authoritative injected stack");
            divergenceObserved = true;
            snapshot("after-cancel");
            serverSnapshot("after-cancel");
        }, 25, 700);
        step("server-close-resolves-held-cursor", () -> MC.player.closeContainer(),
                () -> MC.player.containerMenu == MC.player.inventoryMenu && MC.player.containerMenu.getCarried().isEmpty(), () -> {}, 25, 700);

        step("unknown-container-is-disabled", () -> MC.setScreen(new UnknownInventoryScreen()), () -> true, () -> {
            AbstractContainerScreen<?> unknown = container();
            Slot slot = mainSlot(Items.APPLE, -1);
            require(!FlowConfig.get().itemsEnabledFor(unknown), "Unknown subclasses must not inherit item permission");
            require(!runtime().sortAt(unknown, slot), "Unknown sort must be declined");
            require(!runtime().scrollAt(unknown, slot, 1), "Unknown wheel must be declined");
            require(!runtime().beginDrag(unknown, slot, 0, false), "Unknown drag must be declined");
            require(!runtime().executor().isBusy(), "Unknown screen unexpectedly started an action");
            screenshot("unknown-container-disabled.png");
        }, 10, 300);

        step("screen-change-cancellation-start", () -> {
            MC.setScreen(new InventoryScreen(MC.player));
            baseline = capture();
            require(runtime().sortAt(container(), mainSlot(Items.APPLE, -1)), "Screen-change fixture sort rejected");
        }, () -> !idle() && !MC.player.containerMenu.getCarried().isEmpty(), () -> {
            // Observe a real server-confirmed pickup before interrupting the remaining plan.
            requireConserved(baseline, capture(), "Prefix before screen-change interruption");
            MC.setScreen(new TextFixtureScreen());
        }, 2, 500);
        step("screen-change-cancellation-confirmed", () -> {}, CiHarness::idle, () -> {
            require(runtime().executor().lastStatus().startsWith("Stopped:"), "Screen change did not cancel outstanding work");
            requireConserved(baseline, capture(), "Screen-change cancellation including held cursor");
            MC.player.closeContainer();
        }, 10, 300);
        step("screen-change-cursor-returned-by-server", () -> {},
                () -> MC.player.containerMenu.getCarried().isEmpty(), () -> {}, 20, 500);

        step("physical-inventory-movement-start", () -> {
            FlowConfig.get().movementEnabled = true;
            MC.setScreen(new InventoryScreen(MC.player));
            focusWindow();
        }, () -> MC.isWindowActive(), () -> {
            position = MC.player.position();
            physicalKey("w", true);
        }, 15, 200);
        step("physical-inventory-movement-confirmed", () -> {}, () -> true, () -> {
            require(horizontalDistance(position, MC.player.position()) > 0.4, "Physical W must move player with inventory open");
            require(!MC.options.keyAttack.isDown() && !MC.options.keyUse.isDown() && !MC.options.keyDrop.isDown(),
                    "Inventory movement must suppress attack/use/drop");
            screenshot("physical-inventory-movement.png");
        }, 30, 200);
        step("chat-typing-suppresses-movement", () -> MC.setScreen(new ChatScreen("typing wasd should stay text")),
                () -> true, () -> {
                    require(TextFocusGuard.blocks(MC.screen), "Focused chat textbox must block movement");
                    require(!MC.player.input.up && MC.player.input.forwardImpulse == 0, "Held W leaked into chat movement");
                    position = MC.player.position();
                }, 10, 200);
        step("chat-position-stays-still", () -> {}, () -> true, () -> {
            require(horizontalDistance(position, MC.player.position()) < 0.08, "Player drifted while typing");
            screenshot("chat-typing-stopped.png");
            physicalKey("w", false);
        }, 20, 200);
        step("server-created-anvil-fixture", () -> {
            anvilBaseline = capture();
            command("setblock 2 64 2 minecraft:anvil");
        }, () -> MC.level.getBlockState(new BlockPos(2, 64, 2)).is(Blocks.ANVIL), () -> {}, 25, 500);
        step("open-real-anvil-rename-screen", () -> {
            MC.setScreen(null);
            MC.gameMode.useItemOn(MC.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(new Vec3(2.5, 64.5, 2.5), Direction.UP, new BlockPos(2, 64, 2), false));
        }, () -> MC.screen instanceof AnvilScreen, () -> {
            Slot source = mainSlot(Items.APPLE, -1);
            // Ordinary manual-click equivalent: the server owns this stack and validates both
            // clicks. Inventory Flow itself stays disabled on this unsupported workstation.
            MC.gameMode.handleInventoryMouseClick(MC.player.containerMenu.containerId, source.index, 0, ClickType.PICKUP, MC.player);
            MC.gameMode.handleInventoryMouseClick(MC.player.containerMenu.containerId, 0, 0, ClickType.PICKUP, MC.player);
        }, 20, 500);
        step("focus-real-anvil-name-field", () -> {},
                () -> MC.screen instanceof AnvilScreen && !MC.player.containerMenu.getSlot(0).getItem().isEmpty(), () -> {
                    EditBox field = renameField();
                    require(field.active && field.visible, "Actual anvil rename field must be enabled for the server item");
                    field.setValue("CI name ");
                    MC.screen.mouseClicked(field.getX() + 8, field.getY() + 8, 0);
                    require(field.isFocused(), "Actual anvil name field did not receive focus");
                    position = MC.player.position();
                    physicalKey("w", true);
                }, 25, 500);
        step("anvil-rename-typing-suppresses-movement", () -> {}, () -> true, () -> {
            require(TextFocusGuard.blocks(MC.screen), "Actual focused anvil rename field must block movement");
            require(!FlowConfig.get().movementEnabledFor(MC.screen), "Unsupported anvil movement must remain disabled");
            require(renameField().getValue().contains("w"), "Physical W must arrive as text in the actual rename field");
            require(!MC.player.input.up && MC.player.input.forwardImpulse == 0, "Rename typing leaked held movement");
            require(horizontalDistance(position, MC.player.position()) < 0.08, "Player moved while renaming");
            screenshot("anvil-rename-typing-stopped.png");
            physicalKey("w", false);
            MC.player.closeContainer(); // Never take the renamed output; vanilla returns its input.
        }, 20, 300);
        step("anvil-input-returned-unchanged", () -> {},
                () -> MC.player.containerMenu == MC.player.inventoryMenu && MC.player.containerMenu.getCarried().isEmpty(),
                () -> requireConserved(anvilBaseline, capture(), "Closing uncommitted rename must return original input components"),
                25, 500);
        step("recipe-search-suppresses-movement", () -> {
            InventoryScreen inventory = new InventoryScreen(MC.player);
            MC.setScreen(inventory);
            if (!inventory.getRecipeBookComponent().isVisible()) inventory.getRecipeBookComponent().toggleVisibility();
            physicalKey("w", true);
        }, () -> true, () -> {
            require(TextFocusGuard.blocks(MC.screen), "Open recipe search must block movement conservatively");
            require(!MC.player.input.up && MC.player.input.forwardImpulse == 0, "Recipe search leaked held movement");
            physicalKey("w", false);
            screenshot("recipe-search-stopped.png");
        }, 15, 200);
        step("custom-focused-text-control-denied", () -> MC.setScreen(new TextFixtureScreen()), () -> true, () -> {
            require(TextFocusGuard.blocks(MC.screen), "Focused custom text field must block movement");
            require(!FlowConfig.get().movementEnabledFor(MC.screen), "Unknown screen must stay disabled");
            MC.options.keyUp.setDown(true);
            MC.options.keyAttack.setDown(true);
            MovementController.releaseAll();
            require(!MC.options.keyUp.isDown() && !MC.player.input.up, "Screen change must clear movement mapping state");
        }, 10, 200);
        step("focus-loss-releases-input", () -> {
            InventoryScreen inventory = new InventoryScreen(MC.player);
            MC.setScreen(inventory);
            if (inventory.getRecipeBookComponent().isVisible()) inventory.getRecipeBookComponent().toggleVisibility();
            focusWindow();
            position = MC.player.position();
            physicalKey("w", true);
        }, () -> MC.isWindowActive(), () -> {
            require(!TextFocusGuard.blocks(MC.screen), "Focus-loss test must start in an unblocked inventory");
            require(MC.player.input.up && MC.player.input.forwardImpulse > 0,
                    "Focus-loss test must observe real held-W input before hiding the window");
            require(horizontalDistance(position, MC.player.position()) > 0.2,
                    "Focus-loss test must observe actual movement before hiding the window");
            GLFW.glfwHideWindow(MC.getWindow().getWindow());
        }, 20, 200);
        step("focus-loss-confirmed", () -> {}, () -> !MC.isWindowActive(), () -> {
            require(!MC.player.input.up && MC.player.input.forwardImpulse == 0, "Focus loss left movement held");
            require(!MC.options.keyAttack.isDown() && !MC.options.keyUse.isDown(), "Focus loss left gameplay held");
            physicalKey("w", false);
            GLFW.glfwShowWindow(MC.getWindow().getWindow());
            focusWindow();
            FlowConfig.get().movementEnabled = false;
        }, 10, 300);

        step("remap-sort-key", () -> {
            originalSortKey = FlowKeys.SORT.getKey();
            FlowKeys.SORT.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_R));
            KeyMapping.resetMapping();
        }, () -> true, () -> {
            require(FlowKeys.SORT.matches(GLFW.GLFW_KEY_R, 0), "Remapped sort key must recognize R");
            require(!FlowKeys.SORT.matchesMouse(GLFW.GLFW_MOUSE_BUTTON_MIDDLE), "Old middle binding must stop matching after remap");
            FlowKeys.SORT.setKey(originalSortKey);
            KeyMapping.resetMapping();
            require(FlowKeys.SORT.matchesMouse(GLFW.GLFW_MOUSE_BUTTON_MIDDLE), "Restored middle-click binding did not match");
        }, 5, 100);

        settingsStages();
        // Give the separate server-console observer time to commit its final snapshots.
        step("evidence-settled", () -> {}, () -> true, () -> {}, 30, 100);
    }

    /** Shared real-screen layout checks; the visual-only path never registers gameplay stages. */
    private static void settingsStages() {
        step("settings-normal-layout", () -> {
            GLFW.glfwSetWindowSize(MC.getWindow().getWindow(), 960, 640);
            MC.options.guiScale().set(2);
            MC.resizeDisplay();
            MC.setScreen(new FlowSettingsScreen(null));
        }, () -> MC.screen != null && MC.screen.width >= 450 && MC.screen.height >= 300, () -> {
            checkWidgetBounds();
            screenshot("settings-normal.png");
        }, 20, 300);
        step("settings-320x240-layout", () -> {
            GLFW.glfwSetWindowSize(MC.getWindow().getWindow(), 640, 480);
            MC.options.guiScale().set(2);
            MC.resizeDisplay();
        }, () -> MC.screen != null && MC.screen.width == 320 && MC.screen.height == 240, () -> {
            checkWidgetBounds();
            screenshot("settings-320x240.png");
            pressButton("Screens");
        }, 20, 300);
        step("settings-screen-controls-layout", () -> {}, () -> true, () -> {
            checkWidgetBounds();
            screenshot("settings-screens-320x240.png");
            pressButton("Examples");
        }, 10, 200);
        step("settings-examples-layout", () -> {}, () -> true, () -> {
            checkWidgetBounds();
            screenshot("settings-examples-320x240.png");
            if (!SETTINGS_ONLY) {
                require(divergenceObserved, "Divergence scenario was not observed");
                require(Files.exists(OUTPUT.resolve("server-provenance.json")), "Missing separate server provenance");
            }
        }, 10, 200);
    }

    private static void requireNoWorld() {
        require(MC.player == null && MC.level == null && MC.getConnection() == null && MC.getSingleplayerServer() == null,
                "Settings-only verification must not open a player session, world or server connection");
    }

    private static void step(String name, Runnable enter, BooleanSupplier ready, Runnable verify, int settle, int timeout) {
        STAGES.addLast(new Stage(name, enter, ready, verify, settle, timeout));
    }

    private static FlowRuntime runtime() {
        return FlowRuntime.get();
    }

    private static boolean titleReady() {
        if (MC.getOverlay() != null) return false;
        if (MC.screen instanceof AccessibilityOnboardingScreen) {
            String label = Component.translatable("gui.continue").getString();
            for (var child : MC.screen.children()) {
                if (child instanceof Button button && button.active && button.visible
                        && button.getMessage().getString().equals(label)) {
                    BOOTSTRAP_EVENTS.add(Map.of("screen", MC.screen.getClass().getName(),
                            "action", "Continue using vanilla onboarding button", "ticks", totalTicks));
                    button.onPress();
                    return false;
                }
            }
        }
        return MC.screen instanceof TitleScreen;
    }

    private static EditBox renameField() {
        require(MC.screen instanceof AnvilScreen, "Expected the server-opened vanilla anvil screen");
        for (var child : MC.screen.children()) if (child instanceof EditBox field) return field;
        throw new IllegalStateException("Vanilla anvil did not expose its rename EditBox");
    }

    private static boolean idle() {
        return !runtime().executor().isBusy();
    }

    private static AbstractContainerScreen<?> container() {
        require(MC.screen instanceof AbstractContainerScreen<?>, "Expected a live server container screen");
        return (AbstractContainerScreen<?>) MC.screen;
    }

    private static Slot mainSlot(Item item, int count) {
        for (Slot slot : MC.player.containerMenu.slots) {
            if (slot.container == MC.player.getInventory() && slot.getContainerSlot() >= 9 && slot.getContainerSlot() <= 35
                    && slot.getItem().is(item) && slot.getItem().get(DataComponents.CUSTOM_NAME) == null
                    && (count < 0 || slot.getItem().getCount() == count)) return slot;
        }
        throw new IllegalStateException("Missing ordinary main-inventory fixture " + BuiltInRegistries.ITEM.getKey(item) + " x" + count);
    }

    private static void restoreCursor() {
        require(runtime().beginDrag(container(), heldSource, 0, false), "Cursor return was not accepted");
        runtime().endDrag();
    }

    private static void openChest() {
        MC.setScreen(null);
        MC.gameMode.useItemOn(MC.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(2.5, 64.5, 0.5), Direction.UP, new BlockPos(2, 64, 0), false));
    }

    private static void commands(String... commands) {
        for (String command : commands) command(command);
    }

    private static void command(String command) {
        require(MC.getConnection() != null, "Missing server connection");
        MC.getConnection().sendCommand(command);
    }

    private static List<ItemStack> capture() {
        List<ItemStack> snapshot = new ArrayList<>();
        for (Slot slot : MC.player.containerMenu.slots) snapshot.add(slot.getItem().copy());
        snapshot.add(MC.player.containerMenu.getCarried().copy());
        return List.copyOf(snapshot);
    }

    private static void requireSame(List<ItemStack> expected, List<ItemStack> actual, String message) {
        require(expected.size() == actual.size(), message + " (region changed)");
        for (int i = 0; i < expected.size(); i++) require(ItemStack.matches(expected.get(i), actual.get(i)), message + " at " + i);
    }

    private static void requireConserved(List<ItemStack> before, List<ItemStack> after, String message) {
        List<ItemStack> identities = new ArrayList<>();
        for (ItemStack stack : before) if (!stack.isEmpty()
                && identities.stream().noneMatch(existing -> ItemStack.isSameItemSameComponents(existing, stack))) identities.add(stack);
        for (ItemStack stack : after) if (!stack.isEmpty()
                && identities.stream().noneMatch(existing -> ItemStack.isSameItemSameComponents(existing, stack))) identities.add(stack);
        for (ItemStack identity : identities) {
            int expected = before.stream().filter(stack -> ItemStack.isSameItemSameComponents(identity, stack)).mapToInt(ItemStack::getCount).sum();
            int actual = after.stream().filter(stack -> ItemStack.isSameItemSameComponents(identity, stack)).mapToInt(ItemStack::getCount).sum();
            require(expected == actual, message + " changed " + identity.getHoverName().getString() + " / components "
                    + identity.getComponentsPatch() + " from " + expected + " to " + actual);
        }
    }

    private static void snapshot(String label) {
        List<Map<String, Object>> items = new ArrayList<>();
        List<ItemStack> stacks = capture();
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("slot", i == stacks.size() - 1 ? "cursor" : i);
            value.put("item", stack.isEmpty() ? "minecraft:air" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            value.put("count", stack.getCount());
            value.put("components", stack.getComponentsPatch().toString());
            if (!stack.isEmpty()) value.put("nbt", stack.save(MC.level.registryAccess()).toString());
            items.add(value);
        }
        SNAPSHOTS.put(label, Map.of("menu", MC.player.containerMenu.getClass().getName(),
                "container_id", MC.player.containerMenu.containerId, "state_id", MC.player.containerMenu.getStateId(), "slots", items));
    }

    private static void serverSnapshot(String tag) {
        try {
            Files.writeString(OUTPUT.resolve("server-console-requests.jsonl"), "{\"tag\":\"" + tag + "\"}\n",
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
    }

    private static void screenshot(String name) {
        try (NativeImage image = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
            image.writeToFile(OUTPUT.resolve(name));
            SCREENSHOTS.add(name);
            SCREENSHOT_METADATA.put(name, Map.of("screen_class", MC.screen == null ? "none" : MC.screen.getClass().getName(),
                    "gui_width", MC.getWindow().getGuiScaledWidth(), "gui_height", MC.getWindow().getGuiScaledHeight(),
                    "pixel_width", image.getWidth(), "pixel_height", image.getHeight(),
                    "window_active", MC.isWindowActive(), "capture", "Original Minecraft main render target; no image processing"));
        } catch (IOException error) {
            throw new IllegalStateException("Could not capture " + name, error);
        }
    }

    private static void checkWidgetBounds() {
        List<AbstractWidget> widgets = MC.screen.children().stream().filter(AbstractWidget.class::isInstance)
                .map(AbstractWidget.class::cast).filter(widget -> widget.visible).toList();
        for (AbstractWidget widget : widgets) require(widget.getX() >= 0 && widget.getY() >= 0
                        && widget.getX() + widget.getWidth() <= MC.screen.width && widget.getY() + widget.getHeight() <= MC.screen.height,
                "Widget outside current viewport: " + widget.getMessage().getString());
        for (int i = 0; i < widgets.size(); i++) for (int j = i + 1; j < widgets.size(); j++) {
            AbstractWidget a = widgets.get(i), b = widgets.get(j);
            require(a.getX() + a.getWidth() <= b.getX() || b.getX() + b.getWidth() <= a.getX()
                            || a.getY() + a.getHeight() <= b.getY() || b.getY() + b.getHeight() <= a.getY(),
                    "Interactive controls overlap: " + a.getMessage().getString() + " / " + b.getMessage().getString());
        }
    }

    private static void pressButton(String text) {
        for (var child : MC.screen.children()) if (child instanceof AbstractWidget widget && widget.getMessage().getString().equals(text)) {
            MC.screen.mouseClicked(widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0, 0);
            return;
        }
        throw new IllegalStateException("Missing settings control " + text);
    }

    private static void focusWindow() {
        GLFW.glfwShowWindow(MC.getWindow().getWindow());
        GLFW.glfwFocusWindow(MC.getWindow().getWindow());
        xdotool("windowfocus", Long.toUnsignedString(GLFWNativeX11.glfwGetX11Window(MC.getWindow().getWindow())));
    }

    private static void physicalKey(String key, boolean down) {
        xdotool(down ? "keydown" : "keyup", key);
    }

    private static void xdotool(String... arguments) {
        try {
            List<String> command = new ArrayList<>(List.of("xdotool"));
            command.addAll(List.of(arguments));
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            if (!process.waitFor(4, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IllegalStateException("Hosted X11 input did not finish");
            }
            if (process.exitValue() != 0) throw new IllegalStateException("Hosted X11 input failed: "
                    + new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException | InterruptedException error) {
            throw new IllegalStateException("Hosted X11 input failed", error);
        }
    }

    private static double horizontalDistance(Vec3 first, Vec3 second) {
        return Math.hypot(first.x - second.x, first.z - second.z);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static void writeProgress(String phase) throws IOException {
        Files.writeString(OUTPUT.resolve("client-progress.json"), JSON.toJson(Map.of("phase", phase,
                "ticks", totalTicks, "stage_ticks", stageTicks, "completed", CHECKS.size(),
                "screen", MC.screen == null ? "none" : MC.screen.getClass().getName(),
                "screen_title", MC.screen == null ? "none" : MC.screen.getTitle().getString(),
                "window_active", MC.isWindowActive(), "overlay", MC.getOverlay() == null ? "none" : MC.getOverlay().getClass().getName()))
                + "\n", StandardCharsets.UTF_8);
        System.out.println("[InventoryFlow CI] " + phase);
    }

    private static void finish(boolean success, Throwable error) {
        if (finished) return;
        finished = true;
        try {
            if (!SETTINGS_ONLY && "true".equals(System.getenv("GITHUB_ACTIONS"))) {
                try { physicalKey("w", false); } catch (Throwable ignored) { /* Best-effort CI input cleanup. */ }
            }
            MovementController.releaseAll();
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("passed", success);
            result.put("scenario", SETTINGS_ONLY ? "settings-visual-only" : "vanilla-dedicated-client-only");
            result.put("commit", System.getenv().getOrDefault("GITHUB_SHA", "unknown"));
            String repository = System.getenv().getOrDefault("GITHUB_REPOSITORY", "unknown");
            String runId = System.getenv().getOrDefault("GITHUB_RUN_ID", "unknown");
            result.put("github_actions", Map.of("repository", repository, "run_id", runId,
                    "run_attempt", System.getenv().getOrDefault("GITHUB_RUN_ATTEMPT", "unknown"),
                    "run_url", System.getenv().getOrDefault("GITHUB_SERVER_URL", "https://github.com")
                            + "/" + repository + "/actions/runs/" + runId,
                    "commit", System.getenv().getOrDefault("GITHUB_SHA", "unknown")));
            result.put("minecraft", "1.21.1");
            result.put("neoforge", "21.1.249");
            result.put("full_pack_tested", false);
            result.put("loaded_client_mods", ModList.get().getMods().stream()
                    .map(mod -> Map.of("id", mod.getModId(), "version", mod.getVersion().toString())).toList());
            if (SETTINGS_ONLY) {
                result.put("ui_interaction", "Programmatic clicks in the actual FlowSettingsScreen and original render-target captures");
                result.put("gameplay_tests_performed", false);
                result.put("server_test_performed", false);
                result.put("physical_movement_test_performed", false);
                result.put("server", "None; no world or server connection opened in this run");
                result.put("artifact_directory", "settings-visual");
            } else {
                result.put("gesture_dispatch", "Programmatic production FlowRuntime calls and a real NeoForge middle-click event");
                result.put("movement_input", "Real X11 keyboard events in a disposable hosted display");
                result.put("server", "Separate official vanilla server, no Inventory Flow, 100ms minimum stream delay per direction");
            }
            result.put("checks", CHECKS);
            result.put("snapshots", SNAPSHOTS);
            if (divergenceStopStatus != null) result.put("divergence_stop_status", divergenceStopStatus);
            result.put("screenshots", SCREENSHOTS);
            result.put("screenshot_metadata", SCREENSHOT_METADATA);
            result.put("bootstrap_events", BOOTSTRAP_EVENTS);
            result.put("limitations", SETTINGS_ONLY
                    ? List.of("This run verifies only settings layout and original screenshots",
                            "No inventory, gameplay, physical movement or server tests were repeated",
                            "Earlier runtime evidence retains its original run and commit provenance",
                            "This settings-only run does not establish full-pack parity")
                    : List.of("No actual full Unyielding pack loaded in this fixture",
                            "Accessories and Anya Storage real screens require a separately scoped fixture",
                            "Programmatic item gestures do not establish physical mouse ergonomics parity",
                            "Synthetic server-created inventory only; no player world or instance was used"));
            if (error != null) {
                result.put("error", error.toString());
                result.put("phase", STAGES.isEmpty() ? "complete" : STAGES.peekFirst().name());
                try { screenshot("failure.png"); } catch (Throwable ignored) { }
            }
            Files.createDirectories(OUTPUT);
            Files.writeString(OUTPUT.resolve(SETTINGS_ONLY ? "settings-visual-results.json" : "client-results.json"),
                    JSON.toJson(result) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable reportingFailure) {
            reportingFailure.printStackTrace();
        } finally {
            MC.stop();
        }
    }

    private record Stage(String name, Runnable enter, BooleanSupplier ready, Runnable verify, int settleTicks, int timeoutTicks) {}

    private static final class UnknownInventoryScreen extends InventoryScreen {
        private UnknownInventoryScreen() { super(MC.player); }
    }

    private static final class TextFixtureScreen extends Screen {
        private TextFixtureScreen() { super(Component.literal("CI custom text guard")); }

        @Override
        protected void init() {
            EditBox field = new EditBox(font, width / 2 - 80, height / 2 - 10, 160, 20, Component.literal("Rename/search fixture"));
            field.setValue("typing wasd");
            addRenderableWidget(field);
            setFocused(field);
            field.setFocused(true);
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }
}
