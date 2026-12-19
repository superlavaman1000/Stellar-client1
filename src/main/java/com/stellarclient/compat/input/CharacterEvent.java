//? if >=1.21.6 && <1.21.9 {
/*package com.stellarclient.compat.input;

// A typed character before 1.21.9 (see InputWithModifiers).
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
*///?} else if =1.21.4 {
/*package com.stellarclient.compat.input;

import net.minecraft.util.StringUtil;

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
