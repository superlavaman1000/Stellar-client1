package com.stellarclient.cosmetics.shield;

/** The riot shield, the stained glass window, the galaxy and Stellar's own shield. */
final class LooksModern {
	private LooksModern() {
	}

	// ------------------------------------------------------------------ Riot Shield

	/** Dark polymer with a bolted see-through window, ribs, a stencilled STELLAR plate and a hazard stripe. */
	static final class Riot extends ShieldLook {
		private static final int BODY = 0xFF2B303B, FRAME = 0xFF15181D;
		private static final String[] WORD = {
			"111.111.111.1...1...010.110",
			"1....1..1...1...1...101.101",
			"111..1..11..1...1...111.110",
			"..1..1..1...1...1...101.101",
			"111..1..111.111.111.101.101"};
		private static final float[][] BOLTS = {{-4.0f, -8.5f}, {4.0f, -8.5f}, {-4.0f, -2.3f}, {4.0f, -2.3f}, {0, -8.9f}, {0, -1.9f}, {-4.4f, -5.4f}, {4.4f, -5.4f}};

		@Override
		public boolean inside(float x, float y) {
			return P.roundBox(x, y, 5.75f, 11, 1.6f) < 0;
		}

		private static float windowSd(float x, float y) {
			return P.roundBox(x, y + 5.4f, 4.1f, 3.2f, 0.8f);
		}

		private static boolean plate(float x, float y) {
			return Math.abs(x) < 3.7f && y > -0.75f && y < 1.25f;
		}

		private static boolean letter(float x, float y) {
			int col = (int) Math.floor((x + 3.375f) / 0.25f), row = (int) Math.floor((y + 0.375f) / 0.25f);
			return row >= 0 && row < 5 && col >= 0 && col < 27 && WORD[row].charAt(col) == '1';
		}

		private static boolean rib(float y) {
			if (y < 2.2f || y > 6.9f) return false;
			float f = (y - 2.2f) / 1.3f;
			return f - Math.floor(f) < 0.46f;
		}

		private static boolean hazard(float x, float y) {
			return Math.abs(x) < 4.5f && y > 7.6f && y < 9.1f;
		}

		private static float bolt(float x, float y) {
			float d = 9;
			for (float[] b : BOLTS) d = Math.min(d, P.len(x - b[0], y - b[1]));
			return d;
		}

		@Override
		public boolean glass(float x, float y, float e) {
			return windowSd(x, y) < 0 && bolt(x, y) >= 0.26f;
		}

		@Override
		public float relief(float x, float y, float e) {
			float w = windowSd(x, y);
			if (w < 0.6f) return bolt(x, y) < 0.26f ? 1f : 0.75f;
			if (e < 0.7f) return 0.5f;
			if (plate(x, y) || hazard(x, y) || (rib(y) && Math.abs(x) < 4.5f)) return 0.5f;
			return 0.25f;
		}

