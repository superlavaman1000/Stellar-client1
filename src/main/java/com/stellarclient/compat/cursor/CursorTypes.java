package com.stellarclient.compat.cursor;

//? if >=1.21.6 && <1.21.9 {
/*// The cursor shapes Stellar uses, before 1.21.9 (see CursorType). 1.21.9's requestCursor picks the
// cursor for one frame; here a screen calls beginFrame / request / endFrame itself (UiScreen does).
import org.lwjgl.glfw.GLFW;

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
*///?} else if =1.21.5 {
/*// 1.21.5 stand-in for 26.3's CursorTypes (see CursorType).
public final class CursorTypes {
	public static final CursorType ARROW = new CursorType("arrow");
	public static final CursorType IBEAM = new CursorType("ibeam");
	public static final CursorType CROSSHAIR = new CursorType("crosshair");
	public static final CursorType POINTING_HAND = new CursorType("pointing_hand");
	public static final CursorType RESIZE_NS = new CursorType("resize_ns");
	public static final CursorType RESIZE_EW = new CursorType("resize_ew");
	public static final CursorType RESIZE_ALL = new CursorType("resize_all");
	public static final CursorType NOT_ALLOWED = new CursorType("not_allowed");

	private CursorTypes() {
	}
}
*///?} else if =1.21.4 {
/*// 1.21.9's CursorTypes for older Minecraft (GLFW standard cursor shapes).
public final class CursorTypes {
	public static final CursorType ARROW = new CursorType(0x00036001);
	public static final CursorType IBEAM = new CursorType(0x00036002);
	public static final CursorType CROSSHAIR = new CursorType(0x00036003);
	public static final CursorType POINTING_HAND = new CursorType(0x00036004);
	public static final CursorType RESIZE_EW = new CursorType(0x00036005);
	public static final CursorType RESIZE_NS = new CursorType(0x00036006);
	public static final CursorType RESIZE_ALL = new CursorType(0x00036009);
	public static final CursorType NOT_ALLOWED = new CursorType(0x0003600A);

	private CursorTypes() {
	}
}
*///?}
