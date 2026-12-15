package com.stellarclient.gui;

import com.stellarclient.hud.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The Stellar voxel "S" drawn in 3D with plain fills: each cube gets a front, a top and a side face,
 * and the whole logo sways left and right like the launcher's CSS logo.
 */
public final class VoxelLogo {
	private static final String[] S = {"#####", "##...", "#####", "...##", "#####"};
	private static final int[] FRONT = {0xFF26E6F7, 0xFF2CB8F8, 0xFF3B82F6, 0xFF5B5EF4, 0xFF8B3FF0};
	private static final int[] TOP = {0xFF8FF5FF, 0xFF7FD8FF, 0xFF7AA8FF, 0xFF9294FF, 0xFFB585FF};
	private static final int[] SIDE = {0xFF1A5FC4, 0xFF1D4FB8, 0xFF2440A8, 0xFF2F2F98, 0xFF3B1F88};
	private static final int EDGE = 0x730A0C30;

	private VoxelLogo() {
	}

	/**
	 * Draws the logo centred on (cx, cy). size = one cube's edge in GUI pixels.
	 * intro = 0..1 fly-in progress (1 = settled); each cube drops in a little after the one before.
	 */
	public static void draw(GuiGraphicsExtractor g, int cx, int cy, int size, boolean animate, float intro) {
		double t = animate ? System.currentTimeMillis() / 1000.0 : 0;
		float sway = (float) Math.sin(t * 0.9);
		int dx = Math.round(size * 0.5f * sway); // depth direction: right when swaying one way, left the other
		int dy = -Math.round(size * 0.42f);
		int bob = animate ? Math.round((float) Math.sin(t * 1.3) * size * 0.18f) : 0;
		int x0 = cx - size * 5 / 2 - dx / 2;
		int y0 = cy - size * 5 / 2 + bob - dy / 2;

		int n = 0;
		int[][] order = new int[19][2];
		for (int r = 0; r < 5; r++) for (int c = 0; c < 5; c++) if (S[r].charAt(c) == '#') order[n++] = new int[] {r, c};

		// Painter's order: bottom rows first, and cubes on the side the depth points to drawn last.
		for (int r = 4; r >= 0; r--) {
			for (int k = 0; k < 5; k++) {
				int c = dx >= 0 ? k : 4 - k;
				if (S[r].charAt(c) != '#') continue;
				int index = indexOf(order, r, c);
				float local = Math.max(0, Math.min(1, intro * 2.2f - index * 0.065f));
				if (local <= 0) continue;
				float ease = 1 - (1 - local) * (1 - local) * (1 - local);
				int drop = Math.round((1 - ease) * -size * 6);
				int alpha = Math.round(255 * Math.min(1, local * 1.6f));
				cube(g, x0 + c * size, y0 + r * size + drop, size, dx, dy, r, alpha,
					r == 0 || S[r - 1].charAt(c) != '#');
			}
		}

		// The little sparkle to the top right.
		int sx = x0 + size * 5 + size / 3 + dx;
		int sy = y0 - size + dy / 2;
		float tw = animate ? 0.7f + 0.3f * (float) Math.sin(t * 3) : 1;
		int sc = Theme.withAlpha(0xFFFFFFFF, Math.round(255 * tw * intro));
		int arm = Math.max(2, size / 2);
		g.fill(sx - arm, sy - 1, sx + arm + 1, sy + 2, sc);
		g.fill(sx - 1, sy - arm, sx + 2, sy + arm + 1, sc);
		g.fill(sx - arm - 2, sy - 2, sx + arm + 3, sy + 3, Theme.withAlpha(0xFFA5F3FC, Math.round(40 * tw * intro)));
	}

	private static int indexOf(int[][] order, int r, int c) {
		for (int i = 0; i < order.length; i++) if (order[i][0] == r && order[i][1] == c) return i;
		return 0;
	}

	private static void cube(GuiGraphicsExtractor g, int x, int y, int s, int dx, int dy, int row, int alpha, boolean showTop) {
		int ady = Math.abs(dy);
		// Side face: a parallelogram from the front's side edge, leaning back by (dx, dy).
		if (dx != 0) {
			int adx = Math.abs(dx);
			int baseX = dx > 0 ? x + s : x;
			for (int k = 0; k < adx; k++) {
				int colX = dx > 0 ? baseX + k : baseX - 1 - k;
				int shift = Math.round((float) dy * (k + 1) / adx);
				int shade = Theme.mix(SIDE[row], 0xFF000000, 0.15f * k / adx);
				g.fill(colX, y + shift, colX + 1, y + s + shift, Theme.withAlpha(shade, alpha));
			}
		}
		// Top face: rows stepping up and sideways.
		if (showTop) {
			for (int i = 0; i < ady; i++) {
				int shift = Math.round((float) dx * (i + 1) / ady);
				g.fill(x + shift, y - 1 - i, x + s + shift, y - i, Theme.withAlpha(TOP[row], alpha));
			}
		}
		// Front face with a darker rim and a soft bottom shade.
		g.fill(x, y, x + s, y + s, Theme.withAlpha(FRONT[row], alpha));
		g.fill(x, y + s - Math.max(1, s / 5), x + s, y + s, Theme.withAlpha(0xFF000000, alpha / 6));
		int edge = Theme.withAlpha(EDGE, Math.round(((EDGE >>> 24) & 0xFF) * alpha / 255f));
		g.fill(x, y, x + s, y + 1, edge);
		g.fill(x, y + s - 1, x + s, y + s, edge);
		g.fill(x, y, x + 1, y + s, edge);
		g.fill(x + s - 1, y, x + s, y + s, edge);
		// Glint on the top-left of the front face.
		g.fill(x + 1, y + 1, x + Math.max(2, s / 3), y + 2, Theme.withAlpha(0xFFFFFFFF, alpha / 4));
	}
}
