package com.stellarclient.compat.cursor;

//? if =1.21.5 {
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
