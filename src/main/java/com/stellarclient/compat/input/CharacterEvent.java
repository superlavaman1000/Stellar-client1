package com.stellarclient.compat.input;

//? if >=1.21.6 && <1.21.9 {
/*// A typed character before 1.21.9 (see InputWithModifiers).
import net.minecraft.util.StringUtil;

public record CharacterEvent(int codepoint, int modifiers) {
	public CharacterEvent(int codepoint) {
		this(codepoint, 0);
	}

	public String codepointAsString() {
		return Character.toString(codepoint);
	}

	public boolean isAllowedChatCharacter() {
		return StringUtil.isAllowedChatCharacter((char) codepoint);
	}
}
*///?} else if =1.21.5 {
/*import net.minecraft.util.StringUtil;

// 1.21.5 stand-in for 26.3's CharacterEvent: what 1.21.5 passes as charTyped(codePoint, modifiers).
public record CharacterEvent(int codepoint) {
	public CharacterEvent(char codePoint, int modifiers) {
		this((int) codePoint);
	}

	public String codepointAsString() {
		return Character.toString(codepoint);
	}

	public boolean isAllowedChatCharacter() {
		return codepoint <= 0xFFFF && StringUtil.isAllowedChatCharacter((char) codepoint);
	}
}
*///?} else if =1.21.4 {
/*import net.minecraft.util.StringUtil;

// 1.21.9's CharacterEvent for older Minecraft.
public record CharacterEvent(int codepoint, int modifiers) {
	public CharacterEvent(int codepoint) {
		this(codepoint, 0);
	}

	public String codepointAsString() {
		return Character.toString(codepoint);
	}

	public boolean isAllowedChatCharacter() {
		return StringUtil.isAllowedChatCharacter((char) codepoint);
	}
}
*///?}
