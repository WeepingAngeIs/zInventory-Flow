package dev.anya.inventoryflow.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import dev.anya.inventoryflow.config.FlowConfig;
import dev.anya.inventoryflow.mixin.ContainerScreenAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Source-only, GitHub-hosted probe of the exact optional EMI/JEI pair. Exclude this class and its
 * nested classes from the playable JAR. Run after the optional Storage fixture's order-sensitive
 * before/after checks, because the final scenario deliberately sorts the fixture inventory.
 * Overlay hit-testing only reads bounds/APIs; all search and middle-click input is real X11 input.
 */
public final class OverlayCiProbe {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson JSON_LINE = new Gson();
    private static final List<Map<String, Object>> CHECKS = new ArrayList<>();
    private static final List<Map<String, Object>> CAPTURES = new ArrayList<>();
    private static final Map<String, String> VERSIONS = new LinkedHashMap<>();
    private static Path evidence;
    private static InventoryScreen screen;
    private static EditBox search;
    private static Object jeiRuntime;
    private static UUID fixturePlayer;
    private static CompletableFuture<ServerSnapshot> serverWork;
    private static ServerSnapshot before, after;
    private static int stage, ticks, stageTick, sortClicks;
    private static long sortOperation;
    private static boolean started, finished, holdingW, oldMovementEnabled;
    private static double startX, startZ;
    private static String scenario = "not-started";
    private static String searchBefore;
    private static String failureText;

    private OverlayCiProbe() {}

