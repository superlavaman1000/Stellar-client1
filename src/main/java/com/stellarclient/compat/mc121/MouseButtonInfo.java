package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// 26.3's mouse button and modifiers.
public record MouseButtonInfo(int button, int modifiers) implements InputWithModifiers {
	@Override
	public int input() {
		return button;
	}
}
*///?}
