package com.stellarclient.streamer;

import com.stellarclient.module.Modules;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;

/** Applies Streamer Mode to chat: drops private messages and masks names, IPs and emails. */
public final class StreamerChat {
	private StreamerChat() {
	}

	public static void register() {
		ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signed, sender, bound, received) -> {
			StreamerModule s = Modules.STREAMER;
			if (!s.enabled) return true;
			if (s.hidesMessages() && bound != null && (bound.chatType().is(ChatType.MSG_COMMAND_INCOMING) || bound.chatType().is(ChatType.MSG_COMMAND_OUTGOING))) {
				return false;
			}
			if (!s.rewrites()) return true;
			Component cleaned = s.clean(message);
			if (cleaned == message) return true;
			// Player chat can't be edited in place, so show the cleaned copy instead.
			Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(cleaned);
			return false;
		});
		ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
			StreamerModule s = Modules.STREAMER;
			return overlay || !s.hidesMessages() || !s.looksLikeWhisper(message);
		});
		ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) -> Modules.STREAMER.clean(message));
	}
}
