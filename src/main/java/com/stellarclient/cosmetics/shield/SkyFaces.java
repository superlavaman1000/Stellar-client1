package com.stellarclient.cosmetics.shield;

import static com.stellarclient.cosmetics.shield.ShieldFaces.outline;
import static com.stellarclient.cosmetics.shield.ShieldFaces.over;
import static com.stellarclient.cosmetics.shield.ShieldFaces.stars;

import com.stellarclient.cosmetics.shield.ShieldFaces.Face;

/**
 * Shield faces of skies and weather: Shooting Stars, Snowfall, Clouds and Cherry Drift. Same units as
 * {@link ShieldFaces}: x from -5 to 5, y from -10 (top) to 10. Plain Java, no game classes.
 */
final class SkyFaces {
	private SkyFaces() {
	}

	/** A soft round spot: 1 in the middle, 0 from radius r out. */
	static float spot(float x, float y, float r) {
		float d = P.len(x, y) / r;
		return d >= 1 ? 0 : (1 - d * d) * (1 - d * d);
	}

	/** Small still stars of different brightness, no rays: 0 to 1 at a point. */
	static float dots(float x, float y, float cell, float density, int seed) {
		int ix = (int) Math.floor(x / cell), iy = (int) Math.floor(y / cell);
		if (P.hash(ix, iy, seed) > density) return 0;
		float sx = (ix + 0.2f + 0.6f * P.hash(ix, iy, seed + 1)) * cell, sy = (iy + 0.2f + 0.6f * P.hash(ix, iy, seed + 2)) * cell;
		float d = P.len(x - sx, y - sy);
		return P.sat(1 - d / 0.16f) * (0.35f + 0.65f * P.hash(ix, iy, seed + 3));
	}

	/** The index of the painted pixel nearest (x, y) in the face's ART_W x ART_H grid. */
	static int cell(float x, float y) {
		int i = (int) ((x + 5) * ShieldTexture.SCALE), j = (int) ((y + 10) * ShieldTexture.SCALE);
		i = Math.max(0, Math.min(ShieldTexture.ART_W - 1, i));
		j = Math.max(0, Math.min(ShieldTexture.ART_H - 1, j));
		return j * ShieldTexture.ART_W + i;
	}

	/** t wrapped into 0 to period. */
	static float wrap(float t, float period) {
		float m = t % period;
		return m < 0 ? m + period : m;
	}

	// ------------------------------------------------------------------ Shooting Stars

	/** A night sky over a dark ridge with a lone pine; meteors streak across it now and then and the stars twinkle. */
	static final class ShootingStars extends Face {
		/** Per meteor: start x, start y, direction x, direction y, distance, seconds in flight, period, offset, size. */
		private static final float[][] METEORS = {
			{5.5f, -11.0f, -0.55f, 0.835f, 17, 2.0f, 3.6f, 0.9f, 1.0f},
			{6.5f, -5.5f, -0.6f, 0.8f, 14, 1.8f, 4.4f, 1.2f, 0.85f},
			{3.0f, -12.5f, -0.5f, 0.866f, 18, 2.2f, 5.3f, 3.6f, 1.1f},
			{7.5f, -1.5f, -0.64f, 0.768f, 12, 1.5f, 6.2f, 4.9f, 0.7f},
		};

		static float ridge(float x) {
			return 6.6f + 0.55f * (float) Math.sin(x * 0.55f + 0.4f) + 0.25f * (float) Math.sin(x * 1.7f + 2.1f);
		}

		/** Distance to the pine on the ridge (negative inside). */
		static float pine(float x, float y) {
			float px = 2.6f, top = 2.4f, base = ridge(px) + 0.2f;
			if (y < top - 0.2f || y > base + 0.2f) return 1;
			float u = (y - top) / (base - top);
			float tier = u * 5 - (float) Math.floor(u * 5);
			float w = 0.06f + u * 1.05f * (0.4f + 0.6f * tier);
			float trunk = Math.abs(x - px) - 0.14f;
			float d = Math.abs(x - px) - w;
			return Math.min(Math.max(d, -Math.min(y - top, base - y)), Math.max(trunk, Math.abs(y - base) - 0.4f)) * 1.5f;
		}

