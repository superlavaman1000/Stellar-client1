package com.stellarclient.cosmetics.shield;

/** Shield skins in wood, iron, hide and gold: the door, the Viking round shield, dragon scale and royal. */
final class LooksClassic {
	private LooksClassic() {
	}

	// ------------------------------------------------------------------ Wooden Door

	/** An oak door: a four-pane window you can see through, raised panels, iron strap hinges and a brass knob. */
	static final class Door extends ShieldLook {
		private static final int OAK = 0xFFBE9358, OAK_DARK = 0xFF7C5631, IRON = 0xFF3A3E46, BRASS = 0xFFE0B048;

		@Override
		public boolean inside(float x, float y) {
			return Math.abs(x) <= 5.5f && Math.abs(y) <= 11;
		}

		private static boolean window(float x, float y) {
			return Math.abs(x) < 4.0f && y > -9.5f && y < -3.5f;
		}

		private static boolean mullion(float x, float y) {
			return Math.abs(x) < 0.3f || Math.abs(y + 6.5f) < 0.3f;
		}

		/** 0 outside the panels, 1 in a panel's groove, 2 on its raised field. */
		private static int panel(float x, float y) {
			float ax = Math.abs(x);
			if (ax < 0.5f || ax > 4.4f || y < -0.5f || y > 9.8f) return 0;
			float in = Math.min(Math.min(ax - 0.5f, 4.4f - ax), Math.min(y + 0.5f, 9.8f - y));
			return in < 0.7f ? 1 : 2;
		}

		private static float hinge(float x, float y) {
			float best = 9;
			for (float hy : new float[] {-8.3f, 7.7f}) {
				float dy = Math.abs(y - hy);
				float reach = -2.6f - dy * 1.6f; // the strap tapers to a point
				if (x < reach && dy < 0.6f) best = Math.min(best, dy);
			}
			return best;
		}

		@Override
		public boolean glass(float x, float y, float e) {
			return window(x, y) && !mullion(x, y);
		}

		@Override
		public float relief(float x, float y, float e) {
			if (P.len(x - 3.7f, y + 2.1f) < 0.55f) return 1.25f;
			if (P.len(x - 3.7f, y + 2.1f) < 0.95f) return 0.75f;
			if (hinge(x, y) < 9) return 0.75f;
			int p = panel(x, y);
			if (p == 1) return 0;
			if (p == 2) return 0.25f;
			return 0.5f;
		}

		@Override
		public int front(float x, float y, float e) {
			float kd = P.len(x - 3.7f, y + 2.1f);
			if (kd < 0.55f) return Looks.dome(x - 3.7f, y + 2.1f, 0.55f, BRASS);
			if (kd < 0.95f) return P.mul(IRON, 0.9f + 0.3f * P.noise(x * 4, y * 4, 2));
			float h = hinge(x, y);
			if (h < 9) {
				int c = P.mul(IRON, 0.85f + 0.35f * P.noise(x * 3, y * 5, 8));
				for (float hy : new float[] {-8.3f, 7.7f}) {
					for (float rx : new float[] {-4.9f, -3.7f}) if (P.len(x - rx, y - hy) < 0.2f) c = 0xFF9AA0A8;
				}
				return c;
			}
			if (window(x, y)) {
				if (mullion(x, y)) return P.mul(Looks.wood(x, y, OAK, OAK_DARK, 9, 5), 0.92f);
				// glass: a faint blue pane with two slanted glints
				float s = (x + y) * 0.42f;
				float f = s - (float) Math.floor(s);
				int a = 58 + (f > 0.18f && f < 0.3f ? 70 : f > 0.38f && f < 0.42f ? 45 : 0);
				return P.alpha(P.mix(0xFFA9D8EE, 0xFFFFFFFF, a > 60 ? 0.6f : 0.1f), a);
			}
			int p = panel(x, y);
			boolean rail = y < -9.5f || (y > -3.5f && y < -0.5f) || y > 9.8f;
			int c = rail && Math.abs(x) < 4.4f ? Looks.woodAcross(x, y, OAK, OAK_DARK, 21) : Looks.wood(x, y, OAK, OAK_DARK, p == 0 ? 9 : 3.9f, 5);
			if (p == 1) c = P.mul(c, 0.7f);
			if (p == 2) c = P.mul(c, 0.94f);
			if (e < 0.22f) c = P.mul(c, 0.78f);
			// a nail in each corner of the frame
			if (P.len(Math.abs(x) - 4.95f, Math.abs(y) - 10.45f) < 0.2f) c = 0xFF2E3138;
			return c;
		}

