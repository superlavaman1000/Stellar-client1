package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.InputWithModifiers;

/** Small drawing helpers shared by Stellar's screens. */
public final class Ui {
	public static final int TOGGLE_W = 20;
	public static final int TOGGLE_H = 10;

	private static final class Anim {
		float value;
		long at;
	}

	private static final Map<Object, Anim> ANIM = new HashMap<>();

	private Ui() {
	}

	public static boolean animations() {
		return Modules.SETTINGS.animations.get() && !Modules.SETTINGS.reduceMotion.get();
	}

	/**
	 * A value that glides toward 0 or 1 instead of jumping: call it once per frame with the same key.
	 * ms is roughly how long the move takes. With menu animations off it jumps straight there.
	 */
	public static float approach(Object key, boolean on, float ms) {
		return approach(key, on ? 1f : 0f, ms);
	}

	/** Same as above, toward any target value (used for sliding highlights). */
	public static float approach(Object key, float target, float ms) {
		long now = System.nanoTime();
		Anim a = ANIM.get(key);
		if (a == null) {
			a = new Anim();
			a.value = target;
			a.at = now;
			ANIM.put(key, a);
			return target;
		}
		float dt = Math.min(100f, (now - a.at) / 1_000_000f);
		a.at = now;
		if (!animations() || ms <= 0) a.value = target;
		else {
			// Exponential ease-out: fast at first, then settles softly.
			a.value += (target - a.value) * (1f - (float) Math.exp(-dt / (ms / 4f)));
			if (Math.abs(target - a.value) < 0.002f) a.value = target;
		}
		return a.value;
	}

	/** Ease-out cubic for 0..1. */
	public static float ease(float t) {
		t = Math.max(0f, Math.min(1f, t));
		float u = 1 - t;
		return 1 - u * u * u;
	}

	/** An on/off switch: purple track with the knob on the right when on. */
	public static void toggle(GuiGraphicsExtractor g, int x, int y, boolean on) {
		toggle(g, x, y, on ? 1f : 0f);
	}

	/** An on/off switch drawn part way: t = 0 off, 1 on. The knob slides and the track fades to purple. */
	public static void toggle(GuiGraphicsExtractor g, int x, int y, float t) {
		Theme.rounded(g, x, y, TOGGLE_W, TOGGLE_H, 2, Theme.mix(0xFF3F3F46, Theme.PRIMARY, t));
		int knobX = x + 1 + Math.round(t * (TOGGLE_W - 10));
		Theme.rounded(g, knobX, y + 1, 8, 8, 2, Theme.mix(0xFFA1A1AA, Theme.TEXT, t));
	}

	/** A switch that animates on its own: key identifies it from frame to frame. */
	public static void toggle(GuiGraphicsExtractor g, int x, int y, Object key, boolean on) {
		toggle(g, x, y, approach(key, on, 160f));
	}

	/** A soft drop shadow around a panel: a few faint rings, darkest closest to the edge. */
	public static void shadow(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		for (int i = 1; i <= 6; i++) {
			Theme.rounded(g, x - i, y - i + 2, w + i * 2, h + i * 2, 3, Theme.withAlpha(0x000000, 0x16 - i * 2));
		}
	}

	/** Cuts text to fit maxWidth, adding an ellipsis when it was too long. */
	public static String ellipsize(Font font, String text, int maxWidth) {
		if (font.width(text) <= maxWidth) return text;
		String dots = "…";
		int end = text.length();
		while (end > 0 && font.width(text.substring(0, end) + dots) > maxWidth) end--;
		return text.substring(0, end).stripTrailing() + dots;
	}

	public static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	/** Button press: Stellar's click sound plus a spark burst at the pointer. */
	public static void click() {
		StellarSounds.click();
		ClickFx.spawnAtMouse();
	}

	/** A soft round glow: stacked ellipses, each a little smaller and adding a little more color. */
	public static void glow(GuiGraphicsExtractor g, int cx, int cy, int rx, int ry, int color, int maxAlpha) {
		int steps = 7;
		int a = Math.max(1, maxAlpha / steps);
		for (int k = 0; k < steps; k++) {
			float f = 1 - k / (float) steps;
			ellipse(g, cx, cy, Math.round(rx * f), Math.round(ry * f), Theme.withAlpha(color, a));
		}
	}

	/** A filled ellipse drawn as horizontal lines. */
	public static void ellipse(GuiGraphicsExtractor g, int cx, int cy, int rx, int ry, int color) {
		if (rx <= 0 || ry <= 0) return;
		for (int dy = -ry; dy < ry; dy += 2) {
			double k = (dy + 1) / (double) ry;
			int half = (int) Math.round(rx * Math.sqrt(Math.max(0, 1 - k * k)));
			if (half > 0) g.fill(cx - half, cy + dy, cx + half, cy + dy + 2, color);
		}
	}

	/** Left-to-right gradient, drawn in thin vertical strips. */
	public static void hGradient(GuiGraphicsExtractor g, int x, int y, int w, int h, int from, int via, int to) {
		for (int i = 0; i < w; i += 2) {
			float t = i / (float) Math.max(1, w - 1);
			int c = t < 0.5f ? Theme.mix(from, via, t * 2) : Theme.mix(via, to, (t - 0.5f) * 2);
			g.fill(x + i, y, Math.min(x + w, x + i + 2), y + h, c);
		}
	}

	/** Ctrl held: from the event's modifiers, or the live key state when the event carries none. */
	public static boolean ctrl(InputWithModifiers event) {
		return event.hasControlDown() || com.stellarclient.compat.Keys.isDown(InputConstants.KEY_LCONTROL)
			|| com.stellarclient.compat.Keys.isDown(InputConstants.KEY_RCONTROL);
	}

	public static boolean shift(InputWithModifiers event) {
		return event.hasShiftDown() || com.stellarclient.compat.Keys.isDown(InputConstants.KEY_LSHIFT)
			|| com.stellarclient.compat.Keys.isDown(InputConstants.KEY_RSHIFT);
	}
}