		@Override
		public int color(float x, float y) {
			// deep blue overhead, warming to violet then a faint ember glow at the horizon
			float h = (y + 10) / 17f;
			int c = P.ramp(h, 0xFF03061A, 0xFF07103A, 0xFF16195A, 0xFF3A2466, 0xFF7A3A5A);
			// a faint band of the galaxy running corner to corner
			float band = Math.abs(x * 0.62f + (y + 2) * 0.35f) ;
			float milky = P.sat(1 - band / 2.6f) * P.fbm(x * 0.6f + 3, y * 0.45f, 4, 201);
			c = P.add(c, 0xFF4A4C9A, P.sat(milky * 1.6f - 0.35f) * 0.55f);
			c = P.add(c, 0xFF9090D0, P.sat(milky * 2 - 0.9f) * 0.4f);
			// still stars, dim; the bright ones are in the glow
			c = P.mix(c, 0xFFDCE4FF, dots(x, y, 0.7f, 0.35f, 203) * 0.6f);
			// the ridge and the pine against the horizon glow
			float r = y - ridge(x);
			int ground = P.mix(0xFF120A20, 0xFF06040C, P.sat(r / 2.5f));
			c = over(c, ground, -r);
			c = P.mix(c, 0xFF5A3050, P.sat(1 - Math.abs(r) * 3) * 0.5f * P.sat(-r + 0.5f));
			c = over(c, 0xFF07050E, pine(x, y));
			return c;
		}

		/** How bright meteor m is at this point at time t, 0 to 1 (its tail fading out behind it). */
		static float meteor(float[] m, float x, float y, float t) {
			float s = wrap(t + m[7], m[6]) / m[5];
			if (s >= 1) return 0;
			float dx = m[2], dy = m[3];
			float hx = m[0] + dx * m[4] * s, hy = m[1] + dy * m[4] * s;
			float rx = x - hx, ry = y - hy;
			float along = rx * dx + ry * dy, across = Math.abs(rx * dy - ry * dx);
			float fade = (float) Math.sqrt(Math.sin(Math.PI * s));
			float head = spot(rx, ry, 0.5f * m[8]);
			float tail = 0;
			float len = 6.0f * m[8] * Math.min(1, s * 3.5f);
			if (along < 0 && along > -len) {
				float f = 1 + along / len;
				float w = (0.07f + 0.24f * f) * m[8];
				tail = f * f * P.sat(1 - across / w);
			}
			return Math.max(head, tail) * fade;
		}

		@Override
		public int animate(int c, float x, float y, float t) {
			if (y > ridge(x) || pine(x, y) < 0) return c;
			for (float[] m : METEORS) {
				float b = meteor(m, x, y, t);
				if (b > 0.01f) c = P.mix(c, P.mix(0xFF7FA0FF, 0xFFFFFFFF, b), P.sat(b * 1.3f));
			}
			return c;
		}

		@Override
		public int glow(float x, float y, float t) {
			if (y > ridge(x) - 0.1f || pine(x, y) < 0) return 0;
			float s = stars(x, y, 2.3f, 0.3f, t, 205);
			float best = s * 0.85f;
			int col = 0xFFF4F6FF;
			for (float[] m : METEORS) {
				float b = meteor(m, x, y, t);
				if (b > best) {
					best = b;
					col = P.mix(0xFF9AB8FF, 0xFFFFFFFF, b);
				}
			}
			return P.alpha(col, Math.round(best * 235));
		}

		@Override
		public boolean glows() {
			return true;
		}
	}

	// ------------------------------------------------------------------ Snowfall

	/**
	 * Looking out of a warm room through an arched window: snow falls on pines and drifts outside, frost creeps
	 * in from the corners of the glass, and a candle and a steaming mug sit on the sill.
	 */
	static final class Snowfall extends Face {
		static final float GW = 3.35f, ARCH = -5.1f, SILL = 5.5f, CROSS = -0.6f;
		/** Where the candle stands and the top of its flame. */
		static final float CX = 2.3f, FY = SILL - 1.85f;

		/** Distance to the window glass (negative inside): an arch on top of a rectangle. */
		static float glass(float x, float y) {
			float rect = P.box(x, y - (ARCH + SILL) / 2, GW, (SILL - ARCH) / 2);
			float arch = P.len(x, y - ARCH) - GW;
			return y < ARCH ? arch : rect;
		}

		/** Distance into the glass from the nearest wood, the bars between the panes included. */
		static float pane(float x, float y) {
			return Math.min(-glass(x, y), Math.min(Math.abs(x) - 0.2f, Math.abs(y - CROSS) - 0.2f));
		}

		/** The ground outside: snow banks. */
		static float snowLine(float x) {
			return 3.4f + 0.35f * (float) Math.sin(x * 0.9f + 0.5f) + 0.15f * (float) Math.sin(x * 2.3f);
		}

		/** Distance to a pine at px whose tip is at top and foot at base. */
		static float pine(float x, float y, float px, float top, float base, float width) {
			if (y < top - 0.3f || y > base + 0.3f) return 1;
			float u = P.sat((y - top) / (base - top));
			float tier = u * 3.2f - (float) Math.floor(u * 3.2f);
			float w = 0.1f + u * width * (0.6f + 0.4f * tier);
			return Math.max(Math.abs(x - px) - w, Math.max(top - y, y - base)) * 1.6f;
		}