		@Override
		public int back(float x, float y, float e) {
			int c = Looks.woodBack(x, y, e, OAK, OAK_DARK);
			// the brace of a ledged door, corner to corner between the battens
			float d = P.seg(x, y, -3.9f, 5.8f, 3.9f, -5.8f);
			if (d < 0.75f && Math.abs(y) < 5.85f) c = P.mul(Looks.woodAcross(x * 0.7f + y * 0.7f, y * 0.7f - x * 0.7f, OAK, OAK_DARK, 14), d > 0.6f ? 0.7f : 1f);
			return c;
		}

		@Override
		public int grip(float u, float v) {
			return P.mul(IRON, 0.8f + 0.5f * P.noise(u * 9, v * 30, 3) * (v < 0.08f || v > 0.92f ? 0.6f : 1f));
		}
	}

	// ------------------------------------------------------------------ Viking Round

	/** A round plank shield: an iron rim with rivets, a domed boss, and a red and cream swirl worn down to the wood. */
	static final class Viking extends ShieldLook {
		private static final float R = 7.25f;
		private static final int WOOD = 0xFFA67C4E, WOOD_DARK = 0xFF664526, RED = 0xFFA5281F, CREAM = 0xFFE8D6A6, IRON = 0xFF767B85;

		@Override
		public boolean inside(float x, float y) {
			return x * x + y * y <= R * R;
		}

		/** Distance to the nearest of n rivets on a ring of radius ring. */
		private static float rivet(float x, float y, float ring, int n, float turn) {
			double a = Math.atan2(y, x) - turn;
			double step = Math.PI * 2 / n;
			double near = Math.round(a / step) * step + turn;
			return P.len(x - ring * (float) Math.cos(near), y - ring * (float) Math.sin(near));
		}

		private static float scar(float x, float y) {
			return Math.min(P.seg(x, y, -4.6f, -3.2f, -2.7f, -5.4f), Math.min(P.seg(x, y, 3.0f, 2.6f, 5.2f, 3.5f), P.seg(x, y, -3.6f, 4.6f, -3.0f, 6.0f)));
		}

		private static boolean seam(float x) {
			float u = x / 2.4f + 40.5f;
			return Math.abs(u - Math.round(u)) * 2.4f < 0.13f;
		}

		@Override
		public float relief(float x, float y, float e) {
			float r = P.len(x, y);
			if (r < 2.1f) return 0.75f + 1.25f * (float) Math.sqrt(1 - (r / 2.1f) * (r / 2.1f));
			if (r < 2.9f) return rivet(x, y, 2.5f, 8, 0.39f) < 0.2f ? 1f : 0.75f;
			if (e < 0.95f) return rivet(x, y, R - 0.5f, 18, 0) < 0.26f ? 1f : 0.75f;
			if (seam(x) || scar(x, y) < 0.14f) return 0;
			return 0.25f;
		}