		@Override
		public int front(float x, float y, float e) {
			float w = windowSd(x, y);
			if (w < 0 && bolt(x, y) >= 0.26f) {
				float s = (x + y * 0.8f) * 0.3f;
				float f = s - (float) Math.floor(s);
				int a = 52 + (f > 0.2f && f < 0.34f ? 60 : f > 0.42f && f < 0.46f ? 40 : 0);
				if (w > -0.35f) a += 50;
				return P.alpha(P.mix(0xFF9FD8F0, 0xFFFFFFFF, a > 100 ? 0.5f : 0.12f), a);
			}
			if (w < 0.6f) {
				if (bolt(x, y) < 0.26f) return Looks.dome(0, bolt(x, y), 0.3f, 0xFFC4CCD6);
				return P.mul(0xFF1B1E25, w < 0.12f ? 1.6f : 0.95f + 0.15f * P.noise(x * 6, y * 6, 2));
			}
			if (e < 0.7f) return P.mul(FRAME, e < 0.16f ? 1.9f : e > 0.58f ? 0.7f : 1f + 0.2f * P.noise(x * 6, y * 6, 3));
			if (plate(x, y)) {
				if (letter(x, y)) return 0xFF1B2029;
				boolean rim = Math.abs(x) > 3.55f || y < -0.6f || y > 1.1f;
				return rim ? 0xFF9AA2AE : P.mul(0xFFE9EDF3, 0.94f + 0.08f * P.noise(x * 5, y * 5, 4));
			}
			if (hazard(x, y)) {
				float s = (x + y) * 0.6f;
				boolean yellow = s - Math.floor(s) < 0.5f;
				return P.mul(yellow ? 0xFFF2C230 : 0xFF1B1B1D, 0.9f + 0.15f * P.noise(x * 4, y * 4, 5));
			}
			int c = P.mul(BODY, 0.9f + 0.2f * P.noise(x * 9, y * 9, 6) + 0.1f * P.fbm(x * 0.5f, y * 0.5f, 2, 7));
			if (rib(y) && Math.abs(x) < 4.5f) c = P.mul(c, 1.22f);
			return c;
		}

		@Override
		public int back(float x, float y, float e) {
			if (e < 0.7f) return FRAME;
			int c = P.mul(BODY, 0.75f + 0.15f * P.noise(x * 9, y * 9, 6));
			if (Math.abs(x) < 2.6f && y > 3.6f && y < 8.6f) c = P.mul(0xFF3C4250, 0.85f + 0.25f * P.noise(x * 3, y * 3, 2)); // the forearm pad
			for (float sy : new float[] {-0.4f, 2.4f}) {
				if (Math.abs(y - sy) < 0.55f && Math.abs(x) < 4.6f) c = Math.abs(Math.abs(x) - 4.1f) < 0.3f ? 0xFF9AA2AE : 0xFF101114;
			}
			return c;
		}

		@Override
		public int grip(float u, float v) {
			float f = v * 11;
			return P.mul(0xFF1D1E22, (f - Math.floor(f) < 0.3f ? 0.6f : 1.15f) * (0.9f + 0.2f * P.noise(u * 20, v * 20, 1)));
		}
	}

	// ------------------------------------------------------------------ Stained Glass

	/** A pointed church window: coloured panes you can see through, held in dark lead inside a gold frame. */
	static final class StainedGlass extends ShieldLook {
		private static final float W = 5.75f, SPRING = -1.4f, RAD = 11.5f, RX = 0, RY = -4.9f, LX = 0, LY = 4.9f;

		@Override
		public boolean inside(float x, float y) {
			if (Math.abs(x) > W || y > 11) return false;
			if (y >= SPRING) return true;
			return P.len(x - W, y - SPRING) <= RAD && P.len(x + W, y - SPRING) <= RAD;
		}

		/** Distance to the nearest lead line. */
		private static float lead(float x, float y) {
			float r = P.len(x - RX, y - RY);
			float d = Math.min(Math.abs(r - 3.3f), Math.abs(r - 1.15f));
			if (r > 1.15f && r < 3.3f) {
				double a = Math.atan2(y - RY, x - RX) - Math.PI / 8;
				double step = Math.PI / 4;
				a -= Math.round(a / step) * step;
				d = Math.min(d, Math.abs(r * (float) Math.sin(a)));
			}
			if (r > 3.3f) {
				// the rose's ties to the frame, and the mullion below it
				if (y < -1.1f) d = Math.min(d, Math.min(Math.abs(y - RY), x * x < 0.5f && y < RY ? Math.abs(x) : 9));
				if (y > RY && y < -1.1f) d = Math.min(d, Math.abs(x));
			}
			d = Math.min(d, Math.abs(y + 1.1f)); // the transom
			if (y > -1.1f) {
				d = Math.min(d, Math.abs(x));
				d = Math.min(d, Math.abs(y - LY));
				float loz = Math.abs(x - LX) / 3.7f + Math.abs(y - LY) / 5.2f;
				d = Math.min(d, Math.abs(loz - 1) * 3.0f);
			}
			return d;
		}

