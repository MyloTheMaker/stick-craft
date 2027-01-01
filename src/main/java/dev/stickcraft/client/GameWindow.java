package dev.stickcraft.client;

import dev.stickcraft.StickCraft;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** The game's own window: put away, over the whole desktop, or back to how you had it. */
final class GameWindow {
    private GameWindow() {}
    private static boolean kept, full, max; private static final int[] x = {0}, y = {0}, w = {0}, h = {0};
    private static long id() { return Minecraft.getInstance().getWindow().getWindow(); }

    /** Before anything is done to it. Full screen ends here, and takes a frame for that. */
    static void leaveFullScreen() { var v = Minecraft.getInstance().getWindow(); full = v.isFullscreen(); if (full) v.toggleFullScreen(); }
    private static void keep() {
        if (kept) return;
        kept = true; max = GLFW.glfwGetWindowAttrib(id(), GLFW.GLFW_MAXIMIZED) == GLFW.GLFW_TRUE; if (max) GLFW.glfwRestoreWindow(id());
        GLFW.glfwGetWindowPos(id(), x, y); GLFW.glfwGetWindowSize(id(), w, h); if (w[0] < 200 || h[0] < 150) { w[0] = 1100; h[0] = 680; x[0] = y[0] = 80; }
    }
    static void hide() { keep(); GLFW.glfwIconifyWindow(id()); }
    static boolean hidden() { return GLFW.glfwGetWindowAttrib(id(), GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE; }
    private static void front() { GLFW.glfwRestoreWindow(id()); GLFW.glfwShowWindow(id()); GLFW.glfwFocusWindow(id()); }
    /** Exactly there, without a frame around. */
    static void cover(int px, int py, int pw, int ph) { keep(); GLFW.glfwRestoreWindow(id()); GLFW.glfwSetWindowAttrib(id(), GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE); GLFW.glfwSetWindowMonitor(id(), 0, px, py, pw, ph, GLFW.GLFW_DONT_CARE); front(); }
    /** As you had it, in front of the desktop. */
    static void normal() { keep(); GLFW.glfwRestoreWindow(id()); GLFW.glfwSetWindowAttrib(id(), GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE); GLFW.glfwSetWindowMonitor(id(), 0, x[0], y[0], w[0], h[0], GLFW.GLFW_DONT_CARE); front(); }
    static void end() { if (!kept) return; normal(); if (max) GLFW.glfwMaximizeWindow(id()); if (full) Minecraft.getInstance().getWindow().toggleFullScreen(); kept = full = max = false; }
    static boolean is(int pw, int ph) { var v = Minecraft.getInstance().getWindow(); return v.getWidth() == pw && v.getHeight() == ph; }

    /** Windows only lets the program in front hand over its place, so we do that. */
    static void handOver() { if (System.getProperty("os.name").startsWith("Windows")) try { com.sun.jna.Function.getFunction("user32", "AllowSetForegroundWindow").invokeInt(new Object[]{-1}); } catch (Throwable e) { StickCraft.LOG.debug("No hand over", e); } }
}
