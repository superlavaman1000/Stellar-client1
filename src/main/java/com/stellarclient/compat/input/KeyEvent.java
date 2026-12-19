package com.stellarclient.compat.input;

//? if =1.21.5 {
/*// 1.21.5 stand-in for 26.3's KeyEvent: what 1.21.5 passes as keyPressed(keyCode, scanCode, modifiers).
public record KeyEvent(int key, int keycode, int modifiers) implements InputWithModifiers {
	@Override
	public int input() {
		return key;
	}
}
*///?}
