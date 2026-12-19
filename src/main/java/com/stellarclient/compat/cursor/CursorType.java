package com.stellarclient.compat.cursor;

// Mouse cursor shapes before 1.21.9, which has none of its own: a GLFW standard cursor, made the first time it
// is shown. build.gradle points com.mojang.blaze3d.platform.cursor here for those families.
//? if <1.21.9 {
/*import net.minecraft.client.Minecraft;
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
*///?}
