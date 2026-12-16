package com.stellarclient.social.ui;

import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.render.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Presence dots for the Social screen, drawn with the toolkit. Online is a green dot that breathes
 * softly, in a game adds a slow ping ring in the accent, do-not-disturb is a red dot with a bar, offline
 * a dim hollow dot. A friend who just came online gets one bigger ring. With Reduce motion they hold still.
 */
public final class Presence {
	public enum Kind { OFFLINE, ONLINE, IN_GAME, BUSY }

	private Presence() {
	}

	public static int color(Kind kind) {
		return switch (kind) {
			case OFFLINE -> 0xFF4A4D52;
			case ONLINE -> Tokens.SUCCESS;
			case IN_GAME -> Tokens.accent2();
			case BUSY -> Tokens.DANGER;
		};
	}

	/**
	 * Draws a dot of the given radius centred on (cx, cy), with a ring in {@code ring} (the surface it sits on)
	 * so it reads on top of an avatar. phase staggers the pulse; cameOnlineAt is 0 or when they came online.
	 */
	public static void draw(GuiGraphicsExtractor g, float cx, float cy, float radius, Kind kind, float phase, long cameOnlineAt, int ring) {
		long now = System.currentTimeMillis();
		boolean anim = Tokens.motion();
		int color = color(kind);
		if (anim && kind == Kind.IN_GAME) {
			float t = ((now / 2200f) + phase) % 1f;
			if (t < 0.7f) Paint.ring(g, cx, cy, radius + 1 + t / 0.7f * 4, 1, Theme.withAlpha(color, Math.round(0x90 * (1 - t / 0.7f))));
		}
		if (anim && cameOnlineAt > 0) {
			float t = (now - cameOnlineAt) / 1100f;
			if (t >= 0 && t < 1) Paint.ring(g, cx, cy, radius + 1 + t * 9, 1.2f, Theme.withAlpha(Tokens.SUCCESS, Math.round(0xD0 * (1 - t))));
		}
		if (ring != 0) Paint.circle(g, cx, cy, radius + 1.2f, ring);
		if (kind == Kind.OFFLINE) {
			Paint.ring(g, cx, cy, radius - 0.6f, 1.2f, color);
			return;
		}
		if (anim && kind == Kind.ONLINE) {
			float p = 0.5f + 0.5f * (float) Math.sin(now / 1800.0 * Math.PI * 2 + phase * 6);
			Paint.circle(g, cx, cy, radius + 1.5f, Theme.withAlpha(color, Math.round(0x30 * p)));
		}
		Paint.circle(g, cx, cy, radius, color);
		if (kind == Kind.BUSY) Paint.rect(g, cx - radius * 0.55f, cy - 0.5f, radius * 1.1f, 1, ring != 0 ? ring : 0xFF000000);
	}
}