		/** Snow lying on a pine's branches: 0 to 1. */
		static float pineSnow(float y, float top, float base) {
			float u = P.sat((y - top) / (base - top));
			float tier = u * 3.2f - (float) Math.floor(u * 3.2f);
			return tier < 0.28f ? 1 : 0;
		}

		/** The outside scene through the glass. */
		static int outside(float x, float y) {
			int c = P.ramp((y + 8.5f) / 11.5f, 0xFF0C1634, 0xFF1A2A55, 0xFF34497A, 0xFF566C98);
			// the moon behind thin cloud
			float moon = P.len(x + 1.7f, y + 5.6f);
			c = P.add(c, 0xFF40506A, P.sat(1 - moon / 3.2f) * 0.6f);
			c = over(c, 0xFFE8EEF5, moon - 0.75f);
			if (moon < 0.75f) c = P.mul(c, 0.94f + 0.06f * P.noise(x * 3, y * 3, 221));
			// far hills, then pines, then the snow on the ground
			float hill = y - (1.5f + 0.5f * (float) Math.sin(x * 0.6f + 2) + 0.2f * (float) Math.sin(x * 1.9f));
			c = over(c, P.mix(0xFF7186AE, 0xFF8FA4C8, P.sat(hill)), -hill);
			float[][] pines = {{-2.3f, -1.2f, 3.7f, 1.35f}, {1.15f, 0.0f, 3.4f, 1.0f}, {2.8f, 1.2f, 3.1f, 0.75f}, {-0.6f, 1.5f, 3.4f, 0.6f}};
			for (float[] p : pines) {
				float d = pine(x, y, p[0], p[1], p[2], p[3]);
				if (d < 0.3f) {
					int tree = P.mix(0xFF16323A, 0xFF22464C, P.sat((x - p[0]) * 0.4f + 0.5f));
					if (pineSnow(y, p[1], p[2]) > 0) tree = P.mix(tree, 0xFFE4ECF6, 0.85f);
					c = over(c, tree, d);
				}
			}
			float g = y - snowLine(x);
			int snow = P.mix(0xFFE6EEF8, 0xFFAFC0DC, P.sat(g / 2.2f) * 0.6f + 0.25f * P.noise(x * 1.4f, y * 2, 223));
			c = over(c, snow, -g * 1.5f);
			return c;
		}

		static int wood(float x, float y, float tone) {
			float grain = P.noise(x * 0.8f, y * 6, 225) * 0.5f + P.noise(x * 2, y * 14, 226) * 0.5f;
			return P.mul(P.mix(0xFF5A3418, 0xFF8A5A30, grain), tone);
		}

		/** The mug of cocoa on the sill (distance, negative inside). */
		static float mug(float x, float y) {
			float body = P.roundBox(x + 2.4f, y - (SILL - 0.65f), 0.55f, 0.62f, 0.12f);
			float handle = Math.abs(P.len((x + 3.0f) * 1.2f, y - (SILL - 0.7f)) - 0.33f) - 0.1f;
			return Math.min(body, x < -2.9f ? handle : 9);
		}

		/** The candle on the sill: wax (distance, negative inside). */
		static float candle(float x, float y) {
			return P.roundBox(x - CX, y - (SILL - 0.85f), 0.3f, 0.7f, 0.08f);
		}