		private static int pane(float x, float y) {
			float r = P.len(x - RX, y - RY);
			if (r < 1.15f) return 0xFFFFE27A;
			if (r < 3.3f) {
				double a = Math.atan2(y - RY, x - RX) - Math.PI / 8;
				int petal = (int) Math.floor(a / (Math.PI / 4) + 80.5);
				return (petal & 1) == 0 ? 0xFFC8283C : 0xFFF2A62C;
			}
			if (y < -1.1f) return y < RY ? 0xFF2F62D6 : 0xFF27A866;
			float loz = Math.abs(x - LX) / 3.7f + Math.abs(y - LY) / 5.2f;
			boolean left = x < 0, up = y < LY;
			if (loz < 1) return left == up ? 0xFF9450D8 : 0xFF4FA6EA;
			return up ? 0xFFC8283C : 0xFF1FA99C;
		}

		@Override
		public boolean glass(float x, float y, float e) {
			return e >= 1.0f && lead(x, y) >= 0.2f;
		}

		@Override
		public float relief(float x, float y, float e) {
			return e < 0.75f ? 0.75f : 0.5f;
		}

		@Override
		public int front(float x, float y, float e) {
			if (e < 0.75f) {
				float f = (x - y) * 1.6f;
				float notch = f - (float) Math.floor(f);
				float tone = e < 0.15f ? 1.25f : e > 0.62f ? 0.45f : notch < 0.12f ? 0.7f : 1f;
				return P.mul(Looks.metal(y, x, 0xFFD9AD3A, 5), tone);
			}
			float l = lead(x, y);
			if (e < 1.0f || l < 0.2f) return P.mul(0xFF2C2C35, l < 0.08f && e >= 1 ? 1.7f : 0.9f + 0.25f * P.noise(x * 5, y * 5, 3));
			int c = pane(x, y);
			// hand-made glass: mottled, a little brighter in the middle of each pane
			c = P.mul(c, 0.82f + 0.3f * P.fbm(x * 1.1f, y * 1.1f, 3, 9) + 0.12f * P.sat(l / 1.2f));
			float s = (x - y * 0.7f) * 0.35f;
			float f = s - (float) Math.floor(s);
			int a = 172 + Math.round(30 * P.noise(x * 2, y * 2, 4));
			if (f > 0.46f && f < 0.5f) c = P.mix(c, 0xFFFFFFFF, 0.3f);
			return P.alpha(c, a);
		}

		@Override
		public boolean hasGlow() {
			return true;
		}

		@Override
		public int glow(float x, float y, float e, float t) {
			// the panes shine a little, as if lit from behind; the heart of the rose most of all
			if (e < 1.0f || lead(x, y) < 0.2f) return 0;
			boolean heart = P.len(x - RX, y - RY) < 1.15f;
			return P.alpha(pane(x, y), heart ? 120 : 46);
		}

		@Override
		public int back(float x, float y, float e) {
			if (e < 0.75f) return P.mul(Looks.metal(y, x, 0xFFD9AD3A, 5), 0.7f);
			return 0xFF26262E;
		}

		@Override
		public int grip(float u, float v) {
			return P.mul(Looks.metal(u * 5, v * 5, 0xFF4A4A55, 3), v < 0.08f || v > 0.92f ? 1.5f : 1f);
		}
	}

	// ------------------------------------------------------------------ Galaxy

	/** A window onto deep space in a silver-violet frame: a spiral galaxy in coloured gas, and stars that drift and twinkle. */
	static final class Galaxy extends ShieldLook {
		private static final float GX = 0.3f, GY = -2.4f;

		@Override
		public boolean inside(float x, float y) {
			float ay = Math.abs(y) / 11.6f;
			return ay < 1 && Math.abs(x) <= 5.9f * (float) Math.pow(1 - Math.pow(ay, 2.4), 0.62);
		}

