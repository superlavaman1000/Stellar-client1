package com.stellarclient.compat.input;

//? if =1.21.5 {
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
*///?}
