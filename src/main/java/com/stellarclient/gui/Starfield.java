package com.stellarclient.gui;

import com.stellarclient.hud.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The Stellar starfield: twinkling stars drifting slowly, with the odd shooting star. Drawn behind menus. */
public final class Starfield {
	private static final int STARS = 140;

	private Starfield() {
	}

	private static float rand(int i, int salt) {
		int h = i * 374761393 + salt * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		return ((h ^ (h >>> 16)) & 0xFFFFFF) / (float) 0xFFFFFF;
	}

	public static void draw(GuiGraphicsExtractor g, int w, int h, float alpha) {
		draw(g, w, h, alpha, 0, 0);
	}

	/**
	 * Same field, shifted for mouse parallax: the nearest stars move by up to (shiftX, shiftY) GUI pixels and
	 * the farthest by about a third of that, so the sky reads as having depth.
	 */
	public static void draw(GuiGraphicsExtractor g, int w, int h, float alpha, float shiftX, float shiftY) {
		if (w <= 0 || h <= 0) return;
		long now = System.currentTimeMillis();
		for (int i = 0; i < STARS; i++) {
			float depth = 0.3f + rand(i, 3) * 0.7f;
			float x = (rand(i, 1) * w + (now % 10_000_000L) * 0.004f * depth + shiftX * depth) % w;
			float y = (rand(i, 2) * h + shiftY * depth) % h;
			if (x < 0) x += w;
			if (y < 0) y += h;
			float twinkle = 0.55f + 0.45f * (float) Math.sin(now / (500.0 + rand(i, 4) * 900) + i);
			int a = Math.round(255 * alpha * depth * twinkle);
			int color = Theme.withAlpha(i % 7 == 0 ? Theme.LAVENDER : i % 11 == 0 ? Theme.CYAN : 0xFFFFFFFF, a);
			int size = depth > 0.85f ? 2 : 1;
			g.fill((int) x, (int) y, (int) x + size, (int) y + size, color);
		}

		// One shooting star every few seconds, crossing diagonally with a fading tail.
		long period = 4200;
		long cycle = now / period;
		float t = (now % period) / 900f;
		if (t < 1) {
			float sx = rand((int) cycle, 7) * w * 0.7f + w * 0.15f;
			float sy = rand((int) cycle, 8) * h * 0.4f;
			float hx = sx + t * 120;
			float hy = sy + t * 50;
			for (int k = 0; k < 24; k++) {
				int a = Math.round(220 * alpha * (1 - t) * (1 - k / 24f));
				g.fill((int) (hx - k * 2.4f), (int) (hy - k), (int) (hx - k * 2.4f) + 2, (int) (hy - k) + 1, Theme.withAlpha(0xFFFFFFFF, a));
			}
		}
	}

	/**
	 * Hyperspace: the stars stream out from (cx, cy) as streaks. travel is how far they have flown (any growing
	 * number, e.g. seconds times a speed), speed 0..1 sets how long the streaks are (0 = plain dots). One
	 * rotated gradient per star, so it stays cheap.
	 */
	public static void drawWarp(GuiGraphicsExtractor g, int w, int h, float cx, float cy, float travel, float speed, float alpha) {
		if (alpha <= 0.01f) return;
		float maxR = (float) Math.hypot(Math.max(cx, w - cx), Math.max(cy, h - cy)) + 20;
		for (int i = 0; i < STARS; i++) {
			float depth = 0.3f + rand(i, 3) * 0.7f;
			float angle = rand(i, 5) * (float) (Math.PI * 2);
			float along = (rand(i, 6) + travel * (0.25f + depth * 0.5f)) % 1f;
			// Squared so stars start slow near the middle and rush past the edges.
			float dist = along * along * maxR;
			float len = 1 + speed * (6 + 70 * depth) * (0.25f + along);
			int a = Math.round(255 * alpha * Math.min(1, along * 4) * (0.45f + 0.55f * depth));
			if (a <= 2) continue;
			int color = i % 7 == 0 ? Theme.LAVENDER : i % 11 == 0 ? Theme.CYAN : 0xFFFFFFFF;
			float thick = depth > 0.8f ? 1.5f : 1f;
			g.pose().pushMatrix();
			g.pose().translate(cx + (float) Math.cos(angle) * dist, cy + (float) Math.sin(angle) * dist);
			g.pose().rotate(angle - (float) (Math.PI / 2));
			g.pose().scale(thick, len);
			// Local +y points away from the middle: the bright head is at the far end, the tail fades inward.
			g.fillGradient(0, -1, 1, 0, Theme.withAlpha(color, 0), Theme.withAlpha(color, a));
			g.pose().popMatrix();
		}
	}
}
