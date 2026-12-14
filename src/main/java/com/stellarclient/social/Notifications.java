package com.stellarclient.social;

import com.google.gson.JsonObject;
import com.stellarclient.StellarClient;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** Social toasts in the bottom-right corner, plus chat lines with clickable [Accept]/[Join] buttons. */
public final class Notifications {
	private static final long SHOW_MS = 5000;
	private static final long SLIDE_MS = 250;

	private record Toast(String title, String body, int color, long at) {
	}

	private static final List<Toast> TOASTS = new ArrayList<>();

	private Notifications() {
	}

	public static void register() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "notifications"), Notifications::render);
	}

	/** Set while a Stellar Social event is being shown, so Do Not Disturb can silence its toasts. */
	private static boolean social;

	public static void toast(String title, String body, int color) {
		if (social && Modules.SOCIAL.doNotDisturb()) return;
		TOASTS.add(new Toast(title, body, color, System.currentTimeMillis()));
		while (TOASTS.size() > 4) TOASTS.removeFirst();
	}

	// ---- social events ----

	public static void onSocial(JsonObject msg) {
		social = true;
		try {
			showSocial(msg);
		} finally {
			social = false;
		}
	}

	private static void showSocial(JsonObject msg) {
		String kind = msg.get("kind").getAsString();
		if (Modules.STREAMER.hidesAlerts() && kind.startsWith("friend_")) return;
		if (Modules.FOCUS.enabled && Modules.FOCUS.muteSocial.get() && (kind.equals("friend_online") || kind.equals("friend_offline"))) return;
		JsonObject who = msg.getAsJsonObject("who");
		String name = who.get("name").getAsString();
		switch (kind) {
			case "friend_online" -> {
				if (Modules.SOCIAL.friendAlerts.get()) toast(name, "is now online", Theme.GOOD);
			}
			case "friend_offline" -> {
				if (Modules.SOCIAL.friendAlerts.get()) toast(name, "went offline", Theme.TEXT_FAINT);
			}
			case "friend_request" -> {
				toast("Friend request", name + " wants to be friends", Theme.CYAN);
				chat(prefix().append(Component.literal(name + " sent you a friend request. ").withStyle(ChatFormatting.WHITE))
					.append(button("Accept", "/stellar friend accept " + name, ChatFormatting.GREEN))
					.append(" ")
					.append(button("Decline", "/stellar friend decline " + name, ChatFormatting.RED)));
			}
			case "friend_accepted" -> toast(name, "accepted your friend request", Theme.GOOD);
			case "party_invite" -> {
				toast("Party invite", name + " invited you to their party", Theme.LAVENDER);
				chat(prefix().append(Component.literal(name + " invited you to their party. ").withStyle(ChatFormatting.WHITE))
					.append(button("Join party", "/stellar party accept " + name, ChatFormatting.GREEN)));
			}
			case "party_joined" -> toast("Party", name + " joined the party", Theme.LAVENDER);
			case "party_left" -> toast("Party", name + " left the party", Theme.TEXT_FAINT);
			case "party_kicked" -> toast("Party", name + " removed you from the party", Theme.BAD);
			case "server_invite" -> {
				String server = msg.get("server").getAsString();
				toast("Server invite", name + " invited you to " + server, Theme.CYAN);
				chat(prefix().append(Component.literal(name + " invited you to " + server + ". ").withStyle(ChatFormatting.WHITE))
					.append(button("Join", "/stellar join " + server, ChatFormatting.AQUA)));
			}
			case "join_request" -> {
				toast("Join request", name + " wants to join you", Theme.CYAN);
				chat(prefix().append(Component.literal(name + " wants to join you. ").withStyle(ChatFormatting.WHITE))
					.append(button("Invite them", "/stellar invite " + name, ChatFormatting.GREEN)));
			}
			case "party_waypoint" -> {
				JsonObject p = msg.getAsJsonObject("point");
				String label = p.get("name").getAsString();
				int x = p.get("x").getAsInt(), y = p.get("y").getAsInt(), z = p.get("z").getAsInt();
				net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
				boolean here = mc.level != null && p.get("server").getAsString().equalsIgnoreCase(String.valueOf(com.stellarclient.config.Profiles.currentKey(mc)))
					&& p.get("dimension").getAsString().equals(com.stellarclient.waypoints.Waypoints.dimension(mc));
				if (here) {
					com.stellarclient.waypoints.Waypoints.add(mc, label + " (" + name + ")", x, y, z);
					toast("Party waypoint", name + " marked " + label, Theme.LAVENDER);
				} else {
					chat(prefix().append(Component.literal(name + " shared \"" + label + "\" on " + p.get("server").getAsString() + ".").withStyle(ChatFormatting.GRAY)));
				}
			}
			case "party_warp" -> {
				String server = msg.get("server").getAsString();
				toast("Party warp", name + " wants you on " + server, Theme.LAVENDER);
				chat(prefix().append(Component.literal(name + " is playing on " + server + ". ").withStyle(ChatFormatting.WHITE))
					.append(button("Join them", "/stellar join " + server, ChatFormatting.AQUA)));
			}
			default -> {
			}
		}
	}

	static void onDirectMessage(SocialClient.Person from, String text) {
		social = true;
		try {
			showDirectMessage(from, text);
		} finally {
			social = false;
		}
	}

	private static void showDirectMessage(SocialClient.Person from, String text) {
		if (Modules.STREAMER.hidesMessages()) {
			toast("New message", "Hidden by Streamer Mode", Theme.LAVENDER);
			return;
		}
		if (Modules.SOCIAL.chatMessages.get()) {
			chat(Component.literal("✉ ").withStyle(ChatFormatting.LIGHT_PURPLE)
				.append(Component.literal(from.name() + ": ").withStyle(ChatFormatting.LIGHT_PURPLE))
				.append(Component.literal(text).withStyle(ChatFormatting.WHITE))
				.append(" ")
				.append(button("Reply", null, ChatFormatting.GRAY, "/stellar msg " + from.name() + " ")));
		} else {
			toast(from.name(), text, Theme.LAVENDER);
		}
	}

	static void onPartyChat(SocialClient.ChatLine line) {
		if (!Modules.SOCIAL.chatMessages.get()) return;
		chat(Component.literal("[Party] ").withStyle(ChatFormatting.DARK_PURPLE)
			.append(Component.literal(line.from() + ": ").withStyle(ChatFormatting.LIGHT_PURPLE))
			.append(Component.literal(line.text()).withStyle(ChatFormatting.WHITE)));
	}

	static void onReply(String message, boolean error) {
		Minecraft mc = Minecraft.getInstance();
		// The Friends screen shows replies itself; elsewhere they go to chat.
		if (mc.gui.screen() instanceof SocialScreen) return;
		chat(prefix().append(Component.literal(message).withStyle(error ? ChatFormatting.RED : ChatFormatting.WHITE)));
	}

	// ---- chat helpers ----

	public static MutableComponent prefix() {
		return Component.literal("Stellar ").withStyle(Style.EMPTY.withColor(Theme.LAVENDER & 0xFFFFFF).withBold(true))
			.append(Component.literal("» ").withStyle(Style.EMPTY.withColor(0x71717A).withBold(false)));
	}

	private static MutableComponent button(String label, String command, ChatFormatting color) {
		return button(label, command, color, null);
	}

	/** A clickable [label] that runs a command, or suggests one when command is null. */
	private static MutableComponent button(String label, String command, ChatFormatting color, String suggest) {
		Style style = Style.EMPTY.withColor(color).withBold(true)
			.withHoverEvent(new HoverEvent.ShowText(Component.literal(command != null ? command : suggest)))
			.withClickEvent(command != null ? new ClickEvent.RunCommand(command) : new ClickEvent.SuggestCommand(suggest));
		return Component.literal("[" + label + "]").withStyle(style);
	}

	/** Whether a toast whose title contains this text is on screen. */
	public static boolean showing(String title) {
		return TOASTS.stream().anyMatch(t -> t.title().contains(title));
	}

	public static void chat(Component message) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		// Stellar's own messages never go through the spam filter.
		com.stellarclient.chat.ChatFilter.bypass = true;
		try {
			mc.gui.hud.getChat().addClientSystemMessage(message);
		} finally {
			com.stellarclient.chat.ChatFilter.bypass = false;
		}
	}

	// ---- drawing ----

	private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (TOASTS.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		long now = System.currentTimeMillis();
		TOASTS.removeIf(t -> now - t.at() > SHOW_MS + SLIDE_MS);
		int h = 26;
		int y = g.guiHeight() - 52 - h;
		for (int i = TOASTS.size() - 1; i >= 0; i--) {
			Toast t = TOASTS.get(i);
			int w = Math.max(150, Math.min(240, Math.max(font.width(t.title()), font.width(t.body())) + 18));
			long age = now - t.at();
			float in = Math.min(1, age / (float) SLIDE_MS);
			float out = age > SHOW_MS ? Math.min(1, (age - SHOW_MS) / (float) SLIDE_MS) : 0;
			float shown = ease(in) * (1 - ease(out));
			int x = g.guiWidth() - 4 - (int) ((w + 4) * shown);
			Theme.rounded(g, x, y, w, h, 2, 0xF0101019);
			g.fill(x, y + 3, x + 2, y + h - 3, t.color());
			g.text(font, com.stellarclient.gui.Ui.ellipsize(font, t.title(), w - 14), x + 8, y + 4, Theme.TEXT, false);
			g.text(font, com.stellarclient.gui.Ui.ellipsize(font, t.body(), w - 14), x + 8, y + 15, Theme.TEXT_DIM, false);
			// Time-left bar.
			float left = 1 - Math.min(1, age / (float) SHOW_MS);
			g.fill(x + 2, y + h - 1, x + 2 + (int) ((w - 4) * left), y + h, Theme.withAlpha(t.color(), 0x90));
			y -= h + 4;
		}
	}

	private static float ease(float t) {
		return 1 - (1 - t) * (1 - t);
	}
}
