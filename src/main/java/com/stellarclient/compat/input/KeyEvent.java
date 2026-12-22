package com.stellarclient.compat.input;

//? if >=1.21.6 && <1.21.9 {
/*// A key press before 1.21.9 (see InputWithModifiers): key is the GLFW key code, scancode the platform scancode.
public record KeyEvent(int key, int scancode, int modifiers) implements InputWithModifiers {
	@Override
	public int input() {
		return key;
	}

	// 26.3 calls the second value keycode
	public int keycode() {
		return scancode;
	}

	// Sends the press to a screen (26.3: screen.keyPressed(event))
	public static boolean press(net.minecraft.client.gui.screens.Screen screen, KeyEvent e) {
		return screen.keyPressed(e.key, e.scancode, e.modifiers);
	}
}
*///?} else if =1.21.5 {
/*// 1.21.5 stand-in for 26.3's KeyEvent: what 1.21.5 passes as keyPressed(keyCode, scanCode, modifiers).
public record KeyEvent(int key, int keycode, int modifiers) implements InputWithModifiers {
	@Override
	public int input() {
		return key;
	}
}
*///?} else if =1.21.4 {
/*// 1.21.9's KeyEvent for older Minecraft: key is the GLFW key code, keycode the GLFW scancode.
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
