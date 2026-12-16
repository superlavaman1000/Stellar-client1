package com.stellarclient.chat;

import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;

/**
 * Sends the messages of Auto Text and Auto GG. Everything goes through {@link #send}: exactly one chat
 * line or one command per call, never a sequence.
 */
public final class ChatMacros {
	/** The longest chat line or command a server accepts. */
	public static final int MAX_LENGTH = 256;
	/** What was sent, newest last (the game test reads it). */
	private static final List<String> SENT = new ArrayList<>();
	private static int sentCount;

	private ChatMacros() {
	}

	public static void register() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) Modules.AUTO_GG.onSystemMessage(message.getString());
		});
	}

	/** A message as it will be sent: one line, trimmed, at most {@link #MAX_LENGTH} characters. */
	public static String clean(String text) {
		if (text == null) return "";
		String one = text.replaceAll("[\\r\\n\\u0000-\\u001f\\u007f\\u00a7]", " ").trim();
		return one.length() > MAX_LENGTH ? one.substring(0, MAX_LENGTH) : one;
	}

	/** Sends one chat message, or one command when it starts with "/". False when it can't be sent here. */
	public static boolean send(Minecraft mc, String text) {
		String line = clean(text);
		if (line.isEmpty() || line.equals("/") || mc.player == null || mc.getConnection() == null) return false;
		if (line.startsWith("/")) mc.getConnection().sendCommand(line.substring(1));
		else mc.getConnection().sendChat(line);
		SENT.add(line);
		sentCount++;
		if (SENT.size() > 50) SENT.removeFirst();
		return true;
	}

	/** For the game test: how many messages have been sent. */
	public static int sentCount() {
		return sentCount;
	}

	/** For the game test: the last message sent, or null. */
	public static String lastSent() {
		return SENT.isEmpty() ? null : SENT.getLast();
	}
}