		@Override
		public int color(float x, float y) {
			float gd = glass(x, y);
			int c;
			if (gd < 0.05f) {
				c = outside(x, y);
				// frost creeping in from the corners of each pane
				float in = pane(x, y);
				float frost = P.sat(1 - in / 1.1f) * P.fbm(x * 2.2f, y * 2.2f, 4, 227);
				c = P.mix(c, 0xFFDCE8F4, P.sat(frost * 1.7f - 0.45f));
				// the window pane catches a little warm light from the room
				c = P.add(c, 0xFF402010, P.sat((y + 2) / 8) * 0.25f);
			} else {
				// the room: wallpaper with soft stripes, warm in the candle light
				float stripe = 0.94f + 0.06f * (float) Math.cos(x * 6);
				c = P.mul(P.mix(0xFF4A2330, 0xFF6E3A2E, P.sat((y + 10) / 20)), stripe);
				float damask = P.noise(x * 2.5f, y * 2.5f, 229);
				c = P.mul(c, 0.95f + 0.1f * damask);
			}
			// the window frame, with its inner edge lit by the room
			if (gd > -0.05f && gd < 0.95f) {
				int fw = wood(x, y, 0.85f + 0.3f * P.sat(1 - gd));
				fw = P.add(fw, 0xFFFF9040, P.sat(0.5f - gd) * 0.35f);
				c = over(c, fw, Math.max(-gd, gd - 0.75f));
				c = outline(c, 0xFF2A1408, gd - 0.75f, 0.05f);
			}
			// bars between the panes
			if (gd < 0) {
				float bar = Math.min(Math.abs(x) - 0.2f, Math.abs(y - CROSS) - 0.2f);
				int bw = wood(x, y, 1.0f);
				// snow lies on the outside of the crossbar
				c = over(c, bw, bar);
				if (Math.abs(x) > 0.2f && y > CROSS - 0.45f && y < CROSS - 0.2f) c = P.mix(c, 0xFFDDE7F2, 0.8f);
			}
			// the sill: a lighter top and a shadowed front
			float sill = P.box(x, y - (SILL + 0.45f), 4.6f, 0.45f);
			if (sill < 0.2f) {
				int s = y < SILL + 0.3f ? wood(x, y, 1.25f) : wood(x, y, 0.8f);
				c = over(c, s, sill);
				c = outline(c, 0xFF2A1408, sill, 0.05f);
			}
			// below the sill: panelled wainscot
			if (y > SILL + 0.9f) {
				float panel = P.box(x, y - 8.25f, 3.6f, 1.15f);
				int w = wood(x, y, 0.7f);
				if (panel < 0) w = P.mul(w, 1.12f);
				w = outline(w, 0xFF24120A, panel, 0.08f);
				c = over(c, w, SILL + 0.9f - y);
			}
			// the mug: red with a white stripe and a dark top of cocoa
			float md = mug(x, y);
			if (md < 0.2f) {
				int m = P.mix(0xFFC8303A, 0xFF7A1820, P.sat((x + 2.7f) * 0.8f + 0.3f));
				if (Math.abs(y - (SILL - 0.6f)) < 0.12f) m = 0xFFF2E8DC;
				if (y < SILL - 1.15f) m = 0xFF4A2A1A;
				c = over(c, m, md);
				c = outline(c, 0xFF2A0E10, md, 0.05f);
			}
			// the candle: red wax lit from its flame, in a brass dish, a dark wick
			float cd = candle(x, y);
			if (cd < 0.2f) {
				int wax = P.mix(0xFFF0484A, 0xFF8A141E, P.sat((x - CX + 0.2f) * 1.5f));
				wax = P.add(wax, 0xFF603018, P.sat(1 - (y - (SILL - 1.55f)) / 0.6f) * 0.5f);
				c = over(c, wax, cd);
				c = outline(c, 0xFF3A0A0E, cd, 0.04f);
			}
			float dish = P.roundBox(x - CX, y - (SILL - 0.1f), 0.58f, 0.12f, 0.06f);
			if (dish < 0.2f) {
				c = over(c, P.mix(0xFFFFE08A, 0xFFA8701E, P.sat((x - CX + 0.4f) * 0.9f)), dish);
				c = outline(c, 0xFF4A2A08, dish, 0.04f);
			}
			if (Math.abs(x - CX) < 0.06f && y > SILL - 1.72f && y < SILL - 1.5f) c = 0xFF2A1A12;
			// a garland over the arch, hung with little lights
			float gl = garland(x, y);
			if (gl < 0.2f) {
				float needles = P.noise(x * 5, y * 5, 235);
				int g = P.mix(0xFF1E4A2A, 0xFF3A7A3A, needles);
				g = P.mul(g, 0.85f + 0.3f * P.sat(-gl * 2));
				c = over(c, g, gl + (needles - 0.5f) * 0.25f);
				float berry = berries(x, y);
				if (berry < 0) c = P.mix(c, 0xFFD02030, P.sat(-berry * 8));
			}
			// warm light from the candle over the room
			float lit = spot(x - CX, y - FY, 5.5f);
			if (gd > 0) c = P.add(c, 0xFF603010, lit * 0.6f);
			return c;
		}

		/** Distance to the garland draped over the arch of the frame (negative inside). */
		static float garland(float x, float y) {
			if (y > ARCH + 2.4f) return 9;
			float r = P.len(x, y - ARCH);
			float band = Math.abs(r - (GW + 0.4f)) - 0.38f;
			// it hangs down a little at the ends
			float ends = y - (ARCH + 0.6f + 0.9f * P.sat((Math.abs(x) - GW) * 2 + 0.6f));
			return Math.max(band, ends);
		}

		/** Red berries tucked in the garland: distance to the nearest (negative inside). */
		static float berries(float x, float y) {
			float a = (float) Math.atan2(y - ARCH, x);
			float step = (float) (Math.PI / 9);
			float k = Math.round((a + Math.PI / 18) / step);
			float ba = k * step - (float) (Math.PI / 18);
			float bx = (GW + 0.5f) * (float) Math.cos(ba), by = ARCH + (GW + 0.5f) * (float) Math.sin(ba);
			return P.len(x - bx, y - by) - 0.16f;
		}

