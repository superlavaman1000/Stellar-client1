package com.stellarclient.compat;

//? if =1.21.5 {
/*// 26.1's net.minecraft.client.multiplayer.chat.GuiMessageSource (where a chat line came from). Before 26.1 the
// chat mixin works it out from the message tag.
public enum GuiMessageSource {
	PLAYER,
	SYSTEM_SERVER,
	SYSTEM_CLIENT
}
*///?}
