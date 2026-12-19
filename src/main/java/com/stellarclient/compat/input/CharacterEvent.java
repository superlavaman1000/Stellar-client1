package com.stellarclient.compat.input;

// A typed character before 1.21.9 (see InputWithModifiers).
//? if <1.21.9 {
/*import net.minecraft.util.StringUtil;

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
