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
	private static final long IN_MS = 320;
	private static final long OUT_MS = 240;
	private static final int MAX_SHOWN = 4;
	private static final int H = 26;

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
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "notifications"), Notifications::render);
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

	/** Social toasts chime (a friend coming online gets the friend tone); everything else stays silent mid-fight. */
	private static void sound(int color) {
		if (!social) return;
		long now = System.currentTimeMillis();
		if (now - lastSound < 250) return;
		lastSound = now;
		boolean friendly = color == Theme.GOOD;
		com.stellarclient.gui.StellarSounds.play(friendly ? com.stellarclient.gui.StellarSounds.FRIEND : com.stellarclient.gui.StellarSounds.NOTIFY,
			0.97f + (float) Math.random() * 0.06f, 0.55f);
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
		return Modules.SETTINGS.animations.get();
	}

	private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		long nowNs = System.nanoTime();
		float dt = Math.min(100f, (nowNs - lastFrame) / 1_000_000f);
		lastFrame = nowNs;
		if (TOASTS.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		long now = System.currentTimeMillis();
		boolean motion = motion();
		TOASTS.removeIf(t -> t.leaving() && (!motion || now - t.leavingAt > OUT_MS));
		if (TOASTS.isEmpty()) return;

		// With a menu or chat open, hovering a toast holds its timer.
		double mx = -1, my = -1;
		if (mc.gui.screen() != null && mc.getWindow().getScreenWidth() > 0) {
			mx = mc.mouseHandler.xpos() * g.guiWidth() / mc.getWindow().getScreenWidth();
			my = mc.mouseHandler.ypos() * g.guiHeight() / mc.getWindow().getScreenHeight();
		}

		int base = g.guiHeight() - 52 - H;
		float stack = 0;
		for (int i = TOASTS.size() - 1; i >= 0; i--) {
			Toast t = TOASTS.get(i);
			int w = Math.max(150, Math.min(240, Math.max(font.width(t.title) + (t.count > 1 ? 22 : 0), font.width(t.body)) + 30));
			float out = t.leaving() ? Math.min(1f, (now - t.leavingAt) / (float) OUT_MS) : 0f;
			// A leaving toast gives its slot back gradually, so the ones above slide down instead of jumping.
			float target = stack;
			stack += (H + 4) * (1f - easeInOut(out));
			if (Float.isNaN(t.y) || !motion) t.y = target;
			else t.y += (target - t.y) * (1f - (float) Math.exp(-dt / 22f));

			long age = now - t.born;
			float in = motion ? Math.min(1f, age / (float) IN_MS) : 1f;
			float slide = motion ? (1f - easeOutBack(in)) + easeIn(out) : 0f;
			int x = g.guiWidth() - 4 - w + Math.round((w + 8) * slide);
			int y = base - Math.round(t.y);
			float vis = motion ? Math.min(1f, age / 120f) * (1f - out) : 1f;
			if (vis <= 0.02f) continue;

			boolean hovered = !t.leaving() && mx >= x && mx < x + w && my >= y && my < y + H;
			if (hovered) t.at += Math.round(dt);
			if (!t.leaving() && now - t.at > SHOW_MS) t.leavingAt = now;

			drawToast(g, font, t, x, y, w, vis, now, hovered);
		}
	}

	private static void drawToast(GuiGraphicsExtractor g, Font font, Toast t, int x, int y, int w, float vis, long now, boolean hovered) {
		if (vis > 0.7f) com.stellarclient.gui.Ui.shadow(g, x, y, w, H);
		Theme.rounded(g, x, y, w, H, 2, a(hovered ? 0xF4181826 : 0xF0101019, vis));
		g.fill(x, y + 3, x + 1, y + H - 3, a(t.color, vis));

		// Star icon: a four-pointed star that flares when the toast arrives or is refreshed.
		int cx = x + 11, cy = y + 11;
		long since = now - Math.max(t.born, t.bumpAt);
		float flare = motion() ? Math.max(0f, 1f - since / 650f) : 0f;
		if (flare > 0.01f) com.stellarclient.gui.Ui.glow(g, cx, cy, 9, 9, t.color, Math.round(0x70 * flare * vis));
		int arm = 3 + Math.round(2 * flare);
		int c = a(t.color, vis);
		g.fill(cx - arm, cy, cx + arm + 1, cy + 1, c);
		g.fill(cx, cy - arm, cx + 1, cy + arm + 1, c);
		g.fill(cx - 1, cy - 1, cx + 2, cy + 2, c);
		g.fill(cx, cy, cx + 1, cy + 1, a(0xFFFFFFFF, vis));

		int tx = x + 21;
		int textW = w - 26;
		String count = t.count > 1 ? "x" + t.count : null;
		int titleW = count != null ? textW - font.width(count) - 6 : textW;
		g.text(font, com.stellarclient.gui.Ui.ellipsize(font, t.title, titleW), tx, y + 4, a(Theme.TEXT, vis), false);
		if (count != null) {
			float bump = motion() ? Math.max(0f, 1f - (now - t.bumpAt) / 300f) : 0f;
			int bw = font.width(count) + 4;
			int bx = x + w - 5 - bw;
			Theme.panel(g, bx, y + 3 - Math.round(bump * 2), bw, 10, a(Theme.withAlpha(t.color, 0x50 + Math.round(0x60 * bump)), vis));
			g.text(font, count, bx + 2, y + 4 - Math.round(bump * 2), a(Theme.TEXT, vis), false);
		}
		g.text(font, com.stellarclient.gui.Ui.ellipsize(font, t.body, textW), tx, y + 15, a(Theme.TEXT_DIM, vis), false);

		// Time left: a thin bar along the bottom with a bright leading point.
		float left = t.leaving() ? 0f : 1f - Math.min(1f, (now - t.at) / (float) SHOW_MS);
		int trackX = x + 3, trackW = w - 6;
		g.fill(trackX, y + H - 2, trackX + trackW, y + H - 1, a(0x18FFFFFF, vis));
		int fw = Math.round(trackW * left);
		if (fw > 0) {
			g.fill(trackX, y + H - 2, trackX + fw, y + H - 1, a(Theme.withAlpha(t.color, hovered ? 0xFF : 0xB0), vis));
			g.fill(trackX + fw - 1, y + H - 2, trackX + fw, y + H - 1, a(0xFFFFFFFF, vis));
		}
	}

	private static int a(int color, float k) {
		int alpha = Math.round((color >>> 24) * Math.max(0f, Math.min(1f, k)));
		return Math.max(4, alpha) << 24 | (color & 0xFFFFFF);
	}

	/** Ease-out with a small overshoot, so a toast lands with a little settle. */
	private static float easeOutBack(float t) {
		float c1 = 1.1f, c3 = c1 + 1f;
		float u = t - 1f;
		return 1f + c3 * u * u * u + c1 * u * u;
	}

	private static float easeIn(float t) {
		return t * t * t;
	}

	private static float easeInOut(float t) {
		return t < 0.5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
	}
}
