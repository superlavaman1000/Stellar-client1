package com.stellarclient.data;

import com.google.gson.JsonObject;
import java.net.URI;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * Community links from data/links.json, so the Discord invite can change without a new release.
 * Only real Discord invites are accepted; with none set, the Discord buttons stay hidden.
 */
public final class Links {
	private static String discord = "";

	private Links() {
	}

	public static void load() {
		StellarData.load("links.json", Links::read);
	}

	public static void read(JsonObject json) {
		String d = json.has("discord") && json.get("discord").isJsonPrimitive() ? json.get("discord").getAsString().trim() : "";
		discord = isDiscordInvite(d) ? d : "";
	}

	static boolean isDiscordInvite(String url) {
		return url.matches("https://(discord\\.gg|discord\\.com/invite)/[A-Za-z0-9-]{2,32}");
	}

	public static boolean hasDiscord() {
		return !discord.isEmpty();
	}

	public static String discord() {
		return discord;
	}

	/** Opens the Discord invite through Minecraft's "Open this link?" screen. */
	public static void openDiscord(Screen parent) {
		if (!hasDiscord()) return;
		ConfirmLinkScreen.confirmLinkNow(parent, URI.create(discord), true);
	}

	/** For tests: set the invite directly. */
	public static void setDiscordForTest(String url) {
		discord = url == null || !isDiscordInvite(url) ? "" : url;
	}
}