		/** The garland's lights: brightness 0 to 1 at this point, and their colour in out[0]. */
		static float lights(float x, float y, float t, int[] out) {
			if (y > ARCH + 1.4f) return 0;
			float a = (float) Math.atan2(y - ARCH, x);
			float step = (float) (Math.PI / 9);
			int k = Math.round(a / step);
			float la = k * step;
			float lx = (GW + 0.3f) * (float) Math.cos(la), ly = ARCH + (GW + 0.3f) * (float) Math.sin(la);
			if (ly > ARCH + 1.4f) return 0;
			int[] colours = {0xFFFF5A4A, 0xFFFFD050, 0xFF6AE070, 0xFF6AB0FF};
			out[0] = colours[Math.floorMod(k, 4)];
			float twinkle = t <= 0 ? 1 : 0.55f + 0.45f * (float) Math.sin(t * 2.2f + k * 1.9f);
			return spot(x - lx, y - ly, 0.3f) * twinkle;
		}

		/** Snowflakes falling at this point: 0 to 1 (two layers, the near one bigger and faster). */
		static float flakes(float x, float y, float t) {
			float best = 0;
			for (int layer = 0; layer < 3; layer++) {
				float cell = 1.0f + layer * 0.45f, speed = 1.1f + layer * 0.55f, size = 0.13f + layer * 0.06f;
				float sway = 0.35f * (float) Math.sin(y * 0.5f + t * 0.8f + layer * 2);
				float gx = (x - sway - t * 0.25f) / cell, gy = (y - t * speed) / cell;
				int ix = (int) Math.floor(gx), iy = (int) Math.floor(gy);
				for (int j = 0; j <= 1; j++) {
					int cy = iy - j;
					if (P.hash(ix, cy, 231 + layer) > 0.55f) continue;
					float fx = ix + 0.2f + 0.6f * P.hash(ix, cy, 232 + layer), fy = cy + 0.2f + 0.6f * P.hash(ix, cy, 233 + layer);
					float d = P.len(gx - fx, gy - fy) * cell;
					best = Math.max(best, P.sat(1.2f - d / size) * (0.6f + 0.2f * layer));
				}
			}
			return P.sat(best);
		}

		/** Distance to the candle flame (negative inside): a teardrop that sways and flickers. */
		static float flame(float x, float y, float t) {
			float fl = t <= 0 ? 0 : 0.07f * (float) Math.sin(t * 9) + 0.04f * (float) Math.sin(t * 23 + 1);
			float tall = 0.62f + fl;
			float fy = y - FY;
			float fx = x - CX + fl * Math.min(0, fy) * 0.9f;
			if (fy >= 0) return P.len(fx, fy) - 0.2f;
			float w = 0.2f * P.sat(1 + fy / tall);
			return Math.max(Math.abs(fx) - w, -(fy + tall));
		}

		@Override
		public int animate(int c, float x, float y, float t) {
			// snow outside
			if (pane(x, y) > 0) {
				float f = flakes(x, y, t);
				if (f > 0) c = P.mix(c, 0xFFF6FAFF, f);
			}
			// the candle flame
			float fd = flame(x, y, t);
			if (fd < 0.25f) {
				float core = P.sat(-fd * 4);
				c = over(c, P.mix(0xFFFF9A20, 0xFFFFF6D0, core), fd);
			}
			// steam curling up from the mug
			if (x > -3.4f && x < -1.4f && y > SILL - 4.1f && y < SILL - 1.2f) {
				float u = (SILL - 1.2f - y) / 2.9f;
				float cx = -2.4f + 0.35f * (float) Math.sin(y * 2.2f - t * 2.4f) * u;
				float s = P.sat(1 - Math.abs(x - cx) / (0.12f + 0.12f * u)) * (1 - u) * P.sat(u * 6);
				c = P.mix(c, 0xFFFFFFFF, s * 0.45f);
			}
			int[] col = new int[1];
			float l = lights(x, y, t, col);
			if (l > 0) c = P.mix(c, P.mix(col[0], 0xFFFFFFFF, l * 0.4f), P.sat(l * 1.6f));
			return c;
		}

		@Override
		public int glow(float x, float y, float t) {
			float flick = t <= 0 ? 1 : 0.85f + 0.1f * (float) Math.sin(t * 9) + 0.05f * (float) Math.sin(t * 23 + 1);
			float fd = flame(x, y, t);
			float a = P.sat(0.5f - fd * 3) * 0.95f;
			float halo = spot(x - CX, y - FY + 0.1f, 2.2f) * 0.45f * flick;
			float moon = P.sat(1 - (P.len(x + 1.7f, y + 5.6f) - 0.6f) / 1.2f) * 0.35f;
			if (glass(x, y) > 0) moon = 0;
			float m = Math.max(a, Math.max(halo, moon));
			int col = a >= halo && a >= moon ? 0xFFFFE6A0 : halo >= moon ? 0xFFFFA040 : 0xFFDDE8FF;
			int[] lc = new int[1];
			float l = lights(x, y, t, lc) * 0.8f;
			if (l > m) {
				m = l;
				col = lc[0];
			}
			return P.alpha(col, Math.round(m * 230));
		}

