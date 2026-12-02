package dev.anya.inventoryflow.parity;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import com.google.gson.JsonElement;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.ItemStack;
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

/** Actual packaged owned UI, reached only by native XTEST input through the pause menu.
 * Resizing is a declared driver fixture action. Product reflection is read-only;
 * no product callbacks, inventory actions, or fabricated widget events are invoked.
 */
final class SettingsUiDriver {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson LINE = new Gson();
    private static Minecraft MC;
    private static final String SCREEN = "dev.anya.inventoryflow.client.FlowSettingsScreen";
    private static final String CASE = "settings-ui-two-scales";
    private static final String ADDRESS = "127.0.0.1:25566";
    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<Map<String, Object>> CAPTURES = new ArrayList<>();
    private static final Map<String, Long> INPUTS = new LinkedHashMap<>();
    private static final Map<String, Object> METRICS = new LinkedHashMap<>();
    private static Map<String, Object> identity;
    private static Map<String, Long> measuredInputs;
    private static JsonElement initialConfig;
    private static Map<String, Object> scaleMetrics;
    private static int[] baselinePixels;
    private static int baselineWidth, baselineHeight;
    private static String currentScale;
    private static Path evidence, output;
    private static String run, commit;
    private static int ticks, enteredTick, index;
    private static long started, heartbeat;
    private static boolean initialized, entered, finished, physicalReady, complete;
    private static JsonObject serverBefore, serverAfter;
    private static Map<Integer, CompoundTag> authoritativeBefore, authoritativeAfter;
    private static String requestName;
    private static List<Map<String, Object>> results = new ArrayList<>();

    @FunctionalInterface private interface Work { void run() throws Exception; }
    @FunctionalInterface private interface Ready { boolean get() throws Exception; }
    private record Step(String name, Work start, Ready ready, int timeout) {}


