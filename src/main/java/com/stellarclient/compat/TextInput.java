package com.stellarclient.compat;

//? if <1.21.9 {
/*// Minecraft.textInputManager(): newer versions tell the OS where text input is (IME, SDL text input). Older
// versions have no such manager and typed characters always arrive, so these calls do nothing.
public final class TextInput {
	public static final TextInput INSTANCE = new TextInput();
	// Read by the game tests (by reflection, as 26.x TextInputManager.textInputEnabled): always on here.
	private boolean textInputEnabled = true;

	private TextInput() {
	}

	public void startTextInput() {
	}

	public void stopTextInput() {
	}

	public void startTextInput(Object owner) {
	}

	public void stopTextInput(Object owner) {
	}

	public void setTextInputArea(int x0, int y0, int x1, int y1) {
	}
}
*///?}
