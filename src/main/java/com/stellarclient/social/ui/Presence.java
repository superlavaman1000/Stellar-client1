package com.stellarclient.social.ui;

import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Presence dots for the Social screen. Online friends breathe softly, friends in a game send out a slow
 * radar ping, do-not-disturb is a steady red dot with a bar, offline is a dim hollow dot. A friend who
 * just came online gets one bigger ring. With menu animations off the dots stay still.
 */
public final class Presence {
	public enum Kind { OFFLINE, ONLINE, IN_GAME, BUSY }

	private Presence() {
	}

	/** Draws a dot centered on (cx, cy). phase staggers the pulse; cameOnlineAt is 0 or when they came online. */
	public static void draw(GuiGraphicsExtractor g, int cx, int cy, Kind kind, float phase, long cameOnlineAt, float alpha) {
		long now = System.currentTimeMillis();
		boolean anim = Ui.animations();
		int color = color(kind);
		if (anim && kind == Kind.ONLINE) {
			float p = 0.5f + 0.5f * (float) Math.sin(now / 1800.0 * Math.PI * 2 + phase);
			Theme.panel(g, cx - 4, cy - 4, 9, 9, fade(Theme.withAlpha(color, Math.round(0x22 * p)), alpha));
			Theme.panel(g, cx - 3, cy - 3, 7, 7, fade(Theme.withAlpha(color, Math.round(0x40 * p)), alpha));
		}
		if (anim && kind == Kind.IN_GAME) {
			float t = ((now + (long) (phase * 400)) % 2400) / 2400f;
			if (t < 0.6f) ring(g, cx, cy, 3 + Ui.ease(t / 0.6f) * 6, fade(Theme.withAlpha(color, Math.round(0xA0 * (1 - t / 0.6f))), alpha));
			Theme.panel(g, cx - 3, cy - 3, 7, 7, fade(Theme.withAlpha(color, 0x30), alpha));
		}
		if (anim && cameOnlineAt > 0 && kind != Kind.OFFLINE) {
			float t = (now - cameOnlineAt) / 1400f;
			if (t >= 0 && t < 1) ring(g, cx, cy, 3 + Ui.ease(t) * 11, fade(Theme.withAlpha(Theme.GOOD, Math.round(0xE0 * (1 - t))), alpha));
		}
		if (kind == Kind.OFFLINE) {
			Theme.panel(g, cx - 2, cy - 2, 5, 5, fade(0xFF3F3F46, alpha));
			g.fill(cx - 1, cy - 1, cx + 2, cy + 2, fade(0xFF161624, alpha));
		} else {
			Theme.panel(g, cx - 2, cy - 2, 5, 5, fade(color, alpha));
			if (kind == Kind.BUSY) g.fill(cx - 1, cy, cx + 2, cy + 1, fade(0xFF161624, alpha));
		}
	}

	public static int color(Kind kind) {
		return switch (kind) {
			case OFFLINE -> 0xFF3F3F46;
			case ONLINE -> Theme.GOOD;
			case IN_GAME -> Theme.CYAN;
			case BUSY -> Theme.BAD;
		};
	}

	private static void ring(GuiGraphicsExtractor g, int cx, int cy, float r, int color) {
		int points = Math.max(12, Math.round(r * 6));
		for (int i = 0; i < points; i++) {
			double a = Math.PI * 2 * i / points;
			int px = Math.round(cx + 0.5f + (float) Math.cos(a) * r);
			int py = Math.round(cy + 0.5f + (float) Math.sin(a) * r);
			g.fill(px, py, px + 1, py + 1, color);
		}
	}

	static int fade(int color, float a) {
		return Theme.withAlpha(color, Math.round((color >>> 24) * Math.max(0, Math.min(1, a))));
	}
}
