package com.stellarclient.gui;

import com.stellarclient.hud.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2f;

/**
 * The Stellar voxel "S" drawn in 3D: each cube is a front, a top and a side face, drawn as sheared quads so the
 * logo can turn smoothly (true yaw, not a sideways smear) at sub-pixel positions. A light glint sweeps across
 * the cubes and a four-pointed star twinkles at the top right, like the brand mark.
 */
public final class VoxelLogo {
	private static final String[] S = {"#####", "##...", "#####", "...##", "#####"};
	private static final int[] FRONT = {0xFF26E6F7, 0xFF2CB8F8, 0xFF3B82F6, 0xFF5B5EF4, 0xFF8B3FF0};
	private static final int[] TOP = {0xFF8FF5FF, 0xFF7FD8FF, 0xFF7AA8FF, 0xFF9294FF, 0xFFB585FF};
	private static final int[] SIDE = {0xFF1A5FC4, 0xFF1D4FB8, 0xFF2440A8, 0xFF2F2F98, 0xFF3B1F88};
	private static final int RIM = 0xFF0A0C30;
	/** Cube order for the drop-in: reading order, so the S builds like it is being written. */
	private static final int[][] ORDER = order();

	private static final Matrix3x2f M = new Matrix3x2f();

	private VoxelLogo() {
	}

	private static int[][] order() {
		int[][] o = new int[5][5];
		int n = 0;
		for (int r = 0; r < 5; r++) for (int c = 0; c < 5; c++) if (S[r].charAt(c) == '#') o[r][c] = n++;
		return o;
	}

	/**
	 * Draws the logo centred on (cx, cy). size = one cube's edge in GUI pixels.
	 * intro = 0..1 fly-in progress (1 = settled); each cube drops in a little after the one before.
	 */
	public static void draw(GuiGraphicsExtractor g, int cx, int cy, int size, boolean animate, float intro) {
		double t = animate ? System.currentTimeMillis() / 1000.0 : 0;
		float yaw = (float) Math.sin(t * 0.9) * 0.6f;
		float bob = animate ? (float) Math.sin(t * 1.3) * size * 0.18f : 0;
		draw(g, cx, cy + bob, size, yaw, 0.42f, intro, animate ? glintAt(t) : -1, 1f);
	}

	/** A glint position that sweeps across the logo every few seconds (negative between sweeps). */
	public static float glintAt(double seconds) {
		double period = 4.5;
		return (float) ((seconds % period) / 1.1) - 0.15f;
	}

	/**
	 * Full control. (cx, cy) is the centre of the front of the S; size is one cube's edge.
	 * yaw in radians (positive turns the right side away, showing the right-hand faces; keep within about ±1.2),
	 * tilt 0..1 is how much of the cube tops shows, intro 0..1 is the drop-in, glint 0..1 is where a light sweep
	 * crosses the logo (outside 0..1 = none), alpha 0..1 fades the whole logo.
	 */
	public static void draw(GuiGraphicsExtractor g, float cx, float cy, float size, float yaw, float tilt,
		float intro, float glint, float alpha) {
		if (alpha <= 0.01f || intro <= 0) return;
		float fw = size * (float) Math.cos(yaw);
		float dx = size * (float) Math.sin(yaw) * 0.9f;
		float dy = -size * tilt;
		float x0 = cx - fw * 2.5f - dx / 2;
		float y0 = cy - size * 2.5f - dy / 2;

		// Painter's order: bottom rows first, and the columns on the side the depth points to drawn last.
		for (int r = 4; r >= 0; r--) {
			for (int k = 0; k < 5; k++) {
				int c = dx >= 0 ? k : 4 - k;
				if (!filled(r, c)) continue;
				float local = clamp01(intro * 2.2f - ORDER[r][c] * 0.065f);
				if (local <= 0) continue;
				float u = 1 - local;
				float ease = 1 - u * u * u;
				float drop = (1 - ease) * -size * 6;
				float a = alpha * Math.min(1, local * 1.6f);
				float x = x0 + c * fw;
				float y = y0 + r * size + drop;
				boolean side = dx > 0 ? !filled(r, c + 1) : !filled(r, c - 1);
				boolean top = !filled(r - 1, c);
				// The glint is a diagonal band: cubes light up as it passes over their column (leaning with the rows).
				float shine = 0;
				if (glint > -0.3f && glint < 1.3f) {
					float pos = (c + (4 - r) * 0.45f) / 6.8f;
					shine = Math.max(0, 1 - Math.abs(pos - glint) * 5.5f);
				}
				cube(g, x, y, fw, size, dx, dy, r, a, side, top, shine);
			}
		}

		// The four-pointed star at the top right.
		float twinkle = glint >= 0 && glint <= 1 ? 1.15f : 1f;
		float sx = x0 + fw * 5 + size * 0.45f + Math.max(0, dx);
		float sy = y0 - size * 0.7f + dy * 0.5f;
		float arm = Math.max(2.5f, size * 0.6f) * twinkle;
		float star = alpha * clamp01(intro * 1.4f - 0.3f);
		if (star > 0.02f) {
			sparkle(g, sx, sy, arm, Theme.withAlpha(0xFFA5F3FC, Math.round(70 * star)), 1.9f);
			sparkle(g, sx, sy, arm, Theme.withAlpha(0xFFFFFFFF, Math.round(255 * star)), 1f);
		}
	}

