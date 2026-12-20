package com.stellarclient.gametest;

//? if >=1.21.2 {
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * STELLAR_GAMETEST_ONLY=borderless (Minecraft 1.21.x; 26.1 and newer have borderless fullscreen built in):
 * fullscreen with Borderless Fullscreen on is a window without a border covering the monitor, not the monitor's
 * exclusive mode; leaving fullscreen brings back the bordered window at its old size; with the module off,
 * fullscreen is vanilla's exclusive mode again. Pictures: stellar-borderless-*.png.
 */
final class BorderlessTests {
	private BorderlessTests() {
	}

	static void run(ClientGameTestContext ctx) {
		//? if <26.1 {
		/*ctx.getInput().resizeWindow(1280, 720);
		ctx.waitTicks(10);
		int[] before = ctx.computeOnClient(mc -> size());
		check(ctx.computeOnClient(mc -> com.stellarclient.module.Modules.BORDERLESS.enabled), "Borderless Fullscreen is on by default");

		ctx.runOnClient(mc -> mc.getWindow().toggleFullScreen());
		ctx.waitTicks(20);
		check(ctx.computeOnClient(mc -> mc.getWindow().isFullscreen()), "the game is in fullscreen");
		check(ctx.computeOnClient(mc -> org.lwjgl.glfw.GLFW.glfwGetWindowMonitor(handle()) == 0L), "fullscreen is a window, not the monitor's exclusive mode");
		check(ctx.computeOnClient(mc -> org.lwjgl.glfw.GLFW.glfwGetWindowAttrib(handle(), org.lwjgl.glfw.GLFW.GLFW_DECORATED) == org.lwjgl.glfw.GLFW.GLFW_FALSE), "the fullscreen window has no border");
		int[] monitor = ctx.computeOnClient(mc -> {
			var m = mc.getWindow().findBestMonitor();
			return new int[] {m.getCurrentMode().getWidth(), m.getCurrentMode().getHeight()};
		});
		int[] full = ctx.computeOnClient(mc -> size());
		check(full[0] == monitor[0] && full[1] == monitor[1], "the window covers the monitor (" + full[0] + "x" + full[1] + " on " + monitor[0] + "x" + monitor[1] + ")");
		ctx.takeScreenshot("stellar-borderless-fullscreen");

		ctx.runOnClient(mc -> mc.getWindow().toggleFullScreen());
		ctx.waitTicks(20);
		check(ctx.computeOnClient(mc -> !mc.getWindow().isFullscreen()), "fullscreen ended");
		check(ctx.computeOnClient(mc -> org.lwjgl.glfw.GLFW.glfwGetWindowAttrib(handle(), org.lwjgl.glfw.GLFW.GLFW_DECORATED) == org.lwjgl.glfw.GLFW.GLFW_TRUE), "the border is back");
		int[] after = ctx.computeOnClient(mc -> size());
		check(after[0] == before[0] && after[1] == before[1], "the window is its old size again (" + after[0] + "x" + after[1] + ", was " + before[0] + "x" + before[1] + ")");
		ctx.takeScreenshot("stellar-borderless-windowed");

		// Off: vanilla's exclusive fullscreen.
		ctx.runOnClient(mc -> com.stellarclient.module.Modules.BORDERLESS.setEnabled(false));
		ctx.runOnClient(mc -> mc.getWindow().toggleFullScreen());
		ctx.waitTicks(20);
		check(ctx.computeOnClient(mc -> org.lwjgl.glfw.GLFW.glfwGetWindowMonitor(handle()) != 0L), "with Borderless Fullscreen off, fullscreen is exclusive");
		ctx.runOnClient(mc -> mc.getWindow().toggleFullScreen());
		ctx.waitTicks(20);
		ctx.runOnClient(mc -> com.stellarclient.module.Modules.BORDERLESS.setEnabled(true));
		check(ctx.computeOnClient(mc -> !mc.getWindow().isFullscreen() && org.lwjgl.glfw.GLFW.glfwGetWindowMonitor(handle()) == 0L), "back to a normal window");
		System.out.println("[Stellar] Borderless fullscreen: all checks passed");
		*///?}
	}

	//? if <26.1 {
	/*/^* The game window: on 1.21.x the OpenGL context is the window, so this needs no version-specific getter. ^/
	private static long handle() {
		return org.lwjgl.glfw.GLFW.glfwGetCurrentContext();
	}

	private static int[] size() {
		int[] w = new int[1], h = new int[1];
		org.lwjgl.glfw.GLFW.glfwGetWindowSize(handle(), w, h);
		return new int[] {w[0], h[0]};
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError("Borderless fullscreen: " + what);
		System.out.println("[Stellar] ok: " + what);
	}
	*///?}
}
//?}
