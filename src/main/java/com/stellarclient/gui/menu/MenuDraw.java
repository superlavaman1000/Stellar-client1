package com.stellarclient.gui.menu;

import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Drawing pieces for the Right Shift menu: the springy switch, slider, search glyph and match highlights. */
public final class MenuDraw {
	/** The menu panel's own colour: drawn over things to fade them in or out against the panel. */
	public static final int PANEL_RGB = 0x0C0C15;

	private MenuDraw() {
	}

	/**
	 * An on/off switch with a springy knob: the track fills with the theme colour from the left as the
	 * knob travels, and the knob stretches a little while it moves.
	 */
	public static void toggle(GuiGraphicsExtractor g, int x, int y, Object key, boolean on) {
		float t = MenuAnim.spring(key, on);
		float tc = MenuAnim.clamp(t);
		int w = Ui.TOGGLE_W;
		int h = Ui.TOGGLE_H;
		Theme.rounded(g, x, y, w, h, 2, 0xFF2E2E38);
		// Colour sweep: the lit part of the track follows the knob.
		if (tc > 0.02f) {
			int lit = Math.max(4, Math.round(5 + tc * (w - 5)));
			Theme.rounded(g, x, y, Math.min(w, lit), h, 2, Theme.mix(Theme.withAlpha(Theme.PRIMARY, 0x60), Theme.PRIMARY, tc));
			g.fill(x + 2, y + 1, x + Math.min(w, lit) - 2, y + 2, Theme.withAlpha(0xFFFFFF, Math.round(0x30 * tc)));
		}
		float stretch = Math.min(3f, Math.abs(MenuAnim.velocity(key)) * 0.35f);
		int knobW = 8 + Math.round(stretch);
		int knobX = x + 1 + Math.round(t * (w - 10));
		if (MenuAnim.velocity(key) < 0) knobX -= Math.round(stretch);
		knobX = Math.max(x + 1, Math.min(x + w - 1 - knobW, knobX));
		if (tc > 0.02f) g.outline(knobX - 1, y, knobW + 2, h, Theme.withAlpha(Theme.LAVENDER, Math.round(0x50 * tc)));
		Theme.rounded(g, knobX, y + 1, knobW, 8, 2, Theme.mix(0xFFA1A1AA, Theme.TEXT, tc));
	}

	/**
	 * A slider. shown is the (eased) fill fraction, grow 0..1 enlarges the knob when hovered or dragged.
	 */
	public static void slider(GuiGraphicsExtractor g, int x, int trackY, int w, float shown, float grow) {
		Theme.rounded(g, x, trackY - 1, w, 3, 1, 0x2EFFFFFF);
		int fill = Math.round(w * MenuAnim.clamp(shown));
		if (fill > 0) {
			g.fill(x, trackY - 1, x + fill, trackY + 2, Theme.PRIMARY);
			g.fill(x + Math.max(0, fill - 12), trackY - 1, x + fill, trackY + 2, Theme.withAlpha(Theme.CYAN, 0x70));
		}
		int kw = 5 + Math.round(2 * grow);
		int kh = 8 + Math.round(2 * grow);
		int kx = x + fill - kw / 2;
		if (grow > 0.02f) Theme.rounded(g, kx - 2, trackY - kh / 2 - 1, kw + 4, kh + 2, 2, Theme.withAlpha(Theme.PRIMARY, Math.round(0x55 * grow)));
		Theme.rounded(g, kx, trackY - kh / 2, kw, kh, 2, Theme.TEXT);
	}

	/** A small magnifying glass, 7 pixels wide. */
	public static void magnifier(GuiGraphicsExtractor g, int x, int y, int color) {
		g.fill(x + 1, y, x + 4, y + 1, color);
		g.fill(x + 1, y + 4, x + 4, y + 5, color);
		g.fill(x, y + 1, x + 1, y + 4, color);
		g.fill(x + 4, y + 1, x + 5, y + 4, color);
		g.fill(x + 4, y + 4, x + 5, y + 5, color);
		g.fill(x + 5, y + 5, x + 6, y + 6, color);
		g.fill(x + 6, y + 6, x + 7, y + 7, color);
	}

	/**
	 * Text with part of it marked: the matching letters get a soft theme-coloured pill behind them and
	 * a brighter colour. start = -1 draws the text plainly.
	 */
	public static void highlighted(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color, int start, int length) {
		if (start < 0 || length <= 0 || start >= text.length()) {
			g.text(font, text, x, y, color, false);
			return;
		}
		int end = Math.min(text.length(), start + length);
		String before = text.substring(0, start);
		String part = text.substring(start, end);
		int px = x + font.width(before);
		int pw = font.width(part);
		Theme.rounded(g, px - 1, y - 2, pw + 2, 11, 2, Theme.withAlpha(Theme.PRIMARY, 0x55));
		g.fill(px, y + 8, px + pw, y + 9, Theme.withAlpha(Theme.CYAN, 0xA0));
		g.text(font, before, x, y, color, false);
		g.text(font, part, px, y, Theme.TEXT, false);
		g.text(font, text.substring(end), px + pw, y, color, false);
	}

	/** Covers an area with the panel colour: alpha 1 hides it, 0 shows it. Used to fade things in. */
	public static void veil(GuiGraphicsExtractor g, int x, int y, int w, int h, float alpha) {
		if (alpha <= 0.01f) return;
		g.fill(x, y, x + w, y + h, Theme.withAlpha(PANEL_RGB, Math.round(0xF4 * MenuAnim.clamp(alpha))));
	}
}
