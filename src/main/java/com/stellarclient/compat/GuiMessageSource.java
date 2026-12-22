package com.stellarclient.compat;

// Before 26.1 a chat line doesn't say where it came from. This stand-in tells player chat (signed, or tagged as
// player chat) from system messages, so Stellar's chat tabs and filters work the same. build.gradle points
// net.minecraft.client.multiplayer.chat.GuiMessageSource here for those families.
//? if =1.21.5 {
/*// 26.1's net.minecraft.client.multiplayer.chat.GuiMessageSource (where a chat line came from). Before 26.1 the
// chat mixin works it out from the message tag.
public enum GuiMessageSource {
	PLAYER,
	SYSTEM_SERVER,
	SYSTEM_CLIENT
}
*///?} else if =1.21.2 {
/*import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.MessageSignature;

// Where a chat message came from. Newer versions pass this along; 1.21.2 is told from the message: a signed
// message or one tagged as unsigned player chat is a player's, the rest is from the server or the game.
public enum GuiMessageSource {
	PLAYER, SYSTEM_SERVER, SYSTEM_CLIENT;

	public static GuiMessageSource of(MessageSignature signature, GuiMessageTag tag) {
		if (signature != null) return PLAYER;
		if (tag == null) return SYSTEM_CLIENT;
		String log = tag.logTag();
		if ("Not Secure".equals(log) || "Modified".equals(log) || "Chat Error".equals(log)) return PLAYER;
		return SYSTEM_SERVER;
	}
}
*///?} else if =1.21.6 {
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