		@Override
		public int front(float x, float y, float e) {
			float r = P.len(x, y);
			if (r < 2.1f) {
				int c = Looks.metal(x, y, 0xFF8E949E, 3);
				c = P.mul(c, 1.1f - 0.35f * (r / 2.1f));
				float hl = P.len(x + 0.6f, y + 0.75f);
				if (hl < 0.7f) c = P.mix(c, 0xFFFFFFFF, 0.7f * (1 - hl / 0.7f));
				return c;
			}
			if (r < 2.9f) {
				if (rivet(x, y, 2.5f, 8, 0.39f) < 0.2f) return 0xFFB9BEC6;
				return P.mul(Looks.metal(x, y, IRON, 4), r > 2.75f ? 0.6f : 0.88f);
			}
			if (e < 0.95f) {
				float rv = rivet(x, y, R - 0.5f, 18, 0);
				if (rv < 0.26f) return Looks.dome(0, rv, 0.3f, 0xFFB4B9C2);
				return P.mul(Looks.metal(y, x, IRON, 6), e > 0.8f ? 0.55f : e < 0.14f ? 1.2f : 0.95f);
			}
			int wood = Looks.wood(x, y, WOOD, WOOD_DARK, 2.4f, 12);
			if (scar(x, y) < 0.14f) return P.mul(wood, 0.5f);
			if (seam(x)) return P.mul(wood, 0.6f);
			// the paint: eight curved arms, red and cream in turn
			double a = Math.atan2(y, x) + r * 0.17;
			int arm = (int) Math.floor(a / (Math.PI / 4) + 80);
			int paint = (arm & 1) == 0 ? RED : CREAM;
			paint = P.mul(paint, 0.86f + 0.24f * P.fbm(x * 1.3f, y * 0.5f, 2, 30));
			float wear = P.fbm(x * 0.8f + 5, y * 0.8f, 3, 44) + 0.25f * P.noise(x * 4, y * 1.2f, 9);
			float worn = P.smooth(0.62f, 0.74f, wear);
			if (scar(x, y) < 0.3f) worn = 1;
			return P.mix(paint, wood, worn * 0.9f);
		}

		@Override
		public int back(float x, float y, float e) {
			int c = P.mul(Looks.wood(x, y, WOOD, WOOD_DARK, 2.4f, 12), 0.8f);
			if (e < 0.9f) return P.mul(Looks.metal(y, x, IRON, 6), 0.75f);
			if (Math.abs(y) < 0.7f) {
				c = P.mul(Looks.metal(x, y, IRON, 9), Math.abs(y) > 0.55f ? 0.55f : 0.85f);
				if (P.len(Math.abs(x) - 4.6f, y) < 0.25f || P.len(Math.abs(x) - 2.4f, y) < 0.25f) c = 0xFFB4B9C2;
			}
			return c;
		}
	}

	// ------------------------------------------------------------------ Dragon Scale

	/** Overlapping green scales under a bone spine, two horns, and an amber eye that glows. */
	static final class Dragon extends ShieldLook {
		private static final float ROW = 2.1f, WIDE = 2.3f, EX = 0, EY = -3.4f;
		private final float[] s = new float[4]; // the scale under a point: u, v, id, how close to its rim

		@Override
		public boolean inside(float x, float y) {
			float w = P.heater(y, 5.6f, -9.8f, -2.5f, 11.3f, 1.6f);
			if (Math.abs(x) <= w) return true;
			float ax = Math.abs(x);
			return P.poly(ax, y, 5.6f, -9.7f, 5.9f, -11.9f, 3.3f, -9.7f) || P.poly(x, y, -1.2f, -9.7f, 0, -11.3f, 1.2f, -9.7f);
		}

		/** Finds the scale covering a point: the row above reaches down over this row, like roof tiles. */
		private void scale(float x, float y) {
			int row = (int) Math.floor((y + 12) / ROW);
			for (int r = row - 1; r <= row; r++) {
				float top = r * ROW - 12;
				float off = (r & 1) == 0 ? 0 : 0.5f;
				int i = (int) Math.floor(x / WIDE - off + 0.5f);
				float cx = (i + off) * WIDE;
				float u = (x - cx) / (WIDE / 2), v = (y - top) / (ROW * 1.72f);
				float rim = 1 - 0.78f * (float) Math.pow(Math.abs(u), 2.2) - v;
				if (v >= 0 && rim >= 0) {
					s[0] = u;
					s[1] = v;
					s[2] = P.hash(i, r, 5);
					s[3] = rim;
					return;
				}
			}
			s[0] = 0;
			s[1] = 0;
			s[2] = 0.5f;
			s[3] = 1;
		}

		private static float eye(float x, float y) {
			float dx = (x - EX) / 2.0f, dy = (y - EY) / 1.05f;
			return Math.abs(dy) - (1 - dx * dx); // below 0 inside the almond
		}