    public static void start(Path evidenceDirectory) throws Exception {
        require(!started, "Overlay probe can only start once");
        require("true".equals(System.getenv("GITHUB_ACTIONS"))
                        && "github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT")),
                "Overlay probe is restricted to free GitHub-hosted Actions");
        Minecraft mc = Minecraft.getInstance();
        Path workspace = Path.of(System.getenv("GITHUB_WORKSPACE")).toRealPath();
        require(mc.gameDirectory.toPath().toRealPath().equals(workspace.resolve("run-compat")),
                "Overlay probe refuses a non-CI runtime");
        evidence = evidenceDirectory.toAbsolutePath().normalize();
        require(evidence.startsWith(workspace) && Files.isRegularFile(evidence.resolve("overlay-fixture-provenance.json")),
                "Exact overlay fixture provenance is required");
        require(mc.player != null && mc.level != null && mc.getSingleplayerServer() != null,
                "Run the overlay probe after the disposable integrated world is active");
        require(mc.isWindowActive(), "Hosted window must be focused for real input");
        exactVersion("minecraft", "1.21.1");
        exactVersion("neoforge", "21.1.249");
        exactVersion("emi", "1.1.24+1.21.1+neoforge");
        exactVersion("jei", "19.56.0.441");
        exactVersion("mezz_config", "0.5.6");
        require(!OverlayGuard.oldMouseControllerPresent() && !ModList.get().isLoaded("invmove"),
                "Old inventory controllers must be absent");
        require(mc.options.keyUp.getKey().getType() == InputConstants.Type.KEYSYM
                        && mc.options.keyUp.getKey().getValue() == GLFW.GLFW_KEY_W,
                "This isolated physical-input probe requires its default W movement binding");
        require(FlowKeys.SORT.getKey().getType() == InputConstants.Type.MOUSE
                        && FlowKeys.SORT.getKey().getValue() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE,
                "The isolated probe requires the default middle-mouse sort binding");
        Files.createDirectories(evidence.resolve("overlay"));
        CiX11Input.focus();
        fixturePlayer = mc.player.getUUID();
        oldMovementEnabled = FlowConfig.get().movementEnabled;
        FlowConfig.get().movementEnabled = true;
        FlowConfig.get().movementScreens.add(InventoryScreen.class.getName());
        FlowConfig.get().disabledScreens.remove(InventoryScreen.class.getName());
        FlowConfig.get().dragEnabled = FlowConfig.get().scrollEnabled = FlowConfig.get().sortEnabled = true;
        FlowRuntime.get().cancel("hosted overlay probe setup");
        mc.player.closeContainer();
        require(mc.player.containerMenu.getCarried().isEmpty(), "Fixture cursor must be empty before overlay checks");
        screen = new InventoryScreen(mc.player);
        mc.setScreen(screen);
        if (screen.getRecipeBookComponent().isVisible()) screen.getRecipeBookComponent().toggleVisibility();
        NeoForge.EVENT_BUS.addListener(OverlayCiProbe::renderCaption);
        started = true;
        next("wait-for-real-overlays");
        writeResult("running");
    }

    /** Call once per client tick from the optional fixture. Throws after recording any failure. */
    public static boolean tick() {
        if (!started) throw new IllegalStateException("OverlayCiProbe.start must run first");
        if (finished) return true;
        try {
            Minecraft mc = Minecraft.getInstance();
            ticks++;
            require(mc.screen == screen && mc.player != null && mc.level != null, "Overlay probe lost its real inventory screen");
            require(mc.isWindowActive(), "Physical-input probe lost window focus");
            require(!screen.getRecipeBookComponent().isVisible(), "Vanilla recipe book must stay closed in the overlay scenario");
            if (ticks - stageTick > 900) throw new IllegalStateException("Overlay stage timed out: " + scenario);
            if (holdingW && stage == 4) assertStill(mc);

            switch (stage) {
                case 1 -> {
                    if (!elapsed(20) || !overlaysReady()) return false;
                    require(((List<?>) api("getIndexStacks")).size() > 0, "EMI index must contain real fixture ingredients");
                    api("setSearchText", new Class<?>[]{String.class}, ""); // Isolated probe setup; never hit-testing.
                    click(blankPoint(), GLFW.GLFW_MOUSE_BUTTON_LEFT);
                    next("overlay-hit-tests-and-ordinary-slot-clear");
                }
                case 2 -> {
                    if (!elapsed(8)) return false;
                    require(!(boolean) api("isSearchFocused"), "EMI search stayed focused after the real outside click");
                    require(!OverlayGuard.blocksMovement() && !TextFocusGuard.blocks(screen),
                            "Unfocused exact overlays must not fail-close every inventory control");
                    verifyOverlayPoints();
                    screenshot("01-emi-jei-visible-guards", "Exact EMI and JEI overlays present; control and panel hit tests passed");
                    click(center(search), GLFW.GLFW_MOUSE_BUTTON_LEFT);
                    next("physical-click-focuses-emi-search");
                }
                case 3 -> {
                    if (!elapsed(8)) return false;
                    require((boolean) api("isSearchFocused") && search.isFocused(), "Real click did not focus EMI's actual EditBox");
                    Object ingredients = call(jeiRuntime, "getIngredientListOverlay");
                    require((boolean) call(ingredients, "hasKeyboardFocus"), "JEI runtime did not report the focused overlay search");
                    require(OverlayGuard.blocksMovement() && TextFocusGuard.blocks(screen), "Focused overlay search did not block movement");
                    pass("actual-emi-search-focus-detected", Map.of("jei_overlay_class", ingredients.getClass().getName()));
                    searchBefore = search.getValue();
                    startX = mc.player.getX(); startZ = mc.player.getZ();
                    CiX11Input.press(GLFW.GLFW_KEY_W); holdingW = true;
                    next("physical-w-types-without-moving");
                }
                case 4 -> {
                    if (!elapsed(12)) return false;
                    require(InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_W), "Physical W did not remain held");
                    assertStill(mc);
                    require(search.getValue().length() > searchBefore.length()
                                    && search.getValue().toLowerCase(java.util.Locale.ROOT).contains("w"),
                            "Physical W did not type into the actual EMI search field");
                    pass("emi-typing-blocks-gameplay-input", Map.of("physical_w_held", true,
                            "search_received_w", true, "horizontal_displacement", distance(mc)));
                    screenshot("02-emi-search-focused-no-movement", "Physical W reaches EMI search while movement stays zero");
                    CiX11Input.release(GLFW.GLFW_KEY_W); holdingW = false;
                    next("release-search-input");
                }
                case 5 -> {
                    if (!elapsed(6)) return false;
                    click(blankPoint(), GLFW.GLFW_MOUSE_BUTTON_LEFT);
                    next("unfocused-overlay-allows-movement");
                }
                case 6 -> {
                    if (!elapsed(8)) return false;
                    require(!(boolean) api("isSearchFocused") && !OverlayGuard.blocksMovement(),
                            "Overlay did not release keyboard focus after the actual outside click");
                    startX = mc.player.getX(); startZ = mc.player.getZ();
                    CiX11Input.press(GLFW.GLFW_KEY_W); holdingW = true;
                    next("physical-inventory-movement-with-overlays");
                }
                case 7 -> {
                    if (!elapsed(12)) return false;
                    require(InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_W), "Physical W is not held");
                    require(mc.player.input.up && mc.player.input.forwardImpulse > 0 && distance(mc) > 0.05,
                            "Unfocused overlays incorrectly blocked ordinary optional inventory movement");
                    pass("unfocused-overlays-allow-optional-movement", Map.of("horizontal_displacement", distance(mc)));
                    screenshot("03-overlays-unfocused-movement", "Optional inventory movement works with the actual overlay pair unfocused");
                    CiX11Input.release(GLFW.GLFW_KEY_W); holdingW = false;
                    next("settle-and-snapshot-server-before-sort");
                }
                case 8 -> {
                    if (!elapsed(12)) return false;
                    serverWork = captureServer();
                    movePointer(ordinarySlotPoint());
                    next("server-snapshot-before-physical-middle-click");
                }
                case 9 -> {
                    if (!elapsed(6) || !serverWork.isDone()) return false;
                    before = serverWork.join();
                    require(!mainSorted(before.stacks), "Fixture inventory is already sorted; a real reorder is required for this scenario");
                    double[] slot = ordinarySlotPoint();
                    require(!OverlayGuard.blocksPointer(slot[0], slot[1]) && !TextFocusGuard.blocks(screen),
                            "An ordinary inventory slot is incorrectly blocked by an unfocused overlay");
                    sortOperation = FlowRuntime.get().executor().operationNumber();
                    click(slot, GLFW.GLFW_MOUSE_BUTTON_MIDDLE);
                    next("physical-middle-click-sort-through-overlay-pair");
                }
                case 10 -> {
                    ClickExecutor executor = FlowRuntime.get().executor();
                    sortClicks = Math.max(sortClicks, executor.totalClicks());
                    if (executor.operationNumber() <= sortOperation || executor.isBusy()) return false;
                    require(executor.lastStatus().startsWith("Complete") && sortClicks > 0,
                            "Physical middle-click did not finish a real server-confirmed sort: " + executor.lastStatus());
                    serverWork = captureServer();
                    next("confirm-authoritative-overlay-sort-result");
                }
                case 11 -> {
                    if (!elapsed(6) || !serverWork.isDone()) return false;
                    after = serverWork.join();
                    require(before.totals.equals(after.totals), "Overlay sort changed authoritative totals or exact components");
                    require(mainSorted(after.stacks), "Authoritative main inventory is not sorted by item ID");
                    for (int i = 0; i < after.stacks.size(); i++) {
                        if (i < 9 || i > 35) require(ItemStack.matches(before.stacks.get(i), after.stacks.get(i)),
                                "Overlay sort changed a protected hotbar, equipment or cursor slot");
                    }
                    require(screen.getMenu().getCarried().isEmpty(), "Overlay sort left a cursor stack");
                    pass("physical-middle-click-sort-with-overlays", Map.of("server_confirmed_clicks", sortClicks,
                            "authoritative_totals_and_components_preserved", true, "protected_regions_unchanged", true));
                    screenshot("04-overlay-middle-click-sort-confirmed", "Real middle-click sorted the ordinary region; server totals and components match");
                    Files.writeString(evidence.resolve("overlay-server-stacks.json"), JSON.toJson(Map.of(
                            "scope", "Disposable fixture only; actual authoritative inventory before/after overlay sort",
                            "order", "Server player inventory including equipment/offhand, then cursor",
                            "before", before.encoded, "after", after.encoded)) + "\n");
                    finish(null);
                    return true;
                }
                default -> throw new IllegalStateException("Unknown overlay probe stage " + stage);
            }
            return false;
        } catch (Throwable failure) {
            try { finish(failure); } catch (Exception reportingFailure) { failure.addSuppressed(reportingFailure); }
            throw new IllegalStateException("Hosted overlay probe failed during " + scenario, failure);
        }
    }

    public static Map<String, Object> summary() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", !finished ? "running" : failureText == null ? "passed" : "failed");
        result.put("scope", "Exact EMI/JEI together, actual InventoryScreen, physical search/movement/middle-click; focused fixture only");
        result.put("versions", VERSIONS);
        result.put("input_method", "Physical X11 mouse and keyboard events through hosted xdotool");
        result.put("checks", List.copyOf(CHECKS));
        result.put("screenshots", List.copyOf(CAPTURES));
        result.put("commit", System.getProperty("inventoryflow.ci.commit", "unknown"));
        result.put("actions_run", System.getProperty("inventoryflow.ci.run", "unknown"));
        result.put("full_pack_parity", false);
        result.put("ready_to_remove_old_mods", false);
        result.put("limitations", List.of("Fresh overlay configuration; full Unyielding configuration and other overlay addons are not verified",
                "The loaded JEI runtime may be EMI's JEMI bridge; this does not claim a separate native JEI-only run",
                "Only the named inventory/search scenarios are exercised; recipe transfer and cheat actions are not tested"));
        if (failureText != null) { result.put("error", failureText); result.put("failed_stage", scenario); }
        return result;
    }

    private static boolean overlaysReady() throws Exception {
        Object field = Class.forName("dev.emi.emi.screen.EmiScreenManager").getField("search").get(null);
        if (!(field instanceof EditBox edit) || !edit.visible || edit.getWidth() < 10) return false;
        search = edit;
        Optional<?> optional = (Optional<?>) Class.forName("mezz.jei.common.Internal").getMethod("getOptionalJeiRuntime").invoke(null);
        if (optional.isEmpty()) return false;
        jeiRuntime = optional.get();
        return true;
    }

    private static void verifyOverlayPoints() throws Exception {
        Class<?> manager = Class.forName("dev.emi.emi.screen.EmiScreenManager");
        double[] searchPoint = center(search);
        require(OverlayGuard.blocksPointer(searchPoint[0], searchPoint[1]), "EMI search area was not excluded");
        int controls = 0;
        for (String name : new String[]{"search", "emi", "tree"}) {
            Object value = manager.getField(name).get(null);
            if (value instanceof AbstractWidget widget && widget.visible && widget.getWidth() > 0) {
                double[] point = center(widget);
                if (widget.isMouseOver(point[0], point[1])) {
                    require(OverlayGuard.blocksPointer(point[0], point[1]), "EMI visible control was not excluded: " + name);
                    controls++;
                }
            }
        }
        Class<?> side = Class.forName("dev.emi.emi.config.SidebarSide");
        Method panelFor = manager.getMethod("getPanelFor", side);
        for (Object value : side.getEnumConstants()) {
            Object panel = panelFor.invoke(null, value);
            if (panel == null) continue;
            for (String name : new String[]{"pageLeft", "pageRight", "cycle"}) {
                Object header = panel.getClass().getField(name).get(panel);
                if (header instanceof AbstractWidget widget && widget.visible) {
                    double[] point = center(widget);
                    if (widget.isMouseOver(point[0], point[1])) {
                        require(OverlayGuard.blocksPointer(point[0], point[1]), "EMI panel header was not excluded: " + name);
                        controls++;
                    }
                }
            }
        }
        Method hoveredPanel = manager.getMethod("getHoveredPanel", int.class, int.class);
        boolean panelFound = false;
        for (int y = 8; y < screen.height - 8 && !panelFound; y += 8) {
            for (int x = 8; x < screen.width - 8; x += 8) {
                if (hoveredPanel.invoke(null, x, y) != null) {
                    require(OverlayGuard.blocksPointer(x, y), "Actual EMI panel bounds were not excluded");
                    panelFound = true;
                    break;
                }
            }
        }
        require(panelFound, "No real visible EMI panel was found");
        double[] ordinary = ordinarySlotPoint();
        require(!OverlayGuard.blocksPointer(ordinary[0], ordinary[1]), "Reflection guard blanket-blocked an ordinary player slot");
        pass("overlay-pointer-guards", Map.of("visible_controls_checked", controls, "actual_panel_checked", true,
                "ordinary_slot_clear", true, "jei_runtime_class", jeiRuntime.getClass().getName(),
                "jei_ingredient_overlay_class", call(jeiRuntime, "getIngredientListOverlay").getClass().getName(),
                "hit_testing_dispatched_overlay_input", false));
    }

    private static CompletableFuture<ServerSnapshot> captureServer() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getSingleplayerServer().submit(() -> {
            ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayer(fixturePlayer);
            require(player != null, "Disposable server player disappeared");
            List<ItemStack> stacks = new ArrayList<>();
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) stacks.add(player.getInventory().getItem(i).copy());
            stacks.add(player.containerMenu.getCarried().copy());
            List<String> encoded = new ArrayList<>();
            Map<String, Integer> totals = new TreeMap<>();
            for (ItemStack stack : stacks) {
                encoded.add(stack.saveOptional(player.registryAccess()).toString());
                if (!stack.isEmpty()) totals.merge(stack.copyWithCount(1).saveOptional(player.registryAccess()).toString(), stack.getCount(), Integer::sum);
            }
            return new ServerSnapshot(List.copyOf(stacks), List.copyOf(encoded), Map.copyOf(totals));
        });
    }

    private static boolean mainSorted(List<ItemStack> stacks) {
        String previous = "";
        boolean empty = false;
        for (int i = 9; i <= 35; i++) {
            ItemStack stack = stacks.get(i);
            if (stack.isEmpty()) { empty = true; continue; }
            if (empty) return false;
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if (id.compareTo(previous) < 0) return false;
            previous = id;
        }
        return true;
    }

    private static double[] ordinarySlotPoint() {
        var slot = screen.getMenu().getSlot(9);
        ContainerScreenAccess access = (ContainerScreenAccess) screen;
        return new double[]{access.flow$leftPos() + slot.x + 8, access.flow$topPos() + slot.y + 8};
    }

    private static double[] blankPoint() {
        ContainerScreenAccess access = (ContainerScreenAccess) screen;
        return new double[]{access.flow$leftPos() + 168, access.flow$topPos() + 6};
    }

    private static double[] center(AbstractWidget widget) {
        return new double[]{widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0};
    }

    private static void click(double[] point, int button) {
        movePointer(point);
        CiX11Input.click(button);
    }

    private static void movePointer(double[] point) {
        CiX11Input.move(point[0], point[1]);
    }

    private static void assertStill(Minecraft mc) {
        var input = mc.player.input;
        require(!input.up && !input.down && !input.left && !input.right && !input.jumping
                        && !input.shiftKeyDown && !mc.player.isSprinting()
                        && input.forwardImpulse == 0 && input.leftImpulse == 0,
                "EMI text focus leaked gameplay movement input");
        require(distance(mc) < 0.04, "Player moved while typing into the real EMI search");
        require(!mc.options.keyAttack.isDown() && !mc.options.keyUse.isDown() && !mc.options.keyDrop.isDown(),
                "Gameplay action remained pressed during overlay search typing");
    }

    private static double distance(Minecraft mc) {
        return Math.hypot(mc.player.getX() - startX, mc.player.getZ() - startZ);
    }

    private static Object api(String method) throws Exception { return api(method, new Class<?>[0]); }
    private static Object api(String method, Class<?>[] types, Object... args) throws Exception {
        return Class.forName("dev.emi.emi.api.EmiApi").getMethod(method, types).invoke(null, args);
    }
    private static Object call(Object object, String method) throws Exception { return object.getClass().getMethod(method).invoke(object); }
    private static boolean elapsed(int count) { return ticks - stageTick >= count; }
    private static void next(String name) throws Exception { stage++; stageTick = ticks; scenario = name; event("stage-start", Map.of("scenario", name)); }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }

    private static void pass(String name, Map<String, Object> detail) throws Exception {
        Map<String, Object> check = new LinkedHashMap<>(detail);
        check.put("check", name); check.put("status", "passed"); CHECKS.add(check);
        event("check-pass", check);
    }

    private static void screenshot(String name, String claim) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        String file = "overlay/" + name + ".png";
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(evidence.resolve(file)); }
        Map<String, Object> capture = Map.of("file", file, "scenario", scenario, "claim", claim,
                "screen", screen.getClass().getName(), "source", "Original in-game framebuffer capture",
                "commit", System.getProperty("inventoryflow.ci.commit", "unknown"),
                "actions_run", System.getProperty("inventoryflow.ci.run", "unknown"));
        CAPTURES.add(capture); event("screenshot", capture);
    }

    private static void event(String type, Map<String, Object> detail) throws Exception {
        Map<String, Object> entry = new LinkedHashMap<>(detail); entry.put("event", type); entry.put("tick", ticks);
        Files.writeString(evidence.resolve("overlay-events.jsonl"), JSON_LINE.toJson(entry) + "\n",
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private static void exactVersion(String id, String expected) {
        String actual = ModList.get().getModContainerById(id).map(m -> m.getModInfo().getVersion().toString()).orElse("absent");
        require(expected.equals(actual), "Overlay probe expected " + id + " " + expected + ", got " + actual);
        VERSIONS.put(id, actual);
    }

    private static void renderCaption(ScreenEvent.Render.Post event) {
        if (!started || finished || event.getScreen() != screen) return;
        Minecraft mc = Minecraft.getInstance();
        String text = "Overlay probe: " + scenario;
        event.getGuiGraphics().fill(0, 0, screen.width, 16, 0xDC101525);
        event.getGuiGraphics().drawString(mc.font, mc.font.plainSubstrByWidth(text, screen.width - 8), 4, 4, 0xFFE8DDFF, false);
    }

    private static void finish(Throwable failure) throws Exception {
        if (finished) return;
        failureText = failure == null ? null : failure.toString();
        CiX11Input.releaseAll();
        holdingW = false;
        MovementController.releaseAll();
        FlowConfig.get().movementEnabled = oldMovementEnabled;
        finished = true;
        writeResult(failure == null ? "passed" : "failed");
    }

    private static void writeResult(String status) throws Exception {
        Map<String, Object> result = new LinkedHashMap<>(summary()); result.put("status", status);
        Files.writeString(evidence.resolve("overlay-result.json"), JSON.toJson(result) + "\n");
    }

    private record ServerSnapshot(List<ItemStack> stacks, List<String> encoded, Map<String, Integer> totals) {}
}
