package com.stellarclient.waypoints;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Draws a waypoint's icon the same way everywhere: the maps, the world markers and the editor. */
public final class WaypointIcon {
	private WaypointIcon() {
	}

	/** The icon centred on (0, 0) of the current pose; r is its radius (4 or 5 look right). */
	public static void draw(GuiGraphicsExtractor g, Font font, Waypoints.Waypoint w, int r, int alpha) {
		String icon = Waypoints.isDeath(w) ? "☠" : w.icon;
		draw(g, font, icon, w.color, r, alpha);
	}

	public static void draw(GuiGraphicsExtractor g, Font font, String icon, int color, int r, int alpha) {
		int shade = (alpha * 3 / 4) << 24;
		int c = (alpha << 24) | (color & 0xFFFFFF);
		if (icon == null) {
			// A diamond with a dark rim.
			for (int row = -r - 1; row <= r + 1; row++) {
				int half = r + 1 - Math.abs(row);
				g.fill(-half - 1, row, half + 2, row + 1, shade);
			}
			for (int row = -r; row <= r; row++) {
				int half = r - Math.abs(row);
				g.fill(-half, row, half + 1, row + 1, c);
			}
			// A small highlight on the upper half.
			if (r >= 4) g.fill(-1, -r + 2, 1, -r + 3, (alpha * 3 / 5) << 24 | 0xFFFFFF);
			return;
		}
		// A round badge in the colour with the symbol in white.
		disc(g, r + 2, shade);
		disc(g, r + 1, c);
		g.centeredText(font, icon, 0, -4, (alpha << 24) | dark(color));
	}

	/** White on dark colours, near-black on light ones, so the symbol always reads. */
	private static int dark(int color) {
		int r = (color >> 16) & 255, gr = (color >> 8) & 255, b = color & 255;
		return r * 299 + gr * 587 + b * 114 > 160_000 ? 0x1A1A24 : 0xFFFFFF;
	}

	private static void disc(GuiGraphicsExtractor g, int r, int color) {
		for (int y = -r; y < r; y++) {
			double dy = y + 0.5;
			int half = (int) Math.round(Math.sqrt(Math.max(0, r * r - dy * dy)));
			g.fill(-half, y, half + (half > 0 ? 1 : 0), y + 1, color);
		}
	}
}