		private static boolean spine(float x, float y) {
			return Math.abs(x) < 0.8f && y > -9.6f && y < 9.4f;
		}

		@Override
		public float relief(float x, float y, float e) {
			float ey = eye(x, y);
			if (Math.abs(x - EX) < 2.0f) {
				if (ey < 0) return 1f;
				if (ey < 0.34f) return 1.25f;
			}
			if (e < 0.5f) return 0.5f;
			if (spine(x, y)) {
				float v = (y + 9.6f) / 2.1f;
				v -= Math.floor(v);
				return v < 0.1f ? 0.5f : 1.25f - 0.5f * v - (Math.abs(x) > 0.45f ? 0.25f : 0);
			}
			scale(x, y);
			return 0.25f + 0.6f * s[1] * s[1];
		}

		@Override
		public int front(float x, float y, float e) {
			float ey = eye(x, y);
			if (Math.abs(x - EX) < 2.0f) {
				if (ey < 0) {
					float dx = x - EX, dy = y - EY;
					if (Math.abs(dx) < 0.22f * (1 - (dy / 1.0f) * (dy / 1.0f))) return 0xFF120803;
					int c = P.ramp(P.sat(P.len(dx / 2.0f, dy / 1.05f)), 0xFFFFE27A, 0xFFFFB02A, 0xFFE0601A, 0xFF9A3008);
					if (P.len(dx + 0.7f, dy + 0.35f) < 0.24f) c = 0xFFFFFFFF;
					return c;
				}
				if (ey < 0.34f) return P.mul(Looks.metal(x, y, 0xFFCDA53C, 2), ey > 0.24f ? 0.6f : 1.05f);
			}
			if (e < 0.5f) return P.mul(Looks.metal(y, x, 0xFF8C6331, 7), e < 0.14f ? 1.25f : e > 0.38f ? 0.6f : 0.95f);
			if (spine(x, y)) {
				float v = (y + 9.6f) / 2.1f;
				v -= Math.floor(v);
				if (v < 0.1f) return 0xFF3A3324;
				int c = P.mix(0xFFEFE6CB, 0xFFB5A583, v);
				return P.mul(c, (Math.abs(x) > 0.45f ? 0.8f : 1f) * (0.9f + 0.2f * P.noise(x * 5, y * 5, 6)));
			}
			scale(x, y);
			float u = s[0], v = s[1], id = s[2], rim = s[3];
			int c = P.ramp(v, 0xFF0C3526, 0xFF17603D, 0xFF2A9A5C, 0xFF46D283);
			if (id > 0.78f) c = P.mix(c, 0xFF2FB7B0, 0.4f);
			c = P.mul(c, 0.84f + 0.32f * id);
			if (Math.abs(u) < 0.09f && v > 0.12f) c = P.mul(c, 1.22f); // the keel down each scale
			c = P.mul(c, 0.9f + 0.2f * P.noise(x * 6, y * 6, 19));
			if (rim < 0.09f) c = P.mix(c, 0xFFE2CE78, 0.62f);
			else if (v < 0.1f) c = P.mul(c, 0.6f);
			return c;
		}

		@Override
		public int back(float x, float y, float e) {
			if (e < 0.5f) return P.mul(Looks.metal(y, x, 0xFF8C6331, 7), 0.7f);
			return P.mul(0xFF1E3B2C, 0.75f + 0.5f * P.fbm(x * 1.4f, y * 1.4f, 3, 8));
		}

		@Override
		public boolean hasGlow() {
			return true;
		}

		@Override
		public boolean animated() {
			return true;
		}

		@Override
		public int glow(float x, float y, float e, float t) {
			if (Math.abs(x - EX) >= 2.0f || eye(x, y) >= 0) return 0;
			float dx = x - EX, dy = y - EY;
			if (Math.abs(dx) < 0.22f * (1 - dy * dy)) return 0;
			float pulse = 0.72f + 0.28f * (float) Math.sin(t * 1.7f);
			return P.alpha(P.ramp(P.sat(P.len(dx / 2.0f, dy / 1.05f)), 0xFFFFE27A, 0xFFFFA020, 0xFFE05010), Math.round(215 * pulse));
		}