    SettingsUiDriver() {
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, SettingsUiDriver::mousePressed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, SettingsUiDriver::mouseReleased);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, SettingsUiDriver::mouseDragged);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, SettingsUiDriver::keyPressed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, SettingsUiDriver::mouseScrolled);
    }

    private void tick(ClientTickEvent.Post ignored) {
        if (finished) return;
        try {
            if (!initialized) initialize();
            ticks++;
            require(System.currentTimeMillis() - started < 720_000, "Settings UI client deadline exceeded");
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
                        new ServerData("Disposable UI fixture", ADDRESS, ServerData.Type.OTHER), false, null),
                () -> MC.player != null && MC.level != null && MC.getConnection() != null
                        && MC.screen == null && MC.getOverlay() == null && MC.player.tickCount > 40, 2400);
        verify("dedicated-client-identity", () -> {
            require(MC.getSingleplayerServer() == null && MC.gameMode != null && !MC.gameMode.hasInfiniteItems(),
                    "An ordinary dedicated player is required");
            initialConfig = config();
            Files.writeString(output.resolve("snapshots/config-before.json"), JSON.toJson(initialConfig) + "\n");
        });
        request(1, "setup");
        delay("synthetic-setup-server-sync", 70, () -> {});
        delay("physical-empty-hotbar-selection", 12, () -> ParityX11.tap(GLFW.GLFW_KEY_2));
        delay("physical-hide-hud-for-world-reference", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_F1));
        verify("declared-visual-fixture", () -> {
            require(MC.options.hideGui && MC.player.getMainHandItem().isEmpty(), "Visual fixture did not settle");
            METRICS.put("hud_hidden_by_physical_F1", true);
            METRICS.put("window_and_gui_scale_set_by_driver", true);
            METRICS.put("world_landmarks", "Synthetic colored vanilla blocks; no imported worlds, recordings, or assets");
        });
        request(2, "before-open");
        verify("authoritative-before-ui", () -> {
            serverBefore = response("02-before-open");
            authoritativeBefore = inventoryFromServer(serverBefore);
            require(authoritativeBefore.equals(inventoryFromClient()), "Client differs before UI audit");
            require(serverBefore.get("ground_items_absent").getAsBoolean(), "Unexpected ground item");
        });
        scale("normal", 1280, 720, 2, 640, 360, 1);
        scale("compact", 960, 720, 3, 320, 240, 3);
        request(3, "after-close");
        verify("authoritative-ui-preservation", () -> {
            serverAfter = response("03-after-close");
            authoritativeAfter = inventoryFromServer(serverAfter);
            require(authoritativeBefore.equals(authoritativeAfter) && authoritativeAfter.equals(inventoryFromClient()),
                    "UI navigation changed an inventory slot, count or component");
            for (String key : List.of("chest_snbt", "cube_snbt"))
                require(TagParser.parseTag(serverBefore.get(key).getAsString()).equals(
                        TagParser.parseTag(serverAfter.get(key).getAsString())), "UI changed an untouched native container");
            require(serverAfter.get("ground_items_absent").getAsBoolean(), "UI navigation dropped an item");
            require(initialConfig.equals(config()), "UI round trip did not restore original safe defaults");
            require(MC.player.containerMenu == MC.player.inventoryMenu && MC.player.containerMenu.getCarried().isEmpty(),
                    "UI audit left a cursor or container open");
            Files.writeString(output.resolve("snapshots/config-after.json"), JSON.toJson(config()) + "\n");
            METRICS.put("all_player_slots_and_components_unchanged", true);
            METRICS.put("server_before_inventory", printableInventory(authoritativeBefore));
            METRICS.put("server_after_inventory", printableInventory(authoritativeAfter));
            METRICS.put("server_before_totals", printableTotals(totals(authoritativeBefore.values().stream().toList())));
            METRICS.put("server_after_totals", printableTotals(totals(authoritativeAfter.values().stream().toList())));
            METRICS.put("physical_chest_and_cube_unchanged", true);
            METRICS.put("no_ground_item_created", true);
            METRICS.put("settings_restored", true);
            METRICS.put("native_gameplay_matrix_reexecuted", false);
        });
        delay("physical-restore-hud", 10, () -> ParityX11.tap(GLFW.GLFW_KEY_F1));
        verify("final-physical-release", () -> {
            ParityX11.releaseAll();
            require(!MC.options.hideGui && MC.screen == null && MC.getSingleplayerServer() == null, "Final UI state differs");
            require(GLFW.glfwGetMouseButton(MC.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS,
                    "Physical button remains held");
            METRICS.put("physical_inputs_released", true);
        });
    }

    private static void scale(String name, int pixelWidth, int pixelHeight, int guiScale,
                              int guiWidth, int guiHeight, int nextClicks) {
        delay(name + "-declared-fixture-resize", 45, () -> {
            require(MC.screen == null, "Scale transition must start in the world");
            currentScale = name;
            scaleMetrics = new LinkedHashMap<>();
            measuredInputs = new LinkedHashMap<>(INPUTS);
            GLFW.glfwSetWindowSize(MC.getWindow().getWindow(), pixelWidth, pixelHeight);
            MC.options.guiScale().set(guiScale);
            MC.resizeDisplay();
            ParityX11.focus();
        });
        verify(name + "-world-reference", () -> {
            require(MC.getWindow().getGuiScaledWidth() == guiWidth && MC.getWindow().getGuiScaledHeight() == guiHeight,
                    "Requested GUI scale was not realized");
            scaleMetrics.put("window_pixels", List.of(pixelWidth, pixelHeight));
            scaleMetrics.put("gui_scale", guiScale);
            scaleMetrics.put("gui_size", List.of(guiWidth, guiHeight));
            capture(name + "-world-reference", "Unobstructed rendered world reference; physical F1 hides HUD; driver sets window and GUI scale");
        });
        delay(name + "-physical-escape-entry", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify(name + "-actual-pause-menu", () -> require(MC.screen instanceof PauseScreen, "Actual pause menu not reached"));
        clickButton(name + "-actual-settings-entry", "Inventory Flow", true);
        verify(name + "-owned-settings-visible", () -> {
            require(screenName().equals(SCREEN) && MC.screen.width == guiWidth && MC.screen.height == guiHeight,
                    "Actual owned settings entry failed");
            require(!MC.screen.isPauseScreen(), "Owned settings unexpectedly pauses the game");
            scaleMetrics.put("entry", "Physical Escape then actual Inventory Flow pause-menu button");
        });
        clickButton(name + "-drag-disable", "Drag: on", true);
        verify(name + "-disable-observed", () -> require(findButton("Drag: off") != null
                && !config().getAsJsonObject().get("dragEnabled").getAsBoolean(), "Physical toggle did not change settings"));
        clickButton(name + "-drag-restore", "Drag: off", true);
        clickButton(name + "-vanilla-remap-entry", "Remap keys...", true);
        verify(name + "-actual-remap-screen", () -> require(screenName().equals(
                "net.minecraft.client.gui.screens.options.controls.KeyBindsScreen"), "Remap entry did not open vanilla key binds"));
        delay(name + "-physical-remap-return", 15, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify(name + "-remap-returned", () -> {
            require(screenName().equals(SCREEN) && initialConfig.equals(config()), "Remap return altered settings");
            scaleMetrics.put("native_toggle_and_restore", true);
            scaleMetrics.put("vanilla_remap_entry_return", true);
        });
        shot(name + "-controls", "Actual Controls page after native toggle/restore and vanilla remap round trip");
        clickButton(name + "-screens-tab", "Screens", true);
        clickButton(name + "-player-items-disable", "Items: on", true);
        verify(name + "-player-items-disabled", () -> require(findButton("Items: off") != null, "Per-screen control failed"));
        clickButton(name + "-player-items-restore", "Items: off", true);
        shot(name + "-screens", "Actual per-screen controls; original player-scope setting restored by physical clicks");
        for (int i = 0; i < nextClicks; i++) clickButton(name + "-next-" + i, "Next", true);
        verify(name + "-native-storage-scope-visible", () -> {
            Button nativeButton = findButton("Native");
            require(nativeButton != null && !nativeButton.active, "Storage item policy must remain visibly native and disabled");
        });
        clickButton(name + "-disabled-native-control", "Native", false);
        verify(name + "-native-control-did-not-activate", () -> {
            require(initialConfig.equals(config()) && !findButton("Native").active, "Protected native setting was altered");
            scaleMetrics.put("storage_remains_native_disabled", true);
        });
        delay(name + "-screens-wheel-up", 12, () -> ParityX11.wheel(1));
        verify(name + "-screens-wheel-observed", () -> scaleMetrics.put("screens_scroll_before_return", field(MC.screen, "screensScroll")));
        delay(name + "-screens-wheel-back", 12, () -> ParityX11.wheel(-1));
        verify(name + "-screens-wheel-return", () -> {
            require((Integer) field(MC.screen, "screensScroll") ==
                    ((Number) scaleMetrics.get("screens_scroll_before_return")).intValue() + 1, "Screens wheel input did not navigate");
            scaleMetrics.put("native_screens_wheel", true);
        });
        shot(name + "-screens-native", "Actual Anya Storage scope remains Native and inactive; physical paging and wheel navigation");
        clickButton(name + "-examples-tab", "Examples", true);
        shot(name + "-examples-top", "Actual Examples page, the owned preview/help surface; original native screenshot");
        delay(name + "-examples-wheel", 15, () -> {
            ParityX11.move(MC.screen.width / 2.0, (Integer) field(MC.screen, "top") + 65);
            for (int i = 0; i < 35; i++) ParityX11.wheel(-1);
        });
        verify(name + "-examples-scrolled", () -> {
            int scroll = (Integer) field(MC.screen, "examplesScroll");
            require(scroll > 0, "Native Examples wheel input did not scroll");
            scaleMetrics.put("examples_scroll_at_end", scroll);
        });
        shot(name + "-examples-bottom", "Actual Examples bottom reached by native wheel; footer remains separate and usable");
        clickButton(name + "-done", "Done", true);
        verify(name + "-done-returned-to-parent", () -> require(MC.screen instanceof PauseScreen, "Done did not return to actual parent"));
        delay(name + "-physical-return-to-world", 18, () -> ParityX11.tap(GLFW.GLFW_KEY_ESCAPE));
        verify(name + "-completed-scale", () -> {
            require(MC.screen == null && initialConfig.equals(config()), "UI round trip changed settings or did not return to game");
            Map<String, Long> delta = inputDelta();
            require(delta.getOrDefault("mouse_pressed", 0L) >= 11 && delta.getOrDefault("mouse_scrolled", 0L) >= 37,
                    "Native UI input observations missing");
            scaleMetrics.put("physical_event_counts", delta);
            scaleMetrics.put("settings_restored", true);
            scaleMetrics.put("world_returned", true);
            scaleMetrics.put("passed", true);
            results.add(Map.of("id", "owned-settings-" + name, "outcome", new LinkedHashMap<>(scaleMetrics),
                    "actual_run", run, "commit", commit, "input_method", "physical_x11"));
            writeResult(null);
        });
    }

    private static void clickButton(String id, String label, boolean active) {
        delay(id + "-hover", 4, () -> {
            Button button = findButton(label);
            require(button != null && button.active == active, "Actual UI button missing or unexpected state: " + label);
            ParityX11.move(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0);
        });
        delay(id + "-physical-click", 15, () -> ParityX11.click(GLFW.GLFW_MOUSE_BUTTON_LEFT));
    }
    private static Button findButton(String label) {
        return MC.screen == null ? null : MC.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> b.visible && b.getMessage().getString().equals(label)).findFirst().orElse(null);
    }
    private static JsonElement config() throws Exception {
        return JSON.toJsonTree(Class.forName("dev.anya.inventoryflow.config.FlowConfig").getMethod("get").invoke(null));
    }
    private static void shot(String name, String scope) {
        delay(name + "-clear-hover", 12, () -> ParityX11.move(2, 2));
        verify(name + "-original-capture", () -> {
            checkBounds();
            capture(name, scope);
        });
    }
    private static void checkBounds() throws Exception {
        require(screenName().equals(SCREEN), "Not the owned settings screen");
        int left = (Integer) field(MC.screen, "left") - 8, top = (Integer) field(MC.screen, "top");
        int right = left + (Integer) field(MC.screen, "panelWidth") + 16;
        int bottom = top + (Integer) field(MC.screen, "panelHeight");
        require(left >= 16 && MC.screen.width - right >= 16 && top >= 16 && MC.screen.height - bottom >= 16,
                "Owned settings must leave a visible world margin on all sides");
        List<AbstractWidget> widgets = MC.screen.children().stream().filter(AbstractWidget.class::isInstance)
                .map(AbstractWidget.class::cast).filter(w -> w.visible).toList();
        for (int i = 0; i < widgets.size(); i++) {
            AbstractWidget a = widgets.get(i);
            require(a.getX() >= left && a.getY() >= top && a.getX() + a.getWidth() <= right
                    && a.getY() + a.getHeight() <= bottom, "Control outside local panel: " + a.getMessage().getString());
            require(MC.font.width(a.getMessage()) <= a.getWidth() - 4, "Control text clipped: " + a.getMessage().getString());
            for (int j = i + 1; j < widgets.size(); j++) {
                AbstractWidget b = widgets.get(j);
                require(!(a.getX() < b.getX() + b.getWidth() && a.getX() + a.getWidth() > b.getX()
                        && a.getY() < b.getY() + b.getHeight() && a.getY() + a.getHeight() > b.getY()), "Controls overlap");
            }
        }
        scaleMetrics.put("panel_bounds_gui", List.of(left, top, right, bottom));
        scaleMetrics.put("all_controls_within_panel_and_nonoverlapping", true);
        scaleMetrics.put("button_text_fits", true);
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
    private static Object field(Object object, String name) throws Exception {
        for (Class<?> type = object.getClass(); type != null; type = type.getSuperclass()) {
            try { Field field = type.getDeclaredField(name); field.setAccessible(true); return field.get(object); }
            catch (NoSuchFieldException ignored) {}
        }
        throw new NoSuchFieldException(name);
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
    private static void mouseScrolled(ScreenEvent.MouseScrolled.Pre event) { input("mouse_scrolled", Map.of("delta_y", event.getScrollDeltaY(), "canceled", event.isCanceled())); }
    private static void input(String kind, Map<String, Object> values) {
        if (!initialized || finished) return;
        INPUTS.merge(kind, 1L, Long::sum);
        try { event(kind, values); } catch (Exception error) { throw new IllegalStateException(error); }
    }
    private static void capture(String name, String scope) throws Exception {
        Path path = output.resolve("screenshots/" + name + ".png");
        require(!Files.exists(path), "Refusing to replace an original capture");
        Map<String, Object> shot = new LinkedHashMap<>();
        shot.put("file", "candidate/screenshots/" + name + ".png"); shot.put("scenario", name);
        shot.put("scope", scope); shot.put("actual_run", run); shot.put("commit", commit);
        shot.put("screen_class", screenName()); shot.put("original_unedited", true);
        shot.put("gui_size", List.of(MC.getWindow().getGuiScaledWidth(), MC.getWindow().getGuiScaledHeight()));
        shot.put("gui_scale", MC.options.guiScale().get());
        CAPTURES.add(shot);
        try (var image = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
            image.writeToFile(path);
            shot.put("pixels", List.of(image.getWidth(), image.getHeight()));
            if (name.endsWith("-world-reference")) {
                baselineWidth = image.getWidth(); baselineHeight = image.getHeight();
                baselinePixels = new int[baselineWidth * baselineHeight];
                for (int y = 0; y < baselineHeight; y++) for (int x = 0; x < baselineWidth; x++)
                    baselinePixels[y * baselineWidth + x] = image.getPixelRGBA(x, y);
            } else if (screenName().equals(SCREEN) && !name.startsWith("failure")) {
                shot.put("world_margin_comparison", worldVisible(image));
                shot.put("panel_bounds_gui", scaleMetrics.get("panel_bounds_gui"));
            }
        }
    }
    private static Map<String, Object> worldVisible(NativeImage image) throws Exception {
        require(baselinePixels != null && image.getWidth() == baselineWidth && image.getHeight() == baselineHeight,
                "World reference dimensions differ");
        int margin = (Integer) field(MC.screen, "left") - 8;
        int sampled = 0, matched = 0, maxDelta = 0;
        long deltaTotal = 0;
        java.util.Set<Integer> colors = new java.util.HashSet<>();
        // Sample both side margins against the same camera's original unobstructed
        // frame. Synthetic fixed-time colored walls avoid clouds/HUD/tooltips.
        for (int y = baselineHeight / 4; y < baselineHeight * 3 / 5; y += 11) {
            for (int guiX = 4; guiX < margin - 3; guiX += 3) {
                int x0 = guiX * baselineWidth / MC.screen.width;
                for (int x : new int[]{x0, baselineWidth - 1 - x0}) {
                    int before = baselinePixels[y * baselineWidth + x], after = image.getPixelRGBA(x, y);
                    int delta = 0;
                    for (int shift : new int[]{0, 8, 16}) delta += Math.abs((before >> shift & 255) - (after >> shift & 255));
                    colors.add(before); sampled++; deltaTotal += delta; maxDelta = Math.max(maxDelta, delta);
                    if (delta <= 12) matched++;
                }
            }
        }
        double ratio = matched / (double) sampled;
        Map<String, Object> result = Map.of("reference", "candidate/screenshots/" + currentScale + "-world-reference.png",
                "sampled_pixels", sampled, "matching_within_12_rgb_total", matched, "matching_fraction", ratio,
                "mean_rgb_total_delta", deltaTotal / (double) sampled, "max_rgb_total_delta", maxDelta,
                "distinct_reference_colors", colors.size(), "method", "Unedited rendered frame compared outside owned panel");
        event("world-margin-comparison", result);
        require(sampled >= 100 && colors.size() >= 5 && ratio >= 0.95,
                "World margins were obscured or reference changed: " + LINE.toJson(result));
        return result;
    }
    private static void event(String kind, Map<String, ?> detail) throws Exception {
        if (output == null) return;
        Map<String, Object> row = new LinkedHashMap<>(detail);
        row.put("event", kind); row.put("tick", ticks); row.put("screen", screenName());
        Files.writeString(output.resolve("events.jsonl"), LINE.toJson(row) + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        if (kind.equals("step-start")) System.out.println("FLOW_SETTINGS_UI " + LINE.toJson(row));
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
        value.put("scope", "Owned settings only at normal and compact GUI scales; actual rendered packaged JAR and native physical navigation");
        value.put("limitations", List.of(
                "No new gameplay parity, legacy launch, artificial latency, full Unyielding pack, or headless checks",
                "Previously completed native inventory and dedicated results retain their original JAR, commit and run",
                "This audit changes only Flow settings; vanilla key binds and native Storage UI are not modified",
                "Window size and GUI scale are diagnostic fixture actions; menu entry, controls, scrolling and exit use XTEST",
                "Authoritative pre/post inventory checks cover UI navigation, not a new inventory gesture",
                "No-world title fallback is outside the in-game transparency requirement"));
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
                    try { capture("failure-observed-frame", "Original settings UI fixture failure frame; not a passed scenario"); }
                    catch (Exception captureError) { METRICS.put("failure_capture_error", captureError.toString()); }
                }
                progress(true); writeResult(error);
            }
        } catch (Throwable reportingError) { reportingError.printStackTrace(); }
        if (MC != null) MC.stop();
    }
}
