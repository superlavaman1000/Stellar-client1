package com.stellarclient.hud.editor;

import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The HUD editor's motion layer: positions that glide instead of jumping, snap guides that fade in and
 * out, drop / undo pulses and the status pill. Everything is frame-time based and jumps straight to the
 * end when Reduce motion is on (or menu animations are off).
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

	private record Pulse(float x, float y, float w, float h, int color, long born, int ms) {
	}

	private final Map<Object, Glide> glides = new HashMap<>();
	private final Map<String, GuideFx> guides = new LinkedHashMap<>();
	private final List<Pulse> pulses = new ArrayList<>();
	private long guidesAt = System.nanoTime();

	private String flash;
	private int flashColor;
	private long flashAt;
	private static final long FLASH_MS = 1700;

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

	/** True while any guide is visible (live or fading out). */
	public boolean anyGuide() {
		return !guides.isEmpty();
	}

	/** The elements a live guide lines up with, so the editor can light them up. */
	public List<Object> guideTargets() {
		List<Object> out = new ArrayList<>(2);
		for (GuideFx fx : guides.values()) {
			if (fx.live && fx.guide.target() != null) out.add(fx.guide.target());
		}
		return out;
	}

	/**
	 * Feather-style guides: a 1 px line across the whole screen, brighter between the two things being
	 * lined up, with a small dot at each end of that span. Edges use the secondary colour, centres the accent.
	 */
	public void drawGuides(GuiGraphicsExtractor g, int screenW, int screenH) {
		long nowNs = System.nanoTime();
		float dt = Math.min(100f, (nowNs - guidesAt) / 1_000_000f);
		guidesAt = nowNs;
		long now = System.currentTimeMillis();
		for (Iterator<GuideFx> it = guides.values().iterator(); it.hasNext();) {
			GuideFx fx = it.next();
			float target = fx.live ? 1f : 0f;
			if (!motion()) fx.alpha = target;
			else fx.alpha += (target - fx.alpha) * (1f - (float) Math.exp(-dt / (fx.live ? 22f : 45f)));
			if (!fx.live && fx.alpha < 0.02f) {
				it.remove();
				continue;
			}
			SnapEngine.Guide gd = fx.guide;
			int color = gd.centre() ? Tokens.accent() : Tokens.accent2();
			float a = fx.alpha;
			// A brief brighter glow when the snap first catches.
			float flare = motion() ? Math.max(0f, 1f - (now - fx.born) / 260f) : 0f;
			int full = Theme.withAlpha(color, Math.round(0x55 * a));
			int bright = Theme.withAlpha(color, Math.round(0xF0 * a));
			int glow = Theme.withAlpha(color, Math.round((0x18 + 0x40 * flare) * a));
			if (gd.vertical()) {
				float x = gd.pos();
				Paint.vline(g, x, 0, screenH, 1, full);
				Paint.rect(g, x - 1, gd.start(), 3, gd.end() - gd.start(), 1, glow);
				Paint.vline(g, x, gd.start(), gd.end() - gd.start(), 1, bright);
				Paint.circle(g, x + 0.5f, gd.start(), 1.5f, bright);
				Paint.circle(g, x + 0.5f, gd.end(), 1.5f, bright);
			} else {
				float y = gd.pos();
				Paint.hline(g, 0, y, screenW, 1, full);
				Paint.rect(g, gd.start(), y - 1, gd.end() - gd.start(), 3, 1, glow);
				Paint.hline(g, gd.start(), y, gd.end() - gd.start(), 1, bright);
				Paint.circle(g, gd.start(), y + 0.5f, 1.5f, bright);
				Paint.circle(g, gd.end(), y + 0.5f, 1.5f, bright);
			}
		}
	}

	// ---------- pulses ----------

	/** An outline that swells out from a rectangle and fades: drop, undo and reset feedback. */
	public void pulse(float x, float y, float w, float h, int color) {
		if (!motion()) return;
		pulses.add(new Pulse(x, y, w, h, color, System.currentTimeMillis(), 420));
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
			float grow = 1 + Ui.ease(t) * 4;
			int alpha = Math.round(0xC0 * (1 - t) * (1 - t));
			Paint.outline(g, p.x - grow, p.y - grow, p.w + grow * 2, p.h + grow * 2, 2 + grow, 1, Theme.withAlpha(p.color, alpha));
			if (t < 0.4f) {
				int fillA = Math.round(0x26 * (1 - t / 0.4f));
				Paint.rect(g, p.x, p.y, p.w, p.h, 2, Theme.withAlpha(p.color, fillA));
			}
		}
	}

	// ---------- status pill ----------

	public void flash(String text, int color) {
		flash = text;
		flashColor = color;
		flashAt = System.currentTimeMillis();
	}

	/** The last status message, for tests. */
	public String flashText() {
		return flash;
	}

	/** A small pill at the top centre: "Undo · FPS", "Grid on", ... */
	public void drawFlash(GuiGraphicsExtractor g, int screenW, float y) {
		if (flash == null) return;
		long age = System.currentTimeMillis() - flashAt;
		if (age > FLASH_MS) {
			flash = null;
			return;
		}
		float in = motion() ? Ui.ease(age / 160f) : 1f;
		float out = motion() ? Math.max(0f, (age - (FLASH_MS - 240)) / 240f) : 0f;
		float vis = in * (1 - out);
		if (vis <= 0.02f) return;
		TextRole role = TextRole.LABEL;
		float h = 16;
		float w = Text.width(role, flash) + 24;
		float x = (screenW - w) / 2f;
		float py = y - (1 - in) * 6 - out * 3;
		Paint.pushAlpha(vis);
		Paint.shadow(g, x, py, w, h, h / 2f, 8, 2, Tokens.SHADOW);
		Paint.pill(g, x, py, w, h, 0xF2111418);
		Paint.outline(g, x, py, w, h, h / 2f, 1, Tokens.HAIRLINE);
		Paint.circle(g, x + 9, py + h / 2f, 2.5f, flashColor);
		Text.drawMid(g, role, flash, x + 15, py + h / 2f, Tokens.TEXT_BODY);
		Paint.popAlpha();
	}
}
