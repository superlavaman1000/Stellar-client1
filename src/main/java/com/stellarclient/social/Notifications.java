package com.stellarclient.social;

import com.google.gson.JsonObject;
import com.stellarclient.StellarClient;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.anim.Ease;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Stellar's in-game toasts (module keybinds, potion alerts, social events, sync, ...) in the bottom-right
 * corner with the UI toolkit's toast look: they slide in, count down on a thin time bar that pauses while
 * hovered, repeat messages count up instead of stacking, and at most three show at once. Plus chat lines
 * with clickable [Accept]/[Join] buttons.
 */
public final class Notifications {
	private static final long SHOW_MS = 5000;
	private static final long IN_MS = Math.round(com.stellarclient.ui.Tokens.OPEN_MS * 1.2f);
	private static final long OUT_MS = 200;
	/** At most three on screen (Essential); older ones leave to make room. */
	private static final int MAX_SHOWN = 3;
	private static final int H = 32;
	private static final int H_SHORT = 22;
	private static final int MIN_W = 150;
	private static final int MAX_W = 210;
	private static final int GAP = 5;
	private static final int MARGIN = 8;
	/** Bottom edge of the stack, above the hotbar row and the bottom-right HUD (armor status). */
	private static final int BOTTOM = 52;

	private static final class Toast {
		final String title;
		String body;
		int color;
		final boolean social;
		final long born = System.currentTimeMillis();
		/** When the countdown started; pushed forward while the toast is hovered or refreshed. */
		long at = born;
		long bumpAt;
		long leavingAt = -1;
		int count = 1;
		/** Animated distance from the bottom of the stack, so toasts glide when one above leaves. */
		float y = Float.NaN;

		Toast(String title, String body, int color, boolean social) {
			this.title = title;
			this.body = body;
			this.color = color;
			this.social = social;
		}

		boolean leaving() {
			return leavingAt >= 0;
		}
	}

	private static final List<Toast> TOASTS = new ArrayList<>();
	private static long lastFrame = System.nanoTime();
	private static long lastSound;

	private Notifications() {
	}