		@Override
		public int grip(float u, float v) {
			return Looks.leatherGrip(u, v, 0xFF2C4A36);
		}
	}

	// ------------------------------------------------------------------ Royal

	/** Blue enamel under gold: a thick engraved border, scrollwork, a small crown and a ruby in a gold lozenge. */
	static final class Royal extends ShieldLook {
		private static final int GOLD = 0xFFE2B43C, GOLD_DARK = 0xFF8A6418, BLUE = 0xFF1C3296, BLUE_DARK = 0xFF0F1D5E;
		private static final float MX = 0, MY = -0.6f;

		@Override
		public boolean inside(float x, float y) {
			float top = -10.3f - 0.9f * Math.abs((float) Math.cos(x * Math.PI / 4));
			return y >= top && Math.abs(x) <= P.heater(y, 5.9f, -12, -1.5f, 11.3f, 1.75f);
		}

		/** Distance to a spiral that winds out from r0 to r1 over the given turns. */
		private static float spiral(float x, float y, float cx, float cy, float r0, float r1, float turns, float start, int dir) {
			float rho = P.len(x - cx, y - cy);
			double phi = (Math.atan2(y - cy, x - cx) - start) * dir;
			phi -= Math.floor(phi / (Math.PI * 2)) * Math.PI * 2;
			float best = 9;
			for (int k = 0; k <= (int) turns; k++) {
				double th = phi + k * Math.PI * 2;
				if (th > turns * Math.PI * 2) break;
				float r = r0 + (r1 - r0) * (float) (th / (turns * Math.PI * 2));
				best = Math.min(best, Math.abs(rho - r));
			}
			return best;
		}

		/** Distance to the gold scrollwork (the same on both halves). */
		private static float scroll(float x, float y) {
			float ax = Math.abs(x);
			float d = spiral(ax, y, 2.75f, -6.3f, 0.15f, 1.25f, 1.6f, 2.4f, 1);
			d = Math.min(d, P.seg(ax, y, 1.75f, -6.95f, 0.35f, -8.4f));
			d = Math.min(d, spiral(ax, y, 3.75f, -1.2f, 0.15f, 1.05f, 1.5f, 3.3f, -1));
			d = Math.min(d, P.seg(ax, y, 2.75f, -1.55f, 2.0f, -1.1f));
			d = Math.min(d, spiral(ax, y, 2.2f, 4.2f, 0.15f, 1.1f, 1.6f, 0.4f, 1));
			d = Math.min(d, P.seg(ax, y, 1.15f, 4.0f, 0.2f, 2.9f));
			d = Math.min(d, P.seg(ax, y, 0, 3.0f, 0, 8.2f));
			d = Math.min(d, P.seg(ax, y, 0, 6.0f, 0.9f, 5.1f));
			d = Math.min(d, P.seg(ax, y, 0, 7.4f, 0.7f, 6.7f));
			return d;
		}

		private static boolean crown(float x, float y) {
			float ax = Math.abs(x), dy = y + 4.5f;
			if (ax < 1.5f && dy > 0.15f && dy < 0.8f) return true;
			return P.poly(ax, dy, 0, -1.25f, 0.5f, 0.2f, -0.5f, 0.2f) || P.poly(ax, dy, 0.65f, 0.2f, 1.3f, -0.85f, 1.5f, 0.2f);
		}

		private static float gem(float x, float y) {
			float d = P.len(Math.abs(x) - 3.4f, y + 8.4f);
			return Math.min(d, P.len(x, y - 9.3f) * 1.25f);
		}

		@Override
		public float relief(float x, float y, float e) {
			float ruby = P.len((x - MX) / 1.0f, (y - MY) / 1.35f);
			if (ruby < 1) return 1.25f + 0.5f * (float) Math.sqrt(1 - ruby * ruby);
			float loz = Math.abs(x - MX) / 2.1f + Math.abs(y - MY) / 2.8f;
			if (loz < 1) return 1f;
			float g = gem(x, y);
			if (g < 0.45f) return 1.25f;
			if (g < 0.72f) return 1f;
			if (e < 1.0f) return 0.75f;
			if (e < 1.25f) return 0.25f;
			if (crown(x, y)) return 0.5f;
			if (P.len(x, y + 5.9f) < 0.24f || P.len(Math.abs(x) - 1.3f, y + 5.5f) < 0.2f) return 0.75f;
			if (scroll(x, y) < 0.19f) return 0.25f;
			return 0;
		}

