//? if <1.21.9 {
/*package com.stellarclient.compat;

// Minecraft's text input manager (26.1, SDL text input and IME) for older Minecraft, where typed characters
// always arrive: nothing to switch on or off.
public final class TextInput {
	public static final TextInput INSTANCE = new TextInput();

	private TextInput() {
	}

	public void startTextInput(Object owner) {
	}

	public void stopTextInput(Object owner) {
	}

	public void setTextInputArea(int x0, int y0, int x1, int y1) {
	}
}
*///?}
