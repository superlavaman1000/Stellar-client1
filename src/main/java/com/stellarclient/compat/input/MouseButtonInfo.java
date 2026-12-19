package com.stellarclient.compat.input;

//? if =1.21.5 {
/*// 1.21.5 stand-in for 26.3's MouseButtonInfo.
public record MouseButtonInfo(int button, int modifiers) implements InputWithModifiers {
	@Override
	public int input() {
		return button;
	}
}
*///?} else if =1.21.4 {
/*// 1.21.9's MouseButtonInfo for older Minecraft.
public record MouseButtonInfo(int button, int modifiers) implements InputWithModifiers {
	@Override
	public int input() {
		return button;
	}
}
*///?}
