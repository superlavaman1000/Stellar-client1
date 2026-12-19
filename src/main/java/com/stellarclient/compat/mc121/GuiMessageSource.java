package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.minecraft.client.GuiMessageTag;

// 26.3 tells chat messages from players and from the system apart; 1.21 only has the message's tag.
public enum GuiMessageSource {
	PLAYER,
	SYSTEM;

	// System messages carry the "System" or "Single-Player" tag on 1.21; player chat has none or a trust tag.
	public static GuiMessageSource of(GuiMessageTag tag) {
		if (tag == null || tag.logTag() == null) return PLAYER;
		return tag.equals(GuiMessageTag.system()) || tag.equals(GuiMessageTag.systemSinglePlayer()) ? SYSTEM : PLAYER;
	}
}
*///?}
