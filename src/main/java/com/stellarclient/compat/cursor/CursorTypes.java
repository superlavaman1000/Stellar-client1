package com.stellarclient.compat.cursor;

// The cursor shapes Stellar uses, before 1.21.9 (see CursorType). 1.21.9's GuiGraphics.requestCursor picks the
// cursor for one frame; here a screen calls beginFrame / request / endFrame itself (UiScreen does).
//? if <1.21.9 {
/*import org.lwjgl.glfw.GLFW;

public final class CursorTypes {
	public static final CursorType ARROW = new CursorType("arrow", GLFW.GLFW_ARROW_CURSOR);
	public static final CursorType IBEAM = new CursorType("ibeam", GLFW.GLFW_IBEAM_CURSOR);
	public static final CursorType CROSSHAIR = new CursorType("crosshair", GLFW.GLFW_CROSSHAIR_CURSOR);
	public static final CursorType POINTING_HAND = new CursorType("pointing_hand", GLFW.GLFW_POINTING_HAND_CURSOR);
	public static final CursorType RESIZE_NS = new CursorType("resize_ns", GLFW.GLFW_RESIZE_NS_CURSOR);
	public static final CursorType RESIZE_EW = new CursorType("resize_ew", GLFW.GLFW_RESIZE_EW_CURSOR);
	public static final CursorType RESIZE_ALL = new CursorType("resize_all", GLFW.GLFW_RESIZE_ALL_CURSOR);
	public static final CursorType NOT_ALLOWED = new CursorType("not_allowed", GLFW.GLFW_NOT_ALLOWED_CURSOR);

	private static CursorType pending = CursorType.DEFAULT;
	private static CursorType shown = CursorType.DEFAULT;

	private CursorTypes() {
	}

	public static void beginFrame() {
		pending = CursorType.DEFAULT;
	}

	public static void request(CursorType type) {
		pending = type == null ? CursorType.DEFAULT : type;
	}

	public static void endFrame() {
		if (pending != shown) {
			shown = pending;
			shown.select();
		}
	}

	// Back to the normal cursor (a screen closed)
	public static void reset() {
		pending = CursorType.DEFAULT;
		endFrame();
	}
}
*///?}
