package com.stellarclient.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Stellar Client brand colors (ARGB) and shared drawing helpers. */
public final class Theme {
	public static final int PRIMARY = 0xFF8B5CF6;   // Cosmic purple
	public static final int SECONDARY = 0xFF38BDF8; // Electric blue
	public static final int CYAN = 0xFF22D3EE;      // Stellar cyan
	public static final int LAVENDER = 0xFFA78BFA;  // Light purple, readable on dark panels
	public static final int BACKGROUND = 0xFF09090F; // Midnight black
	public static final int PANEL = 0xFF161624;     // Deep space
	public static final int TEXT = 0xFFFFFFFF;      // Pure white
	public static final int TEXT_DIM = 0xFFA1A1AA;
	public static final int TEXT_FAINT = 0xFF71717A;

	public static final int GOOD = 0xFF4ADE80;
	public static final int WARN = 0xFFFACC15;
	public static final int BAD = 0xFFF87171;

	private Theme() {
	}

	/** A panel with softened (1px-cut) corners so it reads as rounded at GUI scale. */
	public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x + 1, y, x + w - 1, y + h, color);
		g.fill(x, y + 1, x + 1, y + h - 1, color);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	/** A rectangle with rounded corners of radius 2 or 3, for larger UI panels. */
	public static void rounded(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
		if (r <= 1) {
			panel(g, x, y, w, h, color);
			return;
		}
		// Each corner row is inset a little more toward the top/bottom edge.
		int[] inset = r >= 3 ? new int[] {3, 1, 1} : new int[] {2, 1};
		for (int i = 0; i < inset.length; i++) {
			g.fill(x + inset[i], y + i, x + w - inset[i], y + i + 1, color);
			g.fill(x + inset[i], y + h - 1 - i, x + w - inset[i], y + h - i, color);
		}
		g.fill(x, y + inset.length, x + w, y + h - inset.length, color);
	}

	/** Same color with a new alpha (0..255). */
	public static int withAlpha(int color, int alpha) {
		return (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0xFFFFFF);
	}

	/** Green / yellow / red depending on how much is left (0..1). */
	public static int ratioColor(float remaining) {
		if (remaining > 0.5f) return GOOD;
		if (remaining > 0.2f) return WARN;
		return BAD;
	}
}
