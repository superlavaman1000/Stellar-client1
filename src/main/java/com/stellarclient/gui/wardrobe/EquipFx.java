package com.stellarclient.gui.wardrobe;

import com.stellarclient.gui.ClickFx;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The equip moment on the wardrobe preview: a soft flash in the cosmetic's rarity color, an orbit ring
 * that widens out from the avatar's feet and star sparkles drifting up around it. Taking something off
 * gets a smaller, dimmer version. Positions are kept relative to the preview box, and motion is worked
 * out from the time since the burst, so it plays the same at any frame rate.
 */
public final class EquipFx {
	private static final int[] STAR_COLORS = {0xFFFFFFFF, 0xFFC4B5FD, 0xFFA5F3FC};

	private record Sparkle(float x, float y, float vx, float vy, long born, int life, int color, boolean big, float twinkle) {
	}

	private final List<Sparkle> sparkles = new ArrayList<>();
	private long burstAt = -1;
	private int color = Theme.PRIMARY;
	private boolean equip;
	private float power = 1;

	/** Plays the burst; power grows with rarity (about 1 to 2). */
	public void burst(int color, boolean equip, float power) {
		if (!ClickFx.enabled()) return;
		long now = System.currentTimeMillis();
		this.burstAt = now;
		this.color = color;
		this.equip = equip;
		this.power = power;
		int count = equip ? Math.round(18 * power) : 8;
		for (int i = 0; i < count; i++) {
			// Spread over the avatar's body (box-relative, 0..1), more near the middle.
			float x = 0.5f + (float) ((Math.random() + Math.random() - 1) * 0.34);
			float y = 0.25f + (float) Math.random() * 0.6f;
			float vx = (float) (Math.random() - 0.5) * 0.00012f;
			float vy = equip ? -(0.00010f + (float) Math.random() * 0.00016f) : 0.00008f + (float) Math.random() * 0.00006f;
			int c = equip && Math.random() < 0.45 ? Theme.mix(color, 0xFFFFFFFF, 0.35f) : STAR_COLORS[(int) (Math.random() * STAR_COLORS.length)];
			if (!equip) c = 0xFFA1A1AA;
			sparkles.add(new Sparkle(x, y, vx, vy, now + (long) (Math.random() * 160), 650 + (int) (Math.random() * 600), c,
				equip && Math.random() < 0.3, (float) (Math.random() * Math.PI * 2)));
		}
		if (sparkles.size() > 160) sparkles.subList(0, sparkles.size() - 160).clear();
	}

	public boolean active() {
		return burstAt >= 0 && (System.currentTimeMillis() - burstAt < 700 || !sparkles.isEmpty());
	}

	/** The flash behind the avatar; call before drawing the avatar. */
	public void drawBehind(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (burstAt < 0) return;
		float t = (System.currentTimeMillis() - burstAt) / (equip ? 520f : 360f);
		if (t >= 1 || t < 0) return;
		float fade = 1 - Ui.ease(t);
		int cx = x + w / 2;
		int cy = y + h / 2;
		Ui.glow(g, cx, cy, Math.round(w * (0.28f + 0.18f * t)), Math.round(h * (0.36f + 0.1f * t)), equip ? color : 0xFF71717A,
			Math.round((equip ? 120 : 50) * fade * Math.min(1, power)));
	}

	/** The ring and sparkles in front of the avatar; call after drawing it. */
	public void drawFront(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (burstAt < 0) return;
		long now = System.currentTimeMillis();
		// The ring: an orbit that widens out from the feet.
		float rt = (now - burstAt) / 620f;
		if (rt >= 0 && rt < 1) {
			float e = Ui.ease(rt);
			float rx = equip ? 8 + e * w * 0.46f : w * 0.36f * (1 - e) + 4;
			float ry = rx * 0.26f;
			int alpha = Math.round((equip ? 220 : 110) * (1 - rt));
			int c = Theme.withAlpha(equip ? Theme.mix(color, 0xFFFFFFFF, 0.25f) : 0xFF71717A, alpha);
			int cx = x + w / 2;
			int cy = y + Math.round(h * 0.86f);
			int points = Math.max(20, Math.round(rx * 3));
			for (int i = 0; i < points; i++) {
				double a = Math.PI * 2 * i / points;
				int px = Math.round(cx + (float) Math.cos(a) * rx);
				int py = Math.round(cy + (float) Math.sin(a) * ry);
				g.fill(px, py, px + 1, py + 1, c);
			}
		}
		for (Iterator<Sparkle> it = sparkles.iterator(); it.hasNext();) {
			Sparkle s = it.next();
			float age = now - s.born;
			if (age < 0) continue;
			float t = age / s.life;
			if (t >= 1) {
				it.remove();
				continue;
			}
			float px = x + (s.x + s.vx * age) * w;
			float py = y + (s.y + s.vy * age) * h;
			// Pops in, twinkles, fades out.
			float in = Math.min(1, t * 6);
			float tw = 0.65f + 0.35f * (float) Math.sin(s.twinkle + age * 0.02f);
			int alpha = Math.round(255 * in * (1 - t) * tw);
			int c = Theme.withAlpha(s.color, alpha);
			int ix = Math.round(px);
			int iy = Math.round(py);
			if (s.big && t < 0.75f) {
				g.fill(ix - 2, iy, ix + 3, iy + 1, c);
				g.fill(ix, iy - 2, ix + 1, iy + 3, c);
				g.fill(ix - 1, iy - 1, ix + 2, iy + 2, Theme.withAlpha(s.color, alpha / 3));
			} else if (t < 0.5f) {
				g.fill(ix - 1, iy, ix + 2, iy + 1, c);
				g.fill(ix, iy - 1, ix + 1, iy + 2, c);
			} else {
				g.fill(ix, iy, ix + 1, iy + 1, c);
			}
		}
	}
}
