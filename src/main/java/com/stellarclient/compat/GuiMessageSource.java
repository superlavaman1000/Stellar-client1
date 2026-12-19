package com.stellarclient.compat;

// Before 26.1 a chat line doesn't say where it came from. This stand-in tells player chat (signed, or tagged as
// player chat) from system messages, so Stellar's chat tabs and filters work the same. build.gradle points
// net.minecraft.client.multiplayer.chat.GuiMessageSource here for those families.
//? if <26.1 {
/*import net.minecraft.client.GuiMessageTag;
import net.minecraft.network.chat.MessageSignature;

public enum GuiMessageSource {
	PLAYER,
	SYSTEM_SERVER,
	SYSTEM_CLIENT;

	public static GuiMessageSource of(MessageSignature signature, GuiMessageTag tag) {
		if (signature != null) return PLAYER;
		if (tag != null && (tag.equals(GuiMessageTag.chatNotSecure()) || tag.equals(GuiMessageTag.chatModified("")) || tag.logTag() != null
			&& (tag.logTag().equals("Not Secure") || tag.logTag().equals("Modified")))) return PLAYER;
		return tag == null || tag.equals(GuiMessageTag.system()) ? SYSTEM_SERVER : SYSTEM_CLIENT;
	}
}
*///?}
