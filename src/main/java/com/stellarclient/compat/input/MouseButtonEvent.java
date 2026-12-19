package com.stellarclient.compat.input;

// A mouse click before 1.21.9 (see InputWithModifiers).
//? if <1.21.9 {
/*public record MouseButtonEvent(double x, double y, MouseButtonInfo buttonInfo) implements InputWithModifiers {
	// A click from vanilla's (x, y, button) callbacks, with the modifier keys held right now
	public static MouseButtonEvent of(double x, double y, int button) {
		return new MouseButtonEvent(x, y, new MouseButtonInfo(button, InputWithModifiers.currentModifiers()));
	}

	@Override
	public int input() {
		return button();
	}

	public int button() {
		return buttonInfo.button();
	}

	@Override
	public int modifiers() {
		return buttonInfo.modifiers();
	}
}
*///?}
