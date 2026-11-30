package dev.anya.inventoryflow.client;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeX11;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** Physical X11 input for disposable hosted probes only. Exclude this class from the playable JAR. */
public final class CiX11Input {
    private static final Set<Integer> PRESSED_KEYS = new LinkedHashSet<>();

    private CiX11Input() {}

    public static void focus() {
        command("windowfocus", windowId());
    }

    public static void press(int glfwKey) {
        String key = keyName(glfwKey);
        PRESSED_KEYS.add(glfwKey); // Retain for cleanup even if a process fails after dispatch.
        command("keydown", key);
    }

    public static void release(int glfwKey) {
        command("keyup", keyName(glfwKey));
        PRESSED_KEYS.remove(glfwKey);
    }

    /** Coordinates are in the active Minecraft screen's scaled GUI space. */
    public static void move(double guiX, double guiY) {
        requireHosted();
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null || !Double.isFinite(guiX) || !Double.isFinite(guiY)
                || guiX < 0 || guiY < 0 || guiX >= mc.screen.width || guiY >= mc.screen.height) {
            throw new IllegalArgumentException("CI mouse point is outside the active GUI");
        }
        int[] width = new int[1], height = new int[1];
        GLFW.glfwGetWindowSize(mc.getWindow().getWindow(), width, height);
        int x = (int) Math.round(guiX * width[0] / mc.screen.width);
        int y = (int) Math.round(guiY * height[0] / mc.screen.height);
        command("mousemove", "--window", windowId(), Integer.toString(x), Integer.toString(y));
    }

    /** Uses XTEST at the actual pointer, without an XSendEvent --window click shortcut. */
    public static void click(int glfwMouseButton) {
        command("click", Integer.toString(xButton(glfwMouseButton)));
    }

    public static void releaseAll() {
        for (int key : List.copyOf(PRESSED_KEYS)) {
            try { release(key); }
            catch (RuntimeException failure) { System.err.println("CI key cleanup failed: " + failure.getMessage()); }
        }
        for (int button : new int[]{1, 2, 3}) {
            try { command("mouseup", Integer.toString(button)); }
            catch (RuntimeException failure) { System.err.println("CI mouse cleanup failed: " + failure.getMessage()); }
        }
    }

    private static String windowId() {
        requireHosted();
        long xid = GLFWNativeX11.glfwGetX11Window(Minecraft.getInstance().getWindow().getWindow());
        if (xid == 0) throw new IllegalStateException("The hosted game does not have an X11 window");
        return Long.toUnsignedString(xid);
    }

    private static int xButton(int glfwButton) {
        return switch (glfwButton) {
            case GLFW.GLFW_MOUSE_BUTTON_LEFT -> 1;
            case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> 2;
            case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> 3;
            default -> throw new IllegalArgumentException("Unsupported hosted mouse button: " + glfwButton);
        };
    }

    private static String keyName(int glfwKey) {
        if (glfwKey >= GLFW.GLFW_KEY_A && glfwKey <= GLFW.GLFW_KEY_Z) return String.valueOf((char) ('a' + glfwKey - GLFW.GLFW_KEY_A));
        if (glfwKey >= GLFW.GLFW_KEY_0 && glfwKey <= GLFW.GLFW_KEY_9) return String.valueOf((char) ('0' + glfwKey - GLFW.GLFW_KEY_0));
        return switch (glfwKey) {
            case GLFW.GLFW_KEY_SPACE -> "space";
            case GLFW.GLFW_KEY_ENTER -> "Return";
            case GLFW.GLFW_KEY_ESCAPE -> "Escape";
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "Shift_L";
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "Shift_R";
            case GLFW.GLFW_KEY_LEFT_CONTROL -> "Control_L";
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> "Control_R";
            case GLFW.GLFW_KEY_LEFT_ALT -> "Alt_L";
            case GLFW.GLFW_KEY_RIGHT_ALT -> "Alt_R";
            default -> throw new IllegalArgumentException("Unsupported hosted key code: " + glfwKey);
        };
    }

    private static void requireHosted() {
        if (!"true".equals(System.getenv("GITHUB_ACTIONS"))
                || !"github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT"))
                || System.getenv("DISPLAY") == null || System.getenv("GITHUB_WORKSPACE") == null) {
            throw new IllegalStateException("Physical probe input is restricted to GitHub-hosted X11");
        }
        Path workspace = Path.of(System.getenv("GITHUB_WORKSPACE")).toAbsolutePath().normalize();
        Path runtime = Minecraft.getInstance().gameDirectory.toPath().toAbsolutePath().normalize();
        if (!runtime.equals(workspace.resolve("run-ci")) && !runtime.equals(workspace.resolve("run-compat"))) {
            throw new IllegalStateException("Physical probe input refuses a non-CI game directory");
        }
    }

    private static void command(String... arguments) {
        requireHosted();
        List<String> command = new ArrayList<>();
        command.add("xdotool"); command.addAll(List.of(arguments));
        Process process = null;
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IllegalStateException("Hosted X11 input process timed out");
            }
            if (process.exitValue() != 0) {
                String detail = new String(process.getInputStream().readNBytes(4096), java.nio.charset.StandardCharsets.UTF_8).strip();
                throw new IllegalStateException("Hosted X11 input failed: " + detail);
            }
        } catch (InterruptedException interrupted) {
            if (process != null) process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Hosted X11 input was interrupted", interrupted);
        } catch (java.io.IOException failure) {
            if (process != null) process.destroyForcibly();
            throw new IllegalStateException("Could not dispatch hosted X11 input", failure);
        }
    }
}