		@Override
		public boolean glows() {
			return true;
		}
	}

	// ------------------------------------------------------------------ Clouds

	/** Puffy clouds drifting past at three depths on a bright sky, the sun glowing in the corner. */
	static final class Clouds extends Face {
		/** Per cloud: x, y, size, speed (units a second), layer (0 far, 2 near), seed. */
		private static final float[][] CLOUDS = {
			{-1.5f, -6.8f, 0.8f, 0.10f, 0, 3},
			{3.2f, 2.5f, 0.75f, 0.11f, 0, 7},
			{2.0f, -3.2f, 1.1f, 0.22f, 1, 11},
			{-3.5f, 5.8f, 1.05f, 0.2f, 1, 13},
			{-0.8f, 0.6f, 1.45f, 0.36f, 2, 17},
			{2.6f, 8.4f, 1.3f, 0.34f, 2, 19},
		};
		static final float SPAN = 17;

		@Override
		public int color(float x, float y) {
			int c = P.ramp((y + 10) / 20f, 0xFF2F6FD0, 0xFF4F8FE0, 0xFF7DB2EC, 0xFFB8D8F4);
			// the sun's warmth from the top right
			c = P.add(c, 0xFF5A5A48, spot(x - 4.6f, y + 9.6f, 7.5f) * 0.7f);
			c = over(c, 0xFFFFFCEC, P.len(x - 4.6f, y + 9.6f) - 1.5f);
			return c;
		}

		/** One cloud's cover at this point (0 to 1) and how lit it is, packed: cover in out[0], light in out[1]. */
		static void cloud(float[] cl, float x, float y, float t, float[] out) {
			float s = cl[2];
			float cx = cl[0] + t * cl[3];
			cx = wrap(cx + SPAN / 2, SPAN) - SPAN / 2;
			float lx = (x - cx) / s, ly = (y - cl[1]) / s;
			if (lx > SPAN / 2 / s) lx -= SPAN / s;
			if (lx < -SPAN / 2 / s) lx += SPAN / s;
			out[0] = 0;
			if (Math.abs(lx) > 3.6f || ly < -2.6f || ly > 1.2f) return;
			int seed = (int) cl[5];
			// lobes of a cumulus with a flat base
			float d = 9;
			float[][] lobes = {{-1.9f, 0.1f, 0.95f}, {-0.8f, -0.75f, 1.25f}, {0.55f, -1.05f, 1.35f}, {1.75f, -0.3f, 1.0f}, {2.6f, 0.25f, 0.65f}, {0, 0, 1.2f}};
			for (float[] l : lobes) {
				float ox = l[0] + 0.25f * (P.hash(seed, (int) (l[0] * 10), 241) - 0.5f);
				d = Math.min(d, P.len(lx - ox, ly - l[1]) - l[2]);
			}
			d = Math.min(d, P.roundBox(lx - 0.35f, ly - 0.2f, 2.45f, 0.45f, 0.4f));
			d = Math.max(d, ly - 0.65f);
			d += (P.noise(lx * 2.2f + seed, ly * 2.2f, 243) - 0.5f) * 0.35f;
			out[0] = P.sat(0.5f - d * s * 2.2f);
			// lit from above and the right, grey-blue underneath
			out[1] = P.sat(0.55f - ly * 0.45f + lx * 0.06f + P.sat(-d) * 0.25f);
		}

		@Override
		public int animate(int c, float x, float y, float t) {
			float[] o = new float[2];
			// soft haze streaks far away
			float haze = P.fbm(x * 0.25f - t * 0.04f, y * 0.9f, 3, 247);
			c = P.mix(c, 0xFFE8F2FC, P.sat(haze * 2 - 1.1f) * 0.5f);
			for (int layer = 0; layer <= 2; layer++) {
				for (float[] cl : CLOUDS) {
					if (cl[4] != layer) continue;
					cloud(cl, x, y, t, o);
					if (o[0] <= 0) continue;
					int lit = layer == 0 ? 0xFFDCEAF8 : 0xFFFFFFFF;
					int dark = layer == 0 ? 0xFF9DB8DA : layer == 1 ? 0xFFA9BCD6 : 0xFF9FB0C8;
					int col = P.mix(dark, lit, o[1]);
					// warm rim where the sun catches the top
					col = P.add(col, 0xFF201000, P.sat(o[1] - 0.8f) * 2);
					c = P.mix(c, col, o[0] * (layer == 0 ? 0.85f : 1));
				}
			}
			return c;
		}

