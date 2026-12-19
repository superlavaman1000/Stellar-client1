package com.stellarclient.compat;

//? if =1.21.5 {
/*// 26.3 turns the window's text input (and the IME box position) on and off per text field; 1.21.5 always delivers
// typed characters and has no IME area to place, so these do nothing.
public final class TextInputManager {
	static final TextInputManager INSTANCE = new TextInputManager();

	private TextInputManager() {
	}

	public void startTextInput(Object owner) {
	}

	public void stopTextInput(Object owner) {
	}

	public void setTextInputArea(int x0, int y0, int x1, int y1) {
	}
}
*///?}
