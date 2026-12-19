//? if <1.21.9 && !=1.21.2 {
/*package com.stellarclient.compat.input;

// 1.21.9's KeyEvent for older Minecraft: key is the GLFW key code, keycode the GLFW scancode.
public record KeyEvent(int key, int keycode, int modifiers) implements InputWithModifiers {
	@Override
	public int input() {
		return key;
	}

	@Override
	public int shortcutKey() {
		return key;
	}

	public int scancode() {
		return keycode;
	}
}
*///?}
