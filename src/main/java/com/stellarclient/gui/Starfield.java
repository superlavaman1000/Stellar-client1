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
		long now = System.currentTimeMillis();
		for (int i = 0; i < STARS; i++) {
			float depth = 0.3f + rand(i, 3) * 0.7f;
			float x = (rand(i, 1) * w + (now % 10_000_000L) * 0.004f * depth) % w;
			float y = rand(i, 2) * h;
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
}
