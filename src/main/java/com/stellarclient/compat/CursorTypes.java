package com.stellarclient.compat;

//? if =1.21.2 {
/*// See CursorType: every cursor is the default one on 1.21.2.
public final class CursorTypes {
	public static final CursorType ARROW = CursorType.DEFAULT;
	public static final CursorType IBEAM = CursorType.DEFAULT;
	public static final CursorType CROSSHAIR = CursorType.DEFAULT;
	public static final CursorType POINTING_HAND = CursorType.DEFAULT;
	public static final CursorType RESIZE_NS = CursorType.DEFAULT;
	public static final CursorType RESIZE_EW = CursorType.DEFAULT;
	public static final CursorType RESIZE_ALL = CursorType.DEFAULT;
	public static final CursorType NOT_ALLOWED = CursorType.DEFAULT;

	private CursorTypes() {
	}

	// GuiGraphics.requestCursor: 1.21.2 has no cursor shapes, so this does nothing.
	public static void request(Object graphics, CursorType type) {
	}
}
*///?}
