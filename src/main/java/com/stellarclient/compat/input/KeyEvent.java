//? if >=1.21.6 && <1.21.9 {
/*package com.stellarclient.compat.input;

// A key press before 1.21.9 (see InputWithModifiers): key is the GLFW key code, scancode the platform scancode.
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
*///?} else if =1.21.4 {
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