		private static int gold(float x, float y, float tone) {
			return P.mul(Looks.metal(x, y, P.mix(GOLD_DARK, GOLD, tone), 15), 1f);
		}

		@Override
		public int front(float x, float y, float e) {
			float dx = x - MX, dy = y - MY;
			float ruby = P.len(dx / 1.0f, dy / 1.35f);
			if (ruby < 1) {
				int c = P.ramp(ruby, 0xFFE8344A, 0xFFC0142B, 0xFF7A0A1C);
				if (dx + dy * 0.6f < -0.15f) c = P.mul(c, 1.22f); // the lit facet
				if (dx - dy * 0.5f > 0.45f) c = P.mul(c, 0.78f);
				if (P.len(dx + 0.38f, dy + 0.55f) < 0.26f) c = 0xFFFFE6EA;
				return c;
			}
			float loz = Math.abs(dx) / 2.1f + Math.abs(dy) / 2.8f;
			if (loz < 1) return gold(x, y, loz > 0.86f ? 0.15f : ruby < 1.25f ? 0.2f : 0.85f + 0.15f * (float) Math.sin((dx - dy) * 5));
			float g = gem(x, y);
			if (g < 0.45f) {
				boolean top = y < 0;
				return Looks.dome(top ? Math.abs(x) - 3.4f : x, top ? y + 8.4f : y - 9.3f, top ? 0.45f : 0.36f, top ? 0xFF3C7BE8 : 0xFF2FBF6A);
			}
			if (g < 0.72f) return gold(x, y, g > 0.62f ? 0.1f : 0.9f);
			if (e < 1.0f) {
				// an engraved rope along the border
				float twist = (x - y) * 2.6f;
				float f = twist - (float) Math.floor(twist);
				float tone = e < 0.16f ? 1.15f : e > 0.86f ? 0.15f : e > 0.3f && e < 0.7f ? (f < 0.5f ? 0.95f : 0.45f) : 0.75f;
				return gold(x, y, tone);
			}
			if (e < 1.25f) return gold(x, y, 0.1f);
			if (crown(x, y)) return gold(x, y, (y + 4.5f) > 0.6f ? 0.3f : 0.95f);
			if (P.len(x, y + 5.9f) < 0.24f || P.len(Math.abs(x) - 1.3f, y + 5.5f) < 0.2f) return 0xFFF6F1E4; // pearls
			float sc = scroll(x, y);
			if (sc < 0.19f) return gold(x, y, sc > 0.12f ? 0.35f : 1f);
			// enamel with a faint damask lattice
			int c = P.mix(BLUE, BLUE_DARK, P.sat((y + 10) / 21f) * 0.8f + 0.2f * P.fbm(x * 0.7f, y * 0.7f, 2, 3));
			float a = (x + y) / 1.7f, b = (x - y) / 1.7f;
			float la = Math.abs(a - Math.round(a)), lb = Math.abs(b - Math.round(b));
			if (la < 0.05f || lb < 0.05f) c = P.mix(c, 0xFF5C78E0, 0.42f);
			else if (Math.abs(la - 0.5f) < 0.07f && Math.abs(lb - 0.5f) < 0.07f) c = P.mix(c, 0xFFE2B43C, 0.55f);
			if (sc < 0.34f) c = P.mul(c, 0.72f); // the scrollwork's shadow
			return c;
		}

		@Override
		public int back(float x, float y, float e) {
			if (e < 0.9f) return P.mul(gold(x, y, 0.6f), 0.8f);
			return Looks.woodBack(x, y, 9, 0xFF5B3A24, 0xFF2E1D12);
		}

		@Override
		public int grip(float u, float v) {
			int c = Looks.leatherGrip(u, v, 0xFF24388F);
			return v < 0.1f || v > 0.9f ? 0xFFC99B2E : c;
		}
	}
}