		@Override
		public int glow(float x, float y, float t) {
			float sun = spot(x - 4.6f, y + 9.6f, 3.6f);
			return P.alpha(0xFFFFFCF0, Math.round(sun * 170));
		}

		@Override
		public boolean glows() {
			return true;
		}
	}

	// ------------------------------------------------------------------ Cherry Drift

	/** A blossoming branch under a dusk moon, blossom trees on the hills below and petals drifting down and across. */
	static final class CherryDrift extends Face {
		private static final int PETALS = 22;

		/** The middle line of the bough at x. */
		static float bough(float x) {
			return -7.6f + 0.075f * (x + 5) * (x + 5) - 0.1f * (x + 5);
		}

		/** Distance to the branch (negative inside), and its twigs. */
		static float branch(float x, float y) {
			float w = 0.5f - (x + 5) * 0.035f;
			float d = Math.abs(y - bough(x)) - w;
			d = Math.min(d, EmblemFaces.taper(x, y, -1.8f, bough(-1.8f), -0.6f, -9.8f, 0.2f, 0.07f));
			d = Math.min(d, EmblemFaces.taper(x, y, 1.2f, bough(1.2f), 3.0f, -3.6f, 0.2f, 0.06f));
			d = Math.min(d, EmblemFaces.taper(x, y, -3.4f, bough(-3.4f), -4.2f, -4.4f, 0.18f, 0.06f));
			d = Math.min(d, EmblemFaces.taper(x, y, 3.2f, bough(3.2f), 4.4f, -6.6f, 0.15f, 0.05f));
			return d;
		}

		/** Blossom clusters on the branch: x, y, size. */
		private static final float[][] BLOOMS = {
			{-4.3f, -6.6f, 1.0f}, {-2.9f, -8.4f, 0.9f}, {-1.3f, -8.6f, 0.85f}, {-0.8f, -9.6f, 0.7f}, {-0.2f, -6.8f, 1.0f},
			{1.6f, -5.5f, 0.95f}, {2.6f, -4.1f, 0.85f}, {3.0f, -6.4f, 0.9f}, {4.3f, -5.4f, 0.95f}, {-3.9f, -4.7f, 0.8f},
			{4.4f, -7.2f, 0.7f}, {-4.8f, -8.4f, 0.75f},
		};

		/** Distance to a five-petal flower of radius r turned by turn (negative inside); out[0] = how far out (0 to 1). */
		static float flower(float x, float y, float r, float turn, float[] out) {
			float a = (float) Math.atan2(y, x) + turn;
			float k = a * 5 / (float) (Math.PI * 2);
			float f = k - (float) Math.floor(k) - 0.5f; // -0.5 to 0.5 across a petal
			float petal = 1 - 1.6f * f * f;
			float notch = Math.abs(f) < 0.07f ? 0.86f : 1;
			float l = P.len(x, y);
			out[0] = l / r;
			return l - r * petal * notch;
		}

