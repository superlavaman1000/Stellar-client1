package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.hud.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.InputWithModifiers;

/** Small drawing helpers shared by Stellar's screens. */
public final class Ui {
	public static final int TOGGLE_W = 20;
	public static final int TOGGLE_H = 10;

	private Ui() {
	}

	/** An on/off switch: purple track with the knob on the right when on. */
	public static void toggle(GuiGraphicsExtractor g, int x, int y, boolean on) {
		Theme.rounded(g, x, y, TOGGLE_W, TOGGLE_H, 2, on ? Theme.PRIMARY : 0xFF3F3F46);
		int knobX = on ? x + TOGGLE_W - 9 : x + 1;
		Theme.rounded(g, knobX, y + 1, 8, 8, 2, on ? Theme.TEXT : 0xFFA1A1AA);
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
		return event.hasControlDown() || InputConstants.isKeyDown(InputConstants.KEY_LCONTROL)
			|| InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
	}

	public static boolean shift(InputWithModifiers event) {
		return event.hasShiftDown() || InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
			|| InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
	}
}