	/** A four-pointed star centred on (x, y): two long thin diamonds crossed. */
	public static void sparkle(GuiGraphicsExtractor g, float x, float y, float arm, int color, float fat) {
		float thin = Math.max(0.6f, arm * 0.16f) * fat;
		// Vertical diamond from its top point, then the horizontal one from its left point.
		quad(g, x, y - arm, thin, arm, -thin, arm, color, color);
		quad(g, x - arm, y, arm, -thin, arm, thin, color, color);
	}

	private static boolean filled(int r, int c) {
		return r >= 0 && r < 5 && c >= 0 && c < 5 && S[r].charAt(c) == '#';
	}

	private static void cube(GuiGraphicsExtractor g, float x, float y, float fw, float s, float dx, float dy, int row,
		float alpha, boolean showSide, boolean showTop, float shine) {
		// Side face: from the front's side edge, leaning back by (dx, dy).
		if (showSide && Math.abs(dx) > 0.25f) {
			int top = fade(Theme.mix(SIDE[row], 0xFF000000, 0.05f), alpha);
			int bottom = fade(Theme.mix(SIDE[row], 0xFF000000, 0.3f), alpha);
			if (dx > 0) quad(g, x + fw, y, dx, dy, 0, s, top, bottom);
			else quad(g, x + dx, y + dy, -dx, -dy, 0, s, top, bottom);
		}
		// Top face: back edge first so the gradient brightens toward the front.
		if (showTop && dy < -0.25f) {
			quad(g, x + dx, y + dy, fw, 0, -dx, -dy, fade(Theme.mix(TOP[row], 0xFF000000, 0.12f), alpha), fade(TOP[row], alpha));
		}
		// Front face: a dark rim, then the face inset inside it with a soft top-to-bottom shade.
		int front = FRONT[row];
		if (shine > 0) front = Theme.mix(front, 0xFFFFFFFF, shine * 0.55f);
		quad(g, x, y, fw, 0, 0, s, fade(Theme.mix(front, RIM, 0.55f), alpha), fade(Theme.mix(front, RIM, 0.7f), alpha));
		float e = Math.max(0.5f, s * 0.07f);
		if (fw > e * 2.5f) {
			quad(g, x + e, y + e, fw - e * 2, 0, 0, s - e * 2,
				fade(Theme.mix(front, 0xFFFFFFFF, 0.12f), alpha), fade(Theme.mix(front, 0xFF000000, 0.18f), alpha));
			// Glint on the top-left of the face.
			quad(g, x + e * 1.6f, y + e * 1.6f, Math.max(1, fw * 0.3f), 0, 0, Math.max(0.6f, s * 0.06f),
				fade(0xFFFFFFFF, alpha * 0.3f), fade(0xFFFFFFFF, alpha * 0.3f));
		}
	}

	/**
	 * A parallelogram from (ox, oy) spanned by edges (ux, uy) and (vx, vy), with a gradient from top to bottom
	 * along the v edge. Drawn as one unit quad through an affine pose, so it is cheap and sub-pixel smooth.
	 * Give the edges so that ux * vy - uy * vx is positive.
	 */
	public static void quad(GuiGraphicsExtractor g, float ox, float oy, float ux, float uy, float vx, float vy, int top, int bottom) {
		if ((top >>> 24) == 0 && (bottom >>> 24) == 0) return;
		g.pose().pushMatrix();
		g.pose().mul(M.set(ux, uy, vx, vy, ox, oy));
		g.fillGradient(0, 0, 1, 1, top, bottom);
		g.pose().popMatrix();
	}

	private static int fade(int color, float alpha) {
		return Theme.withAlpha(color, Math.round(((color >>> 24) & 0xFF) * clamp01(alpha)));
	}

	private static float clamp01(float v) {
		return v < 0 ? 0 : v > 1 ? 1 : v;
	}
}
