package com.stellarclient.compat;

//? if =1.21.2 {
/*// Minecraft 1.21.9's CharacterEvent for 1.21.2 (a typed character and the modifiers).
public record CharacterEvent(int codepoint, int modifiers) {
	public CharacterEvent(char c, int modifiers) {
		this((int) c, modifiers);
	}

	public String codepointAsString() {
		return Character.toString(codepoint);
	}

	public boolean isAllowedChatCharacter() {
		return net.minecraft.util.StringUtil.isAllowedChatCharacter((char) codepoint);
	}
}
*///?}
