package com.stellarclient.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Stellar Client brand colors (ARGB) and shared drawing helpers. */
public final class Theme {
	public static final int PRIMARY = 0xFF8B5CF6;   // Cosmic purple
	public static final int SECONDARY = 0xFF38BDF8; // Electric blue
	public static final int BACKGROUND = 0xFF09090F; // Midnight black
	public static final int TEXT = 0xFFFFFFFF;      // Pure white
	public static final int TEXT_DIM = 0xFFA1A1AA;

	/** Transparent dark panel used behind every HUD element. */
	public static final int PANEL = 0x9909090F;
	/** Panel color for a pressed key in the keystrokes display. */
	public static final int PANEL_ACTIVE = 0xCC8B5CF6;

	public static final int GOOD = 0xFF4ADE80;
	public static final int WARN = 0xFFFACC15;
	public static final int BAD = 0xFFF87171;

	private Theme() {
	}

	/** Draws a panel with softened (1px-cut) corners so it reads as rounded at GUI scale. */
	public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x + 1, y, x + w - 1, y + h, color);
		g.fill(x, y + 1, x + 1, y + h - 1, color);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	/** Panel with a thin purple-to-blue accent strip on its left edge. */
	public static void accentPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		panel(g, x, y, w, h, PANEL);
		g.fillGradient(x, y + 1, x + 1, y + h - 1, PRIMARY, SECONDARY);
	}

	/** Green / yellow / red depending on how much is left (0..1). */
	public static int ratioColor(float remaining) {
		if (remaining > 0.5f) return GOOD;
		if (remaining > 0.2f) return WARN;
		return BAD;
	}
}
