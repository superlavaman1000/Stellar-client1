package com.stellarclient.compat.input;

//? if =1.21.5 {
/*// 1.21.5 stand-in for 26.3's MouseButtonEvent: what 1.21.5 passes as mouseClicked(x, y, button).
public record MouseButtonEvent(double x, double y, MouseButtonInfo buttonInfo) implements InputWithModifiers {
	public MouseButtonEvent(double x, double y, int button) {
		this(x, y, new MouseButtonInfo(button, 0));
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
