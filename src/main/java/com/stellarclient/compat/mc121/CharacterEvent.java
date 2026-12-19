package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// 26.3's typed character; 1.21 passes (char, modifiers).
public record CharacterEvent(int codepoint) {
	public String codepointAsString() {
		return Character.toString(codepoint);
	}

	public boolean isAllowedChatCharacter() {
		return net.minecraft.util.StringUtil.isAllowedChatCharacter((char) codepoint);
	}
}
*///?}
