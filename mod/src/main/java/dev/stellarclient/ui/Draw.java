package dev.stellarclient.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Small immediate-mode drawing helpers in GUI pixels. */
public final class Draw {
	private Draw() {
	}

	public static void rect(GuiGraphics g, int x, int y, int w, int h, int color) {
		g.fill(x, y, x + w, y + h, color);
	}

	/** Filled box with 1px cut corners and an optional 1px border (pass 0 for none). Safe with translucent fills. */
	public static void box(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
		int edge = border != 0 ? border : fill;
		g.fill(x + 1, y, x + w - 1, y + 1, edge);
		g.fill(x + 1, y + h - 1, x + w - 1, y + h, edge);
		g.fill(x, y + 1, x + 1, y + h - 1, edge);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, edge);
	}

	public static void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
		g.renderOutline(x, y, w, h, color);
	}

	/** 2px cyan keyboard focus ring outside the box. */
	public static void focusRing(GuiGraphics g, int x, int y, int w, int h) {
		g.renderOutline(x - 2, y - 2, w + 4, h + 4, Theme.CYAN);
		g.renderOutline(x - 1, y - 1, w + 2, h + 2, Theme.CYAN);
	}

	public static String ellipsize(Font font, String s, int maxW) {
		if (font.width(s) <= maxW) {
			return s;
		}
		String dots = "...";
		return font.plainSubstrByWidth(s, Math.max(0, maxW - font.width(dots))) + dots;
	}

	/**
	 * The Stellar mark simplified for small sizes: a four-point star with a longer lower point.
	 * {@code r} is the side/top arm length; the lower arm is 1.6x.
	 */
	public static void star(GuiGraphics g, int cx, int cy, int r, int color) {
		int down = Math.round(r * 1.6f);
		int core = Math.max(1, r / 3);
		for (int dy = -r; dy <= down; dy++) {
			float t = dy < 0 ? -dy / (float) r : dy / (float) down;
			int half = Math.round(core * (1 - t) * (1 - t));
			g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
		}
		for (int dx = -r; dx <= r; dx++) {
			float t = Math.abs(dx) / (float) r;
			int half = Math.round(core * (1 - t) * (1 - t));
			g.fill(cx + dx, cy - half, cx + dx + 1, cy + half + 1, color);
		}
	}

	/** On/off switch, 20x10, paired with a text state for accessibility. Returns the drawn width. */
	public static int toggle(GuiGraphics g, Font font, int x, int y, boolean on, boolean hovered) {
		int track = on ? Theme.LAVENDER : Theme.RAISED;
		if (hovered) {
			track = Theme.brighten(track, 0.12f);
		}
		box(g, x, y, 20, 10, track, on ? 0 : Theme.DIVIDER);
		int knobX = on ? x + 11 : x + 1;
		box(g, knobX, y + 1, 8, 8, on ? Theme.ON_LAVENDER : Theme.TEXT_2, 0);
		return 20;
	}

	public static void button(GuiGraphics g, Font font, int x, int y, int w, int h, String label, boolean primary,
			boolean hovered, boolean enabled) {
		int fill = primary ? Theme.LAVENDER : Theme.RAISED;
		int text = primary ? Theme.ON_LAVENDER : Theme.TEXT;
		if (!enabled) {
			fill = Theme.PANEL;
			text = Theme.alpha(Theme.TEXT_2, 0x90);
		} else if (hovered) {
			fill = Theme.brighten(fill, 0.12f);
		}
		box(g, x, y, w, h, fill, primary || !enabled ? 0 : Theme.DIVIDER);
		String s = ellipsize(font, label, w - 6);
		g.drawString(font, s, x + (w - font.width(s)) / 2, y + (h - 8) / 2, text, false);
	}

	public static void textScaled(GuiGraphics g, Font font, String s, float x, float y, float scale, int color,
			boolean shadow) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(scale, scale, 1);
		g.drawString(font, s, 0, 0, color, shadow);
		g.pose().popPose();
	}
}
