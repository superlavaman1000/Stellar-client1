//? if >=1.21.6 && <1.21.9 {
/*package com.stellarclient.compat.input;

// A mouse click before 1.21.9 (see InputWithModifiers).
public record MouseButtonEvent(double x, double y, MouseButtonInfo buttonInfo) implements InputWithModifiers {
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
*///?} else if =1.21.4 {
/*package com.stellarclient.compat.input;

import com.mojang.blaze3d.platform.InputConstants;

// 1.21.9's MouseButtonEvent for older Minecraft. Old Minecraft passes no modifiers with a click, so they are
// read from the keyboard when the event is made.
public record MouseButtonEvent(double x, double y, MouseButtonInfo buttonInfo) implements InputWithModifiers {
	public MouseButtonEvent(double x, double y, int button) {
		this(x, y, new MouseButtonInfo(button, currentModifiers()));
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

	public static int currentModifiers() {
		int m = 0;
		if (InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT)) m |= 1;
		if (InputConstants.isKeyDown(InputConstants.KEY_LCONTROL) || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL)) m |= 2;
		if (InputConstants.isKeyDown(InputConstants.KEY_LALT) || InputConstants.isKeyDown(InputConstants.KEY_RALT)) m |= 4;
		if (InputConstants.isKeyDown(InputConstants.KEY_LWIN) || InputConstants.isKeyDown(InputConstants.KEY_RWIN)) m |= 8;
		return m;
	}
}
*///?}
