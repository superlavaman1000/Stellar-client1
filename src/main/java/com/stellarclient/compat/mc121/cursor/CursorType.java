package com.stellarclient.compat.mc121.cursor;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// 26.3's mouse cursor shapes; on 1.21 they are GLFW standard cursors set on the window.
public final class CursorType {
	public static final CursorType DEFAULT = new CursorType(0);
	final int shape;
	private long handle;

	CursorType(int shape) {
		this.shape = shape;
	}

	long handle() {
		if (shape == 0) return 0L;
		if (handle == 0L) handle = org.lwjgl.glfw.GLFW.glfwCreateStandardCursor(shape);
		return handle;
	}

	private static CursorType applied = DEFAULT;

	// Sets the window's cursor (only when it changes).
	public static void apply(CursorType type) {
		if (type == null) type = DEFAULT;
		if (type == applied) return;
		applied = type;
		org.lwjgl.glfw.GLFW.glfwSetCursor(net.minecraft.client.Minecraft.getInstance().getWindow().getWindow(), type.handle());
	}
}
*///?}
