package com.stellarclient.hud.editor;

import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The HUD editor's motion layer: positions that glide instead of jumping, snap guides that fade in and
 * out, drop / undo pulses and the status pill. Everything is time-based and jumps straight to the end
 * when menu animations are off in Stellar Settings.
 */
public final class EditorFx {
	private static final class Glide {
		float x, y, s;
		long at;
	}

	private static final class GuideFx {
		SnapEngine.Guide guide;
		float alpha;
		boolean live;
		long born;
	}

	private record Pulse(int x, int y, int w, int h, int color, long born, int ms) {
	}

	private final Map<Object, Glide> glides = new HashMap<>();
	private final Map<String, GuideFx> guides = new LinkedHashMap<>();
	private final List<Pulse> pulses = new ArrayList<>();
	private long guidesAt = System.nanoTime();

	private String flash;
	private int flashColor;
	private long flashAt;
	private static final long FLASH_MS = 1600;

	public static boolean motion() {
		return Ui.animations();
	}

	/** 0..1 eased progress of something that started at `since` (ms clock) and lasts `ms`. */
	public static float progress(long since, float ms) {
		if (!motion() || ms <= 0) return 1f;
		return Ui.ease((System.currentTimeMillis() - since) / ms);
	}

	// ---------- gliding positions ----------

	/**
	 * Where to draw something that should be at (x, y) with scale s: it glides there over roughly ms.
	 * Returns {x, y, s}.
	 */
	public float[] glide(Object key, int x, int y, float s, float ms) {
		long now = System.nanoTime();
		Glide g = glides.get(key);
		if (g == null || !motion()) {
			if (g == null) {
				g = new Glide();
				glides.put(key, g);
			}
			g.x = x;
			g.y = y;
			g.s = s;
			g.at = now;
			return new float[] {x, y, s};
		}
		float dt = Math.min(100f, (now - g.at) / 1_000_000f);
		g.at = now;
		float k = 1f - (float) Math.exp(-dt / (Math.max(1f, ms) / 4f));
		g.x += (x - g.x) * k;
		g.y += (y - g.y) * k;
		g.s += (s - g.s) * k;
		if (Math.abs(x - g.x) < 0.3f) g.x = x;
		if (Math.abs(y - g.y) < 0.3f) g.y = y;
		if (Math.abs(s - g.s) < 0.002f) g.s = s;
		return new float[] {g.x, g.y, g.s};
	}

	/** Puts something where it is now, with no glide (used when a drag starts). */
	public void settle(Object key) {
		glides.remove(key);
	}

	// ---------- snap guides ----------

	/** Marks the guides that are showing now; returns true when one of them just appeared. */
	public boolean setGuides(List<SnapEngine.Guide> active) {
		boolean appeared = false;
		for (GuideFx fx : guides.values()) fx.live = false;
		for (SnapEngine.Guide g : active) {
			GuideFx fx = guides.get(g.key());
			if (fx == null) {
				fx = new GuideFx();
				fx.born = System.currentTimeMillis();
				guides.put(g.key(), fx);
				appeared = true;
			} else if (fx.alpha < 0.35f) {
				fx.born = System.currentTimeMillis();
				appeared = true;
			}
			fx.guide = g;
			fx.live = true;
		}
		return appeared;
	}

	public void clearGuides() {
		for (GuideFx fx : guides.values()) fx.live = false;
	}

	/** The elements a live guide lines up with, so the editor can light them up. */
	public List<Object> guideTargets() {
		List<Object> out = new ArrayList<>(2);
		for (GuideFx fx : guides.values()) {
			if (fx.live && fx.guide.target() != null) out.add(fx.guide.target());
		}
		return out;
	}