	public static void register() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "notifications"), (g, delta) -> {
			// With a screen open the toasts are drawn over it instead (renderOverScreen), so its blur never covers them.
			if (Minecraft.getInstance().gui.screen() == null) render(g, -1, -1);
		});
	}

	/**
	 * Draws the toasts over an open screen, below its tooltips ({@code ScreenBackdropMixin}). While a toolkit
	 * screen shows a modal dialog they wait (hidden, countdown paused) so they never cover its buttons.
	 */
	public static void renderOverScreen(Screen screen, GuiGraphicsExtractor g, int mx, int my) {
		if (TOASTS.isEmpty()) return;
		if (screen instanceof UiScreen ui && ui.modalOpen()) {
			long nowNs = System.nanoTime();
			long dt = (nowNs - lastFrame) / 1_000_000;
			lastFrame = nowNs;
			long now = System.currentTimeMillis();
			for (Toast t : TOASTS) {
				t.at = Math.min(now, t.at + dt);
				if (t.leaving()) t.leavingAt += dt;
			}
			return;
		}
		g.nextStratum();
		render(g, mx, my);
	}

	/** Set while a Stellar Social event is being shown, so Do Not Disturb can silence its toasts. */
	private static boolean social;

	public static void toast(String title, String body, int color) {
		if (social && Modules.SOCIAL.doNotDisturb()) return;
		long now = System.currentTimeMillis();
		for (Toast t : TOASTS) {
			if (t.leaving() || !t.title.equals(title)) continue;
			// The same message again counts up instead of stacking; a new status for the same thing
			// (a module switched on then off, a potion counting down) updates the toast in place.
			if (t.body.equals(body)) t.count++;
			else if (!social && !t.social) {
				t.body = body;
				t.count = 1;
			} else continue;
			t.color = color;
			t.at = now;
			t.bumpAt = now;
			sound(color);
			return;
		}
		TOASTS.add(new Toast(title, body, color, social));
		long live = TOASTS.stream().filter(t -> !t.leaving()).count();
		for (Toast t : TOASTS) {
			if (live <= MAX_SHOWN) break;
			if (!t.leaving()) {
				t.leavingAt = now;
				live--;
			}
		}
		while (TOASTS.size() > MAX_SHOWN + 4) TOASTS.removeFirst();
		sound(color);
	}

	/**
	 * Social toasts chime (a friend coming online gets the friend tone, the rest the notify sound); everything
	 * else stays silent mid-fight. Both follow the "Chat and notifications" volume on the Sounds page.
	 */
	private static void sound(int color) {
		if (!social) return;
		long now = System.currentTimeMillis();
		if (now - lastSound < 250) return;
		lastSound = now;
		chime(color == Theme.GOOD);
	}

	/** The friend tone or the notify sound, at the "Chat and notifications" volume (also the Sounds page's previews). */
	public static void chime(boolean friend) {
		com.stellarclient.sound.StellarAudio.Kind kind = com.stellarclient.sound.StellarAudio.Kind.NOTIFICATIONS;
		if (friend) {
			com.stellarclient.sound.StellarAudio.play(kind, com.stellarclient.gui.StellarSounds.inPack(com.stellarclient.gui.StellarSounds.FRIEND),
				0.97f + (float) Math.random() * 0.06f, 0.55f * 0.5f);
		} else {
			com.stellarclient.sound.StellarAudio.play(kind, com.stellarclient.gui.StellarSounds.inPack(com.stellarclient.gui.StellarSounds.NOTIFY), 1f, 0.5f);
		}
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
		return TOASTS.stream().anyMatch(t -> t.title.contains(title));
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

	private static boolean motion() {
		return com.stellarclient.ui.Tokens.motion();
	}

	/** Called by the HUD layer (no screen open) and after any screen draws (so menus never blur a toast). */
	private static void render(GuiGraphicsExtractor g, double mx, double my) {
		long nowNs = System.nanoTime();
		long passed = (nowNs - lastFrame) / 1_000_000;
		float dt = Math.min(100f, passed);
		lastFrame = nowNs;
		if (TOASTS.isEmpty()) return;
		long now = System.currentTimeMillis();
		boolean motion = motion();
		TOASTS.removeIf(t -> t.leaving() && (!motion || now - t.leavingAt > OUT_MS));
		if (TOASTS.isEmpty()) return;

		int base = g.guiHeight() - BOTTOM;
		float stack = 0;
		Paint.resetAlpha();
		for (int i = TOASTS.size() - 1; i >= 0; i--) {
			Toast t = TOASTS.get(i);
			int h = t.body.isEmpty() ? H_SHORT : H;
			String count = t.count > 1 ? "x" + t.count : null;
			float titleW = Text.width(TextRole.STRONG, t.title) + (count != null ? Text.width(TextRole.CAPTION, count) + 12 : 0);
			float bodyW = t.body.isEmpty() ? 0 : Text.width(TextRole.SMALL, t.body);
			int w = Math.round(Math.max(MIN_W, Math.min(MAX_W, Math.max(titleW, bodyW) + 34)));
			float out = t.leaving() ? Math.min(1f, (now - t.leavingAt) / (float) OUT_MS) : 0f;
			// A leaving toast gives its slot back gradually, so the ones above slide down instead of jumping.
			float target = stack;
			stack += (h + GAP) * (1f - Ease.IN_OUT_CUBIC.apply(out));
			if (Float.isNaN(t.y) || !motion) t.y = target;
			else t.y += (target - t.y) * (1f - (float) Math.exp(-dt / 40f));

			long age = now - t.born;
			float in = motion ? Ease.OUT_CUBIC.apply(Math.min(1f, age / (float) IN_MS)) : 1f;
			float slide = motion ? (1f - in) * 0.6f + Ease.OUT_CUBIC.apply(out) * 0.35f : 0f;
			float x = g.guiWidth() - MARGIN - w + (w + MARGIN) * slide;
			float y = base - h - t.y;
			float vis = motion ? in * (1f - out) : 1f;
			if (vis <= 0.02f) continue;

			boolean hovered = !t.leaving() && mx >= x && mx < x + w && my >= y && my < y + h;
			// The whole frame, not the capped one: below 10 FPS a hovered toast would still run out.
			if (hovered) t.at = Math.min(now, t.at + passed);
			if (!t.leaving() && now - t.at > SHOW_MS) t.leavingAt = now;

			Paint.pushAlpha(vis);
			drawToast(g, t, x, y, w, h, now, hovered, count);
			Paint.popAlpha();
		}
	}

	private static String icon(Toast t) {
		if (t.color == Theme.GOOD || t.color == 0xFF4ADE80) return Icons.CHECK;
		if (t.color == Theme.BAD || t.color == Theme.WARN) return Icons.WARNING;
		return t.social ? Icons.FRIENDS : Icons.BELL;
	}

	/** The toolkit toast look: dark card, hairline rim, accent strip, icon, title, body and a time bar. */
	private static void drawToast(GuiGraphicsExtractor g, Toast t, float x, float y, int w, int h, long now, boolean hovered, String count) {
		float r = Tokens.R_PANEL;
		Paint.shadow(g, x, y, w, h, r, 8, 3, Tokens.SHADOW);
		Paint.rect(g, x, y, w, h, r, hovered ? 0xFF19191F : 0xFF111418);
		Paint.outline(g, x, y, w, h, r, 1, hovered ? Theme.withAlpha(t.color, 0x50) : Tokens.HAIRLINE);
		Paint.rect(g, x + 1, y + 4, 2, h - 8, 1, t.color);

		boolean shortOne = t.body.isEmpty();
		float iconY = shortOne ? y + h / 2f : y + 11;
		long since = now - Math.max(t.born, t.bumpAt);
		float flare = motion() ? Math.max(0f, 1f - since / 500f) : 0f;
		if (flare > 0.01f) Paint.glow(g, x + 14, iconY, 9, 9, Theme.withAlpha(t.color, Math.round(0x60 * flare)));
		Icons.drawCentered(g, icon(t), Icons.Weight.FILL, x + 14, iconY, 9, t.color);

		float tx = x + 24;
		float textW = w - 30;
		float titleW = textW;
		if (count != null) {
			float bump = motion() ? Math.max(0f, 1f - (now - t.bumpAt) / 300f) : 0f;
			float cw = Text.width(TextRole.CAPTION, count) + 7;
			float cx = x + w - 6 - cw;
			float cy = (shortOne ? y + h / 2f : y + 11) - 4.5f - bump * 1.5f;
			Paint.pill(g, cx, cy, cw, 9, Theme.withAlpha(t.color, 0x48 + Math.round(0x50 * bump)));
			Text.drawCentered(g, TextRole.CAPTION, count, cx + cw / 2f, cy + 4.5f, Tokens.TEXT);
			titleW = cx - tx - 4;
		}
		if (shortOne) {
			Text.drawEllipsized(g, TextRole.STRONG, t.title, tx, y + h / 2f, titleW, Tokens.TEXT);
		} else {
			Text.drawEllipsized(g, TextRole.STRONG, t.title, tx, y + 11, titleW, Tokens.TEXT);
			Text.drawEllipsized(g, TextRole.SMALL, t.body, tx, y + 22, textW, 0xFF9A9DA1);
		}

		// Time left: a hairline along the bottom that stops while the toast is hovered.
		float left = t.leaving() ? 0f : 1f - Math.min(1f, (now - t.at) / (float) SHOW_MS);
		Paint.rect(g, x + 4, y + h - 1.5f, w - 8, 1, 0, Tokens.HAIRLINE);
		Paint.rect(g, x + 4, y + h - 1.5f, (w - 8) * left, 1, 0, Theme.withAlpha(t.color, hovered ? 0xFF : 0xA0));
	}
}
