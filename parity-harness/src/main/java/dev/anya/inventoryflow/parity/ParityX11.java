package dev.anya.inventoryflow.parity;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeX11;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** Physical XTEST input, restricted to the two fresh GitHub-hosted parity runtimes. */
final class ParityX11 {
    private static final Set<Integer> KEYS = new LinkedHashSet<>();
    private static final Set<Integer> BUTTONS = new LinkedHashSet<>();
    private ParityX11() {}
    static void focus() { command("windowfocus", windowId()); }
    static void focusRoot() { command("windowfocus", "0"); }
    static void press(int key) { KEYS.add(key); command("keydown", keyName(key)); }
    static void release(int key) { command("keyup", keyName(key)); KEYS.remove(key); }
    static void tap(int key) { command("key", keyName(key)); }
    static void down(int button) { BUTTONS.add(button); command("mousedown", Integer.toString(xButton(button))); }
    static void up(int button) { command("mouseup", Integer.toString(xButton(button))); BUTTONS.remove(button); }
    static void click(int button) { command("click", Integer.toString(xButton(button))); }
    static void wheel(int direction) { command("click", direction > 0 ? "4" : "5"); }

    static void move(double guiX, double guiY) {
        Minecraft mc = Minecraft.getInstance();
        requireHosted();
        if (mc.screen == null || !Double.isFinite(guiX) || !Double.isFinite(guiY)
                || guiX < 0 || guiY < 0 || guiX >= mc.screen.width || guiY >= mc.screen.height) {
            throw new IllegalArgumentException("Physical parity pointer is outside the active GUI");
        }
        int[] width = new int[1], height = new int[1];
        GLFW.glfwGetWindowSize(mc.getWindow().getWindow(), width, height);
        command("mousemove", "--window", windowId(),
                Integer.toString((int) Math.round(guiX * width[0] / mc.screen.width)),
                Integer.toString((int) Math.round(guiY * height[0] / mc.screen.height)));
    }

    static void releaseAll() {
        for (int key : List.copyOf(KEYS)) try { release(key); } catch (RuntimeException e) { System.err.println(e); }
        for (int button : List.copyOf(BUTTONS)) try { up(button); } catch (RuntimeException e) { System.err.println(e); }
        for (int button : new int[]{1, 2, 3}) try { command("mouseup", Integer.toString(button)); } catch (RuntimeException e) { System.err.println(e); }
    }

    private static int xButton(int button) {
        return switch (button) {
            case GLFW.GLFW_MOUSE_BUTTON_LEFT -> 1;
            case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> 2;
            case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> 3;
            default -> throw new IllegalArgumentException("Unsupported mouse button " + button);
        };
    }
    private static String keyName(int key) {
        if (key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z) return String.valueOf((char) ('a' + key - GLFW.GLFW_KEY_A));
        if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) return String.valueOf((char) ('0' + key - GLFW.GLFW_KEY_0));
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F25) return "F" + (key - GLFW.GLFW_KEY_F1 + 1);
        return switch (key) {
            case GLFW.GLFW_KEY_SPACE -> "space";
            case GLFW.GLFW_KEY_ENTER -> "Return";
            case GLFW.GLFW_KEY_ESCAPE -> "Escape";
            case GLFW.GLFW_KEY_TAB -> "Tab";
            case GLFW.GLFW_KEY_BACKSPACE -> "BackSpace";
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "Shift_L";
            case GLFW.GLFW_KEY_LEFT_CONTROL -> "Control_L";
            case GLFW.GLFW_KEY_LEFT_ALT -> "Alt_L";
            default -> throw new IllegalArgumentException("Unsupported key " + key);
        };
    }
    private static String windowId() {
        requireHosted();
        long id = GLFWNativeX11.glfwGetX11Window(Minecraft.getInstance().getWindow().getWindow());
        if (id == 0) throw new IllegalStateException("No physical X11 game window");
        return Long.toUnsignedString(id);
    }
    private static void requireHosted() {
        if (!"true".equals(System.getenv("GITHUB_ACTIONS")) || !"github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT"))
                || System.getenv("DISPLAY") == null || System.getenv("GITHUB_WORKSPACE") == null) {
            throw new IllegalStateException("Physical input is restricted to GitHub-hosted X11");
        }
        Path workspace = Path.of(System.getenv("GITHUB_WORKSPACE")).toAbsolutePath().normalize();
        Path runtime = Minecraft.getInstance().gameDirectory.toPath().toAbsolutePath().normalize();
        String variant = System.getProperty("flowparity.variant", "invalid");
        if (!Set.of("candidate", "legacy").contains(variant)
                || !runtime.equals(workspace.resolve("parity-harness/run-" + variant))) {
            throw new IllegalStateException("Refusing input outside the fresh parity fixture");
        }
    }
    private static void command(String... args) {
        requireHosted();
        List<String> command = new ArrayList<>();
        command.add("xdotool"); command.addAll(List.of(args));
        Process process = null;
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IllegalStateException("Physical X11 input timed out");
            }
            if (process.exitValue() != 0) {
                throw new IllegalStateException("Physical X11 input failed: " + new String(process.getInputStream().readNBytes(4096), java.nio.charset.StandardCharsets.UTF_8));
            }
        } catch (InterruptedException e) {
            if (process != null) process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.io.IOException e) {
            if (process != null) process.destroyForcibly();
            throw new IllegalStateException(e);
        }
    }
}