		@Override
		public int color(float x, float y) {
			int c = P.ramp((y + 10) / 17f, 0xFF232C66, 0xFF3E4488, 0xFF7A6AA8, 0xFFC890B8, 0xFFF2B0B8);
			// the moon and its halo
			float moon = P.len(x + 1.6f, y + 1.8f);
			c = P.add(c, 0xFF3A2A40, P.sat(1 - moon / 3.6f) * 0.9f);
			c = over(c, P.mix(0xFFFFF8F0, 0xFFF4D8E0, P.sat((y + 1.8f) / 1.3f * 0.5f + 0.5f)), moon - 1.25f);
			// hills with blossom trees, far then near
			for (int row = 0; row < 2; row++) {
				float base = row == 0 ? 5.0f : 7.3f;
				float hill = y - (base + 0.6f * (float) Math.sin(x * 0.7f + row * 2.5f) + 0.3f * (float) Math.sin(x * 1.7f + row));
				float trees = P.fbm(x * (0.55f + row * 0.25f) + row * 7, y * (0.7f + row * 0.3f), 3, 271 + row);
				float canopy = -(hill + trees * (row == 0 ? 2.6f : 3.4f) - (row == 0 ? 1.0f : 1.1f));
				int bloom = row == 0 ? P.mix(0xFFB872A8, 0xFFE0A0C8, P.sat(-canopy * 0.8f)) : P.mix(0xFFE07AA6, 0xFFFFC0D8, P.sat(-canopy * 0.7f + trees * 0.6f - 0.2f));
				c = over(c, bloom, canopy);
				c = over(c, row == 0 ? 0xFF4A3466 : 0xFF33223F, 0.35f - hill);
			}
			// fallen petals on the ground
			float ground = y - 9.0f;
			if (ground > -0.6f) c = over(c, P.mix(0xFFF0A6C0, 0xFFD87AA0, P.noise(x * 3, y * 3, 275)), -ground - (P.noise(x * 2, 0, 276) - 0.5f) * 0.8f);
			// the branch: dark bark, lit along the top
			float bd = branch(x, y);
			if (bd < 0.25f) {
				int bark = P.mix(0xFF22141C, 0xFF4E3036, P.sat(-bd * 2.5f) * 0.5f + P.noise(x * 4, y * 4, 279) * 0.3f);
				if (y < bough(x) - 0.15f && bd > -0.18f && x < 3.6f) bark = P.mix(bark, 0xFF7A5058, 0.6f);
				c = over(c, bark, bd);
			}
			// blossom clusters
			float[] o = new float[1];
			for (float[] b : BLOOMS) {
				float dx = x - b[0], dy = y - b[1];
				if (dx * dx + dy * dy > (b[2] * 1.5f) * (b[2] * 1.5f)) continue;
				for (int k = 0; k < 4; k++) {
					float ang = k * 2.2f + b[0] * 1.3f;
					float off = k == 0 ? 0 : b[2] * 0.68f;
					float fx = b[0] + (float) Math.cos(ang) * off, fy = b[1] + (float) Math.sin(ang) * off;
					float r = (k == 0 ? 0.72f : 0.55f) * b[2];
					float fd = flower(x - fx, y - fy, r, ang, o);
					if (fd > 0.2f) continue;
					int pc = P.ramp(P.sat(o[0]), 0xFFFFFFFF, 0xFFFFE4EE, 0xFFF8A8C8, 0xFFE07CA8);
					if (k != 0) pc = P.mul(pc, 0.95f);
					c = over(c, pc, fd);
					c = outline(c, 0xFFA03A6A, fd, 0.035f);
					if (o[0] < 0.3f) c = P.mix(c, 0xFFD83A6A, 0.75f);
					if (o[0] < 0.14f) c = 0xFFFFD86A;
				}
			}
			return c;
		}

		/** Where petal i is at time t, its turn and its size: out = x, y, turn, size. */
		static void petal(int i, float t, float[] out) {
			float life = 7 + 5 * P.hash(i, 1, 261);
			float age = wrap(t + life * P.hash(i, 2, 261), life) / life;
			float sx = -8 + 12 * P.hash(i, 3, 261), sy = -10.5f + 6 * P.hash(i, 4, 261);
			out[0] = sx + age * 9 + 0.7f * (float) Math.sin(age * 8 + i);
			out[1] = sy + age * 20;
			out[2] = age * (6 + 4 * P.hash(i, 5, 261)) + i;
			out[3] = 0.32f + 0.16f * P.hash(i, 6, 261);
		}

		/** The petals as they are at one moment, worked out once a frame (the last row holds the moment). */
		private volatile float[][] petals;

		private float[][] petals(float t) {
			float[][] all = petals;
			if (all != null && all[PETALS][0] == t) return all;
			all = new float[PETALS + 1][4];
			all[PETALS][0] = t;
			for (int i = 0; i < PETALS; i++) petal(i, t, all[i]);
			petals = all;
			return all;
		}

		@Override
		public int animate(int c, float x, float y, float t) {
			float[][] all = petals(t);
			for (int i = 0; i < PETALS; i++) {
				float[] p = all[i];
				float dx = x - p[0], dy = y - p[1];
				if (dx * dx + dy * dy > 0.6f) continue;
				// a tumbling petal: an oval that narrows as it turns edge-on, notched at the tip
				float ca = (float) Math.cos(p[2]), sa = (float) Math.sin(p[2]);
				float u = dx * ca + dy * sa, v = -dx * sa + dy * ca;
				float squash = 0.4f + 0.6f * Math.abs((float) Math.cos(p[2] * 0.7f));
				float d = (P.len(u / p[3], v / (p[3] * 0.6f * squash)) - 1) * p[3] * 0.6f * squash;
				if (u > p[3] * 0.7f && Math.abs(v) < p[3] * 0.14f) d = Math.max(d, 0.05f);
				if (d < 0.2f) {
					int pc = P.mix(0xFFFFE8F0, 0xFFF28AB2, P.sat(u / p[3] * 0.5f + 0.5f));
					c = over(c, pc, d);
					c = outline(c, 0xFFB04A7A, d, 0.03f);
				}
			}
			return c;
		}

		@Override
		public int glow(float x, float y, float t) {
			float moon = P.sat(1 - (P.len(x + 1.6f, y + 1.8f) - 1.0f) / 1.6f);
			return P.alpha(0xFFFFF0F4, Math.round(moon * moon * 110));
		}

		@Override
		public boolean glows() {
			return true;
		}
	}
}