	public void drawGuides(GuiGraphicsExtractor g, int screenW, int screenH) {
		long nowNs = System.nanoTime();
		float dt = Math.min(100f, (nowNs - guidesAt) / 1_000_000f);
		guidesAt = nowNs;
		long now = System.currentTimeMillis();
		for (Iterator<GuideFx> it = guides.values().iterator(); it.hasNext();) {
			GuideFx fx = it.next();
			float target = fx.live ? 1f : 0f;
			if (!motion()) fx.alpha = target;
			else fx.alpha += (target - fx.alpha) * (1f - (float) Math.exp(-dt / (fx.live ? 22f : 40f)));
			if (!fx.live && fx.alpha < 0.02f) {
				it.remove();
				continue;
			}
			SnapEngine.Guide gd = fx.guide;
			int color = gd.centre() ? Theme.LAVENDER : Theme.CYAN;
			float a = fx.alpha;
			// Brief brighter flare when the snap first catches.
			float flare = motion() ? Math.max(0f, 1f - (now - fx.born) / 220f) : 0f;
			int full = Theme.withAlpha(color, Math.round(0x2C * a));
			// Screen-wide guides (centre, edges) are calmer than element-to-element ones.
			int bright = Theme.withAlpha(color, Math.round((gd.target() == null ? 0x9A : 0xE6) * a));
			int glow = Theme.withAlpha(color, Math.round((0x26 + 0x50 * flare) * a));
			if (gd.vertical()) {
				int x = gd.pos();
				dashed(g, x, 0, screenH, true, full);
				g.fill(x, gd.start(), x + 1, gd.end(), bright);
				g.fill(x - 1, gd.start(), x, gd.end(), glow);
				g.fill(x + 1, gd.start(), x + 2, gd.end(), glow);
				diamond(g, x, gd.start(), bright);
				diamond(g, x, gd.end() - 1, bright);
			} else {
				int y = gd.pos();
				dashed(g, y, 0, screenW, false, full);
				g.fill(gd.start(), y, gd.end(), y + 1, bright);
				g.fill(gd.start(), y - 1, gd.end(), y, glow);
				g.fill(gd.start(), y + 1, gd.end(), y + 2, glow);
				diamond(g, gd.start(), y, bright);
				diamond(g, gd.end() - 1, y, bright);
			}
		}
	}

	private static void dashed(GuiGraphicsExtractor g, int at, int from, int to, boolean vertical, int color) {
		for (int i = from; i < to; i += 6) {
			int e = Math.min(to, i + 3);
			if (vertical) g.fill(at, i, at + 1, e, color);
			else g.fill(i, at, e, at + 1, color);
		}
	}

	/** A tiny 3x3 plus-shaped marker, like a star point. */
	private static void diamond(GuiGraphicsExtractor g, int x, int y, int color) {
		g.fill(x - 1, y, x + 2, y + 1, color);
		g.fill(x, y - 1, x + 1, y + 2, color);
	}

	// ---------- pulses ----------

	/** An outline that swells out from a rectangle and fades: drop, undo and reset feedback. */
	public void pulse(int x, int y, int w, int h, int color) {
		if (!motion()) return;
		pulses.add(new Pulse(x, y, w, h, color, System.currentTimeMillis(), 380));
		if (pulses.size() > 64) pulses.removeFirst();
	}

	public void drawPulses(GuiGraphicsExtractor g) {
		long now = System.currentTimeMillis();
		for (Iterator<Pulse> it = pulses.iterator(); it.hasNext();) {
			Pulse p = it.next();
			float t = (now - p.born) / (float) p.ms;
			if (t >= 1) {
				it.remove();
				continue;
			}
			int grow = 1 + Math.round(Ui.ease(t) * 4);
			int alpha = Math.round(0xD0 * (1 - t) * (1 - t));
			g.outline(p.x - grow, p.y - grow, p.w + grow * 2, p.h + grow * 2, Theme.withAlpha(p.color, alpha));
			if (t < 0.4f) {
				int fillA = Math.round(0x30 * (1 - t / 0.4f));
				g.fill(p.x, p.y, p.x + p.w, p.y + p.h, Theme.withAlpha(p.color, fillA));
			}
		}
	}

	// ---------- status pill ----------

	public void flash(String text, int color) {
		flash = text;
		flashColor = color;
		flashAt = System.currentTimeMillis();
	}

	public void drawFlash(GuiGraphicsExtractor g, Font font, int screenW, int y) {
		if (flash == null) return;
		long age = System.currentTimeMillis() - flashAt;
		if (age > FLASH_MS) {
			flash = null;
			return;
		}
		float in = motion() ? Ui.ease(age / 160f) : 1f;
		float out = motion() ? Math.max(0f, (age - (FLASH_MS - 260)) / 260f) : 0f;
		float vis = in * (1 - out);
		if (vis <= 0.02f) return;
		int w = font.width(flash) + 22;
		int x = (screenW - w) / 2;
		int py = y - Math.round((1 - in) * 8) - Math.round(out * 4);
		if (vis > 0.6f) Ui.shadow(g, x, py, w, 16);
		Theme.rounded(g, x, py, w, 16, 2, Theme.withAlpha(0x0E0E18, Math.round(0xE8 * vis)));
		// Accent star point on the left, then the message.
		int c = Theme.withAlpha(flashColor, Math.round(0xFF * vis));
		g.fill(x + 6, py + 7, x + 11, py + 8, c);
		g.fill(x + 8, py + 5, x + 9, py + 10, c);
		g.fill(x + 1, py + 15, x + w - 1, py + 16, Theme.withAlpha(flashColor, Math.round(0x70 * vis)));
		g.text(font, flash, x + 15, py + 4, Theme.withAlpha(Theme.TEXT, Math.max(8, Math.round(0xFF * vis))), false);
	}
}
