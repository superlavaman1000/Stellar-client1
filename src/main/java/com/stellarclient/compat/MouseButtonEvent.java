package com.stellarclient.compat;

//? if =1.21.2 {
/*// Minecraft 1.21.9's MouseButtonEvent for 1.21.2. 1.21.2's mouse callbacks have no modifiers; they are read
// from the keyboard when the event is made.
public record MouseButtonEvent(double x, double y, int button, int modifiers) implements InputWithModifiers {
	public MouseButtonEvent(double x, double y, int button) {
		this(x, y, button, currentModifiers());
	}

	// As the 1.21.6 stand-in's factory, so code shared with it builds here too.
	public static MouseButtonEvent of(double x, double y, int button) {
		return new MouseButtonEvent(x, y, button);
	}

	@Override
	public int input() {
		return button;
	}

	public static int currentModifiers() {
		long w = net.minecraft.client.Minecraft.getInstance().getWindow().getWindow();
		int m = 0;
		if (down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT) || down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT)) m |= org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT;
		if (down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL) || down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_CONTROL)) m |= org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL;
		if (down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT) || down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_ALT)) m |= org.lwjgl.glfw.GLFW.GLFW_MOD_ALT;
		if (down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SUPER) || down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SUPER)) m |= org.lwjgl.glfw.GLFW.GLFW_MOD_SUPER;
		return m;
	}

	private static boolean down(long window, int key) {
		return com.mojang.blaze3d.platform.InputConstants .isKeyDown(window, key);
	}
}
*///?}
