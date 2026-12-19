//? if <1.21.9 {
/*package com.stellarclient.compat;

// Minecraft's text input manager (26.1, SDL text input and IME) for older Minecraft, where typed characters
// always arrive: nothing to switch on or off.
public final class TextInput {
	public static final TextInput INSTANCE = new TextInput();
	// Read by the game tests (by reflection, as 26.x's TextInputManager.textInputEnabled): always on here.
	private boolean textInputEnabled = true;

	private TextInput() {
	}

	public void startTextInput(Object owner) {
	}

	public void startTextInput() {
	}

	public void stopTextInput() {
	}

	public void stopTextInput(Object owner) {
	}

	public void setTextInputArea(int x0, int y0, int x1, int y1) {
	}
}
*///?}
