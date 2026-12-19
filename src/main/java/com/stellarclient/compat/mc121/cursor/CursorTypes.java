package com.stellarclient.compat.mc121.cursor;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import org.lwjgl.glfw.GLFW;

// 26.3's cursor list, as GLFW standard cursors.
public final class CursorTypes {
	private CursorTypes() {
	}

	public static final CursorType ARROW = CursorType.DEFAULT;
	public static final CursorType IBEAM = new CursorType(GLFW.GLFW_IBEAM_CURSOR);
	public static final CursorType CROSSHAIR = new CursorType(GLFW.GLFW_CROSSHAIR_CURSOR);
	public static final CursorType POINTING_HAND = new CursorType(GLFW.GLFW_HAND_CURSOR);
	public static final CursorType RESIZE_NS = new CursorType(GLFW.GLFW_VRESIZE_CURSOR);
	public static final CursorType RESIZE_EW = new CursorType(GLFW.GLFW_HRESIZE_CURSOR);
	public static final CursorType RESIZE_ALL = new CursorType(0x00036009);
	public static final CursorType NOT_ALLOWED = new CursorType(0x0003600A);
}
*///?}