		@Override
		public float relief(float x, float y, float e) {
			if (e < 0.7f) return stud(x, y, e) ? 1f : 0.75f;
			return e < 0.95f ? 0.25f : 0;
		}

		private static boolean stud(float x, float y, float e) {
			if (e < 0.2f || e > 0.5f) return false;
			float f = y / 2.6f + 0.5f;
			return Math.abs(f - Math.round(f)) * 2.6f < 0.2f;
		}

		/** The galaxy's light at a point, 0 to 1: a bright core and two arms winding out of it. */
		private static float spiral(float x, float y) {
			float dx = x - GX, dy = (y - GY) * 1.45f;
			float sx = dx * 0.94f + dy * 0.34f, sy = -dx * 0.34f + dy * 0.94f;
			float rho = P.len(sx, sy);
			double phi = Math.atan2(sy, sx);
			float arm = 0.5f + 0.5f * (float) Math.cos(2 * (phi - 2.2 * Math.log(rho + 0.35)));
			float disk = (float) Math.exp(-rho / 2.6f);
			return P.sat(disk * (0.25f + 0.9f * arm * arm) + (float) Math.exp(-rho * rho / 0.55f));
		}

		private static int space(float x, float y) {
			int c = P.ramp(P.fbm(x * 0.2f, y * 0.2f, 2, 3), 0xFF05040F, 0xFF0D0930, 0xFF1A0E4A);
			float pink = P.smooth(0.5f, 0.78f, P.fbm(x * 0.33f + 3, y * 0.28f, 4, 11));
			float blue = P.smooth(0.5f, 0.8f, P.fbm(x * 0.28f - 5, y * 0.33f + 9, 4, 23));
			float teal = P.smooth(0.58f, 0.82f, P.fbm(x * 0.4f + 14, y * 0.36f - 4, 3, 37));
			c = P.add(c, 0xFFC23BD0, pink * 0.6f);
			c = P.add(c, 0xFF2F6FE8, blue * 0.62f);
			c = P.add(c, 0xFF1FC9B8, teal * 0.3f);
			float g = spiral(x, y);
			c = P.add(c, P.ramp(g, 0xFF5A3FD0, 0xFFB98CFF, 0xFFFFE6C8, 0xFFFFFFFF), g * 0.95f);
			// far-off stars that stay put
			if (P.hash((int) Math.floor(x * 8), (int) Math.floor(y * 8), 51) > 0.992f) c = P.add(c, 0xFFBFC8FF, 0.6f);
			return c | 0xFF000000;
		}

