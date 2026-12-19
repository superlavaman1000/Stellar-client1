package com.stellarclient.compat;
//? if =1.21.4 {
/*public final class TextInput {
	public static final TextInput INSTANCE = new TextInput();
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

//? if =1.21.2 {
/*// Minecraft.textInputManager(): newer versions tell the OS where text input is (IME). 1.21.2 has no such
// manager, so these calls do nothing.
public final class TextInput {
	public static final TextInput INSTANCE = new TextInput();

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
