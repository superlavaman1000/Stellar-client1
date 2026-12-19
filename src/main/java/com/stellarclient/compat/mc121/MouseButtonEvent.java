package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// 26.3's mouse click; 1.21 passes (x, y, button). Modifiers come from the keyboard state.
public record MouseButtonEvent(double x, double y, MouseButtonInfo buttonInfo) implements InputWithModifiers {
	public MouseButtonEvent(double x, double y, int button) {
		this(x, y, new MouseButtonInfo(button, currentModifiers()));
	}

	@Override
	public int input() {
		return button();
	}

	public int button() {
		return buttonInfo.button();
	}

	@Override
	public int modifiers() {
		return buttonInfo.modifiers();
	}

	public static int currentModifiers() {
		long w = net.minecraft.client.Minecraft.getInstance().getWindow().getWindow();
		int m = 0;
		if (down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT) || down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT)) m |= org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT;
		if (down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL) || down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_CONTROL)) m |= org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL;
		if (down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT) || down(w, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_ALT)) m |= org.lwjgl.glfw.GLFW.GLFW_MOD_ALT;
		return m;
	}

	private static boolean down(long window, int key) {
		return org.lwjgl.glfw.GLFW.glfwGetKey(window, key) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
	}
}
*///?}