		@Override
		public int front(float x, float y, float e) {
			if (e < 0.7f) {
				if (stud(x, y, e)) return 0xFFF4F0FF;
				int c = Looks.metal(y, x, P.mix(0xFFB1A8F0, 0xFF6C62B8, P.sat((y + 11) / 22f)), 8);
				return P.mul(c, e < 0.14f ? 1.3f : e > 0.58f ? 0.5f : 1f);
			}
			if (e < 0.95f) return 0xFF120E2C;
			return space(x, y);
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
			if (e < 0.95f) return 0;
			// the stars turn slowly about the galaxy's heart
			double w = t * 0.045;
			float dx = x - GX, dy = y - GY;
			float c = (float) Math.cos(w), s = (float) Math.sin(w);
			float px = (dx * c + dy * s) * 0.95f, py = (-dx * s + dy * c) * 0.95f;
			int gx = (int) Math.floor(px), gy = (int) Math.floor(py);
			float star = 0;
			int tint = 0xFFFFFFFF;
			for (int j = -1; j <= 1; j++) {
				for (int i = -1; i <= 1; i++) {
					int cx = gx + i, cy = gy + j;
					float h = P.hash(cx, cy, 71);
					if (h < 0.3f) continue;
					float ox = Math.abs(px - (cx + 0.15f + 0.7f * P.hash(cx, cy, 72))), oy = Math.abs(py - (cy + 0.15f + 0.7f * P.hash(cx, cy, 73)));
					float tw = 0.5f + 0.5f * (float) Math.sin(t * (0.9f + 2.6f * P.hash(cx, cy, 74)) + 6.283f * P.hash(cx, cy, 75));
					float b;
					if (h > 0.9f) {
						// a bright star with a cross of light
						float len = 0.3f + 0.42f * tw;
						b = Math.max(P.sat(1 - ox / len) * P.sat(1 - oy / 0.07f), P.sat(1 - oy / len) * P.sat(1 - ox / 0.07f));
						b = Math.max(b, P.sat(1 - P.len(ox, oy) / 0.17f)) * (0.55f + 0.45f * tw);
					} else {
						b = P.sat(1 - P.len(ox, oy) / (0.07f + 0.06f * h)) * (0.3f + 0.7f * tw);
					}
					if (b > star) {
						star = b;
						float hue = P.hash(cx, cy, 76);
						tint = hue < 0.5f ? 0xFFFFFFFF : hue < 0.7f ? 0xFFBFD8FF : hue < 0.86f ? 0xFFFFE9B8 : 0xFFFFC4EC;
					}
				}
			}
			float g = spiral(x, y);
			float breathe = 0.85f + 0.15f * (float) Math.sin(t * 0.8f);
			int base = P.alpha(space(x, y), Math.round(P.sat(0.3f + 0.6f * g * breathe) * 255));
			if (star <= 0.03f) return base;
			return P.mix(base, P.alpha(tint, 255), P.sat(star * 1.25f));
		}

		@Override
		public int back(float x, float y, float e) {
			int c = Looks.metalBack(x, y, e, 0xFF4A4380, 0xFF1B1838);
			return P.hash((int) Math.floor(x * 3), (int) Math.floor(y * 3), 9) > 0.96f && e > 0.8f ? 0xFFD8D0FF : c;
		}

		@Override
		public int grip(float u, float v) {
			int c = Looks.leatherGrip(u, v, 0xFF2D2658);
			return v < 0.08f || v > 0.92f ? 0xFFB1A8F0 : c;
		}
	}

	// ------------------------------------------------------------------ Stellar

	/** Stellar's own: midnight plate, a rim that runs from cyan to purple, and the blocky S lit from within. */
	static final class Stellar extends ShieldLook {
		private static final String[] S = {"1111", "1...", "1111", "...1", "1111"};
		private static final float CELL = 1.5f, SX = -3f, SY = -5.6f, KX = 4.05f, KY = -8.6f;

		@Override
		public boolean inside(float x, float y) {
			return P.poly(x, y, -4.3f, -11.2f, 4.3f, -11.2f, 6, -9.3f, 6, 2.6f, 0, 11.5f, -6, 2.6f, -6, -9.3f);
		}

		private static boolean block(int col, int row) {
			return row >= 0 && row < 5 && col >= 0 && col < 4 && S[row].charAt(col) == '1';
		}

		/** 2 on the S, 1 on the dark outline round it, 0 elsewhere. */
		private static int letter(float x, float y) {
			float u = (x - SX) / CELL, v = (y - SY) / CELL;
			if (block((int) Math.floor(u), (int) Math.floor(v))) return 2;
			float m = 0.3f / CELL;
			for (int j = -1; j <= 1; j++) {
				for (int i = -1; i <= 1; i++) if (block((int) Math.floor(u + i * m), (int) Math.floor(v + j * m))) return 1;
			}
			return 0;
		}

		private static float sparkle(float x, float y) {
			float dx = Math.abs(x - KX), dy = Math.abs(y - KY);
			return Math.max(P.sat(1 - dx / 1.05f) * (dy < 0.19f ? 1 : 0), P.sat(1 - dy / 1.05f) * (dx < 0.19f ? 1 : 0));
		}

		private static int gradient(float y) {
			return P.ramp(P.sat((y + 11) / 22f), 0xFF22E3F5, 0xFF2F8BF5, 0xFF5B5BF6, 0xFF9B4DF6);
		}

