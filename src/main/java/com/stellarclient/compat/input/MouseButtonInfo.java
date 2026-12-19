//? if <1.21.9 && !=1.21.2 {
/*package com.stellarclient.compat.input;

// 1.21.9's MouseButtonInfo for older Minecraft.
public record MouseButtonInfo(int button, int modifiers) implements InputWithModifiers {
	@Override
	public int input() {
		return button;
	}
}
*///?}
