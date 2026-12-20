package com.stellarclient.visual;

// Borderless fullscreen for Minecraft 1.21.x (26.1 and newer have it built in: Video Settings, Exclusive
// Fullscreen off). Empty on 26.1 and newer.
//? if <26.1 {
/*import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.VideoMode;
import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;

/^*
 * Fullscreen as a window without a border that covers the whole monitor, in place of the monitor's exclusive
 * fullscreen mode. Clicking another window doesn't minimize the game, alt-tab is instant, and screen sharing
 * (Discord, OBS) always lists the game. Windowed mode is left to vanilla. Used by WindowBorderlessMixin.
 ^/
public final class Borderless {
	private Borderless() {
	}

	/^* Is the window borderless fullscreen right now (rather than windowed or exclusive)? ^/
	private static boolean on;

	/^* Indexes into the geometry array the mixin passes: the window's fields, read and written back. ^/
	public static final int X = 0, Y = 1, WIDTH = 2, HEIGHT = 3, WINDOWED_X = 4, WINDOWED_Y = 5, WINDOWED_WIDTH = 6, WINDOWED_HEIGHT = 7;

	/^* Wanted here? On in Stellar, and not on macOS, where Minecraft uses the system's own fullscreen. ^/
	public static boolean wanted() {
		return com.stellarclient.module.Modules.BORDERLESS.enabled && !System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("mac");
	}

	/^*
	 * In place of vanilla's Window.setMode. g: the window's geometry (see the indexes), changed in place.
	 * Returns true when it handled the change (vanilla must not run), false to let vanilla run.
	 ^/
	public static boolean setMode(Window window, long handle, boolean fullscreen, int[] g) {
		if (fullscreen && wanted()) {
			Monitor monitor = window.findBestMonitor();
			if (monitor == null) return false;
			VideoMode mode = monitor.getCurrentMode();
			// From a normal window: remember where it was, for when fullscreen ends. From exclusive fullscreen,
			// vanilla already remembered it.
			if (!on && GLFW.glfwGetWindowMonitor(handle) == 0L) {
				g[WINDOWED_X] = g[X];
				g[WINDOWED_Y] = g[Y];
				g[WINDOWED_WIDTH] = g[WIDTH];
				g[WINDOWED_HEIGHT] = g[HEIGHT];
			}
			g[X] = monitor.getX();
			g[Y] = monitor.getY();
			g[WIDTH] = mode.getWidth();
			g[HEIGHT] = mode.getHeight();
			GLFW.glfwSetWindowAttrib(handle, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
			GLFW.glfwSetWindowMonitor(handle, 0L, g[X], g[Y], g[WIDTH], g[HEIGHT], GLFW.GLFW_DONT_CARE);
			on = true;
			return true;
		}
		if (on) {
			// Leaving borderless: the border comes back, and vanilla puts the window where it was (windowed),
			// or switches to exclusive fullscreen from the window's old place (Borderless Fullscreen turned off).
			on = false;
			GLFW.glfwSetWindowAttrib(handle, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
			if (fullscreen) {
				g[X] = g[WINDOWED_X];
				g[Y] = g[WINDOWED_Y];
				g[WIDTH] = g[WINDOWED_WIDTH];
				g[HEIGHT] = g[WINDOWED_HEIGHT];
				GLFW.glfwSetWindowMonitor(handle, 0L, g[X], g[Y], g[WIDTH], g[HEIGHT], GLFW.GLFW_DONT_CARE);
			}
		}
		return false;
	}
}
*///?}
