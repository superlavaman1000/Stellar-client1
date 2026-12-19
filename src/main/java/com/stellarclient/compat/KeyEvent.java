package com.stellarclient.compat;

//? if =1.21.2 {
/*// Minecraft 1.21.9's KeyEvent for 1.21.2 (GLFW key, scancode, modifiers).
public record KeyEvent(int key, int keycode, int modifiers) implements InputWithModifiers {
	@Override
	public int input() {
		return key;
	}

	// The name the 1.21.6 stand-in (and code written for it) uses for the scancode.
	public int scancode() {
		return keycode;
	}
}
*///?}
