package com.stellarclient.compat.input;

// A key press before 1.21.9 (see InputWithModifiers): key is the GLFW key code, scancode the platform scancode.
//? if <1.21.9 {
/*public record KeyEvent(int key, int scancode, int modifiers) implements InputWithModifiers {
	@Override
	public int input() {
		return key;
	}

	// 26.3 calls the second value keycode
	public int keycode() {
		return scancode;
	}
}
*///?}