		@Override
		public float relief(float x, float y, float e) {
			if (e < 0.7f) return 0.75f;
			int l = letter(x, y);
			if (l == 2) return 1f;
			if (l == 1) return 0.75f;
			if (sparkle(x, y) > 0) return 0.5f;
			return e < 1.0f ? 0 : 0.25f;
		}

		@Override
		public int front(float x, float y, float e) {
			if (e < 0.7f) {
				int c = Looks.metal(y, x, gradient(y), 4);
				return P.mul(c, e < 0.12f ? 1.25f : e < 0.28f ? 1.08f : e > 0.58f ? 0.5f : 0.86f);
			}
			int l = letter(x, y);
			if (l == 2) {
				float v = (y - SY) / CELL;
				float inRow = v - (float) Math.floor(v);
				int c = P.ramp(P.sat((y - SY) / (5 * CELL)), 0xFF1CEBFA, 0xFF2D86F6, 0xFF8E3FF2);
				return P.mul(c, inRow < 0.3f ? 1.22f : inRow > 0.85f ? 0.8f : 1f); // each bar lit along its top
			}
			if (l == 1) return 0xFF0A1136;
			if (sparkle(x, y) > 0) return P.mix(0xFFBFD4FF, 0xFFFFFFFF, sparkle(x, y));
			if (e < 1.0f) return 0xFF070A1E;
			// the plate: midnight blue with a faint pixel grid and a few stars
			int c = P.mix(0xFF141A48, 0xFF0C1030, P.sat((y + 11) / 22f) + 0.15f * (P.fbm(x * 0.4f, y * 0.4f, 2, 4) - 0.5f));
			float gx = x - (float) Math.floor(x), gy = y - (float) Math.floor(y);
			if (gx < 0.13f || gy < 0.13f) c = P.mul(c, 1.3f);
			if (P.hash((int) Math.floor(x * 4), (int) Math.floor(y * 4), 13) > 0.975f) c = P.mix(c, 0xFFBFD4FF, 0.75f);
			return c;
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
			// a band of light sweeps up across the shield every few seconds
			float sweep = (x * 0.45f - y) / 30f + t * 0.16f;
			sweep -= Math.floor(sweep);
			float band = P.sat(1 - Math.abs(sweep - 0.5f) / 0.06f);
			if (e < 0.7f) {
				if (e < 0.1f || e > 0.3f) return band > 0 ? P.alpha(0xFFFFFFFF, Math.round(90 * band)) : 0;
				float pulse = 0.7f + 0.3f * (float) Math.sin(t * 1.5f - y * 0.3f);
				return P.alpha(P.mix(gradient(y), 0xFFFFFFFF, 0.35f + 0.5f * band), Math.round(200 * pulse));
			}
			int l = letter(x, y);
			if (l == 2) {
				int c = P.ramp(P.sat((y - SY) / (5 * CELL)), 0xFF1CEBFA, 0xFF2D86F6, 0xFF8E3FF2);
				return P.alpha(P.mix(c, 0xFFFFFFFF, 0.75f * band), Math.round(150 + 105 * band));
			}
			float k = sparkle(x, y);
			if (k > 0) {
				float tw = 0.55f + 0.45f * (float) Math.sin(t * 2.4f);
				return P.alpha(0xFFFFFFFF, Math.round(255 * P.sat(k * 1.4f) * tw));
			}
			return 0;
		}

		@Override
		public int back(float x, float y, float e) {
			if (e < 0.7f) return P.mul(gradient(y), 0.7f);
			return Looks.metalBack(x, y, 9, 0xFF1A2052, 0xFF0A0D26);
		}

		@Override
		public int grip(float u, float v) {
			int c = Looks.leatherGrip(u, v, 0xFF1B2258);
			return v < 0.08f || v > 0.92f ? 0xFF22D3EE : c;
		}
	}
}
