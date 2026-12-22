package com.stellarclient.compat.cursor;

//? if >=1.21.6 && <1.21.9 {
/*// Mouse cursor shapes before 1.21.9, which has none of its own: a GLFW standard cursor, made the first time it
// is shown. build.gradle points com.mojang.blaze3d.platform.cursor here for those families.
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class CursorType {
	public static final CursorType DEFAULT = new CursorType("default", 0);
	private final String name;
	private final int shape;
	private long handle;

	CursorType(String name, int shape) {
		this.name = name;
		this.shape = shape;
	}

	public void select() {
		if (shape != 0 && handle == 0) handle = GLFW.glfwCreateStandardCursor(shape);
		GLFW.glfwSetCursor(Minecraft.getInstance().getWindow().getWindow(), handle);
	}

	@Override
	public String toString() {
		return name;
	}
}
*///?} else if =1.21.5 {
/*// 1.21.5 has no cursor shapes for screens (added in 1.21.9): a stand-in so requestCursor calls compile; they do nothing.
public final class CursorType {
	final String name;

	CursorType(String name) {
		this.name = name;
	}

	@Override
	public String toString() {
		return name;
	}
}
*///?} else if =1.21.4 {
/*import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

// Minecraft before 1.21.9 has no cursor shapes: this stands in for 1.21.9's CursorType with GLFW's standard
// cursors. A screen requests a shape while it draws; after the screen is drawn the shape is set (the arrow
// when nothing asked for one), the same per-frame behaviour as GuiGraphics.requestCursor on 1.21.9.
public final class CursorType {
	private static CursorType requested;
	private static CursorType shown;
	private static boolean hooked;

	private final int shape;
	private long handle;
	private boolean created;

	CursorType(int shape) {
		this.shape = shape;
	}

	// Stands in for GuiGraphics.requestCursor.
	public static void request(CursorType type) {
		requested = type;
		if (!hooked) {
			hooked = true;
			var current = Minecraft.getInstance().gui.screen();
			if (current != null) ScreenEvents.afterRender(current).register((s, g, mx, my, a) -> endFrame());
			ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> ScreenEvents.afterRender(screen).register((s, g, mx, my, a) -> endFrame()));
			ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> ScreenEvents.remove(screen).register(s -> {
				requested = null;
				endFrame();
			}));
		}
	}

	private static void endFrame() {
		CursorType want = requested != null ? requested : CursorTypes.ARROW;
		requested = null;
		if (want == shown) return;
		shown = want;
		long window = Minecraft.getInstance().getWindow().getWindow();
		GLFW.glfwSetCursor(window, want == CursorTypes.ARROW ? 0L : want.handle());
	}

	private long handle() {
		if (!created) {
			created = true;
			handle = GLFW.glfwCreateStandardCursor(shape);
		}
		return handle;
	}
}
*///?}
