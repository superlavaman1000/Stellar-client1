package com.stellarclient.cosmetics.shield;

/** Shield skins in stone, crystal, ice and lava: the obsidian slab, the crystal pane, frozen and molten. */
final class LooksMineral {
	private LooksMineral() {
	}

	// ------------------------------------------------------------------ Obsidian Slab

	/** A rough-hewn slab of obsidian: chipped corners, terraced fracture faces and a few glowing purple tears. */
	static final class Obsidian extends ShieldLook {
		private final float[] k = new float[5];

		@Override
		public boolean inside(float x, float y) {
			return P.poly(x, y, -3.6f, -11f, 2.2f, -11.3f, 5.4f, -9.1f, 5.8f, -2.5f, 5.1f, 3.4f, 5.6f, 7.8f, 3.0f, 11f, -2.4f, 11.3f, -5.3f, 8.9f,
				-5.7f, 2.0f, -5.0f, -4.2f, -5.7f, -8.4f);
		}

		private void facet(float x, float y) {
			P.cells(x * 0.36f + 3.3f + 0.25f * y * 0.36f, y * 0.3f + 7.1f, 21, k);
		}

		@Override
		public float relief(float x, float y, float e) {
			facet(x, y);
			float h = 0.25f * (float) Math.floor(k[2] * 3.99f) + 0.25f;
			if (e < 0.4f) h -= 0.25f;
			return Math.max(0, h);
		}

		@Override
		public int front(float x, float y, float e) {
			facet(x, y);
			int c = P.ramp(k[2], 0xFF150F1F, 0xFF261834, 0xFF1A1230, 0xFF2D1D42);
			float sheen = P.fbm(x * 0.55f + y * 0.6f, y * 0.22f - x * 0.2f, 3, 6);
			c = P.add(c, 0xFF8E7BC4, 0.55f * P.smooth(0.56f, 0.8f, sheen));
			float edge = k[1] - k[0];
			if (edge < 0.05f) c = P.mix(c, 0xFF7C62BC, 0.6f);
			else if (edge < 0.12f) c = P.mul(c, 1.25f);
			if (P.hash((int) Math.floor(x * 5), (int) Math.floor(y * 5), 3) > 0.985f) c = P.mix(c, 0xFFB79BFF, 0.7f);
			if (e < 0.18f) c = P.mul(c, 1.5f);
			return c;
		}

		private float tear(float x, float y) {
			float[] q = new float[5];
			P.cells(x * 0.5f + 11, y * 0.24f + 2, 8, q);
			if (q[2] < 0.6f) return 0;
			float dx = (x * 0.5f + 11 - q[3]) / 0.5f, dy = (y * 0.24f + 2 - q[4]) / 0.24f;
			float d = P.len(dx / 0.2f, Math.max(0, dy) / 1.5f + Math.max(0, -dy) / 0.3f);
			return P.sat(1 - d);
		}

		@Override
		public boolean hasGlow() {
			return true;
		}

		@Override
		public int glow(float x, float y, float e, float t) {
			float g = tear(x, y);
			if (g <= 0 || e < 0.5f) return 0;
			return P.alpha(P.mix(0xFF7A2BFF, 0xFFE2C8FF, g * g), Math.round(235 * P.sat(g * 1.6f)));
		}

		@Override
		public int back(float x, float y, float e) {
			facet(x, y);
			return P.mul(P.ramp(k[2], 0xFF150F1F, 0xFF261834, 0xFF1A1230), e < 0.4f ? 1.3f : 0.9f);
		}

		@Override
		public int grip(float u, float v) {
			return Looks.leatherGrip(u, v, 0xFF2F2540);
		}
	}

	// ------------------------------------------------------------------ Crystal Pane

	/** A cut crystal you can see through: a bright rim, tinted facets round a flat table, and glints that twinkle. */
	static final class Crystal extends ShieldLook {
		private static final float[] OUT = {0.6f, -11.6f, 4.2f, -7.6f, 5.5f, -1.5f, 4.6f, 6.2f, -0.4f, 11.6f, -4.6f, 6.8f, -5.5f, -0.8f, -3.9f, -7.4f};
		private static final float[] IN = new float[16];
		private static final int[] TINT = {0xFF7FE9FF, 0xFFA8C8FF, 0xFFC9A6FF, 0xFF8FD0FF, 0xFFE2B8FF, 0xFF9AF0F0, 0xFFB4B0FF, 0xFFD0F4FF};
		private static final float[][] GLINT = {{0.6f, -11.0f}, {2.3f, -3.6f}, {-2.6f, -3.2f}, {2.1f, 3.3f}, {-2.0f, 3.6f}, {-0.3f, 10.6f}, {4.6f, -1.4f}};

		static {
			for (int i = 0; i < 8; i++) {
				IN[i * 2] = OUT[i * 2] * 0.46f + 0.1f;
				IN[i * 2 + 1] = OUT[i * 2 + 1] * 0.46f;
			}
		}

		@Override
		public boolean inside(float x, float y) {
			return P.poly(x, y, OUT);
		}

		@Override
		public boolean glass(float x, float y, float e) {
			return e >= 0.45f;
		}

		@Override
		public float relief(float x, float y, float e) {
			return 0.25f;
		}

		private static int facet(float x, float y) {
			if (P.poly(x, y, IN)) return 8;
			for (int i = 0; i < 8; i++) {
				int j = (i + 1) % 8;
				if (P.poly(x, y, OUT[i * 2], OUT[i * 2 + 1], OUT[j * 2], OUT[j * 2 + 1], IN[j * 2], IN[j * 2 + 1], IN[i * 2], IN[i * 2 + 1])) return i;
			}
			return 0;
		}

		private static float ridge(float x, float y) {
			float d = 9;
			for (int i = 0; i < 8; i++) {
				int j = (i + 1) % 8;
				d = Math.min(d, P.seg(x, y, IN[i * 2], IN[i * 2 + 1], OUT[i * 2], OUT[i * 2 + 1]));
				d = Math.min(d, P.seg(x, y, IN[i * 2], IN[i * 2 + 1], IN[j * 2], IN[j * 2 + 1]));
			}
			return d;
		}

		@Override
		public int front(float x, float y, float e) {
			if (e < 0.45f) return P.mix(0xFFEAFBFF, 0xFF8FCBEA, P.sat(e / 0.45f) * 0.8f + 0.2f * P.noise(x * 2, y * 2, 4));
			int f = facet(x, y);
			float r = ridge(x, y);
			if (r < 0.1f) return 0xE6F4FDFF;
			int c;
			int a;
			if (f == 8) {
				c = P.mix(0xFFBEEBFF, 0xFFE9D8FF, P.sat((x + y * 0.5f + 4) / 8f));
				a = 92;
			} else {
				// each facet a tint of its own, brighter towards one side as if it bends the light
				float along = P.sat(0.5f + (x * (float) Math.cos(f * 0.9f) + y * (float) Math.sin(f * 0.9f)) / 9f);
				c = P.mix(TINT[f], 0xFFFFFFFF, 0.1f + 0.4f * along);
				a = 118 + (f * 37 % 5) * 14;
			}
			float streak = (x * 0.8f - y * 0.5f) * 0.5f;
			float sf = streak - (float) Math.floor(streak);
			if (sf > 0.44f && sf < 0.5f) {
				c = P.mix(c, 0xFFFFFFFF, 0.6f);
				a += 40;
			}
			if (r < 0.24f) a += 34;
			return P.alpha(c, a);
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
			float best = 0;
			for (int i = 0; i < GLINT.length; i++) {
				float dx = Math.abs(x - GLINT[i][0]), dy = Math.abs(y - GLINT[i][1]);
				if (dx > 1.3f || dy > 1.3f) continue;
				float tw = 0.5f + 0.5f * (float) Math.sin(t * (1.3f + 0.37f * i) + i * 2.1f);
				tw = tw * tw;
				float len = 0.45f + 0.8f * tw;
				float star = Math.max(P.sat(1 - dx / len) * P.sat(1 - dy / 0.13f), P.sat(1 - dy / len) * P.sat(1 - dx / 0.13f));
				star = Math.max(star, P.sat(1 - P.len(dx, dy) / 0.3f));
				best = Math.max(best, star * (0.25f + 0.75f * tw));
			}
			if (best <= 0.02f) return 0;
			return P.alpha(0xFFF2FCFF, Math.round(255 * P.sat(best * 1.3f)));
		}

		@Override
		public int back(float x, float y, float e) {
			return P.mix(0xFFD6F2FF, 0xFF7FB6D8, P.sat(e / 0.45f));
		}

		@Override
		public int grip(float u, float v) {
			return P.mul(Looks.metal(u * 6, v * 6, 0xFFA9C4DA, 2), v < 0.08f || v > 0.92f ? 0.7f : 1f);
		}
	}

	// ------------------------------------------------------------------ Frozen

	/** A heater shield of blue ice: frost creeping in from a raised rim, icicles along the bottom, a snowflake in relief. */
	static final class Frozen extends ShieldLook {
		private static final float W = 5.8f, SHOULDER = -1.0f, BOTTOM = 10.4f, POWER = 1.9f;
		private static final float[][] ICICLES = {{-4.3f, 2.5f, 0.6f}, {-2.6f, 3.3f, 0.62f}, {1.2f, 1.6f, 0.5f}, {2.9f, 2.9f, 0.62f}, {4.4f, 2.0f, 0.55f}};
		private static final float SX = 0, SY = -3.2f;
		private final float[] k = new float[5];

		private static float edgeY(float x) {
			return SHOULDER + (BOTTOM - SHOULDER) * (float) Math.pow(1 - Math.abs(x) / W, 1 / POWER);
		}

		private static float icicle(float x, float y) {
			for (float[] i : ICICLES) {
				float top = edgeY(i[0]);
				float v = (y - top) / i[1];
				if (v > -0.35f && v < 1 && Math.abs(x - i[0]) < i[2] * (float) Math.pow(1 - Math.max(0, v), 0.85)) return Math.max(0, v);
			}
			return -1;
		}

		@Override
		public boolean inside(float x, float y) {
			return Math.abs(x) <= P.heater(y, W, -10.6f, SHOULDER, BOTTOM, POWER) || icicle(x, y) >= 0;
		}

		private static boolean body(float x, float y) {
			return Math.abs(x) <= P.heater(y, W, -10.6f, SHOULDER, BOTTOM, POWER);
		}

		/** Distance to the snowflake: six arms, each with two pairs of barbs, round a small hub. */
		private static float flake(float x, float y) {
			float dx = x - SX, dy = y - SY;
			float r = P.len(dx, dy);
			if (r > 3.6f) return 9;
			double a = Math.atan2(dy, dx) + Math.PI / 2;
			double step = Math.PI / 3;
			a -= Math.round(a / step) * step;
			float along = r * (float) Math.cos(a), off = Math.abs(r * (float) Math.sin(a));
			float d = along < 3.3f ? off : P.len(along - 3.3f, off);
			for (float at : new float[] {1.5f, 2.4f}) {
				float len = at < 2 ? 1.0f : 0.7f;
				d = Math.min(d, P.seg(along, off, at, 0, at + len * 0.6f, len * 0.8f));
			}
			return Math.min(d, r - 0.5f);
		}

		private static float frost(float x, float y, float e) {
			float f = e + (P.fbm(x * 0.8f, y * 0.8f, 3, 4) - 0.5f) * 2.0f + (P.noise(x * 3.3f, y * 3.3f, 9) - 0.5f) * 0.6f;
			return 1 - P.smooth(0.9f, 2.3f, f);
		}

		@Override
		public float relief(float x, float y, float e) {
			if (!body(x, y)) return 0.25f;
			if (e < 0.55f) return 0.75f;
			if (flake(x, y) < 0.17f) return 0.75f;
			return frost(x, y, e) > 0.55f ? 0.5f : 0.25f;
		}

		@Override
		public int front(float x, float y, float e) {
			if (!body(x, y)) {
				float v = icicle(x, y);
				int c = P.mix(0xFFE6F8FF, 0xFF9AD6F5, P.sat(v * 0.9f));
				for (float[] i : ICICLES) if (Math.abs(x - i[0] + 0.14f) < 0.1f) c = P.mix(c, 0xFFFFFFFF, 0.7f);
				return c;
			}
			if (e < 0.55f) return P.mix(0xFFFFFFFF, 0xFFBFE6FA, P.sat(e / 0.55f) * 0.7f + 0.3f * P.noise(x * 4, y * 4, 2));
			float fl = flake(x, y);
			if (fl < 0.17f) return P.mix(0xFFFFFFFF, 0xFFCFF0FF, fl / 0.17f);
			// the ice: deeper blue towards the middle, with hairline cracks inside
			float depth = P.sat(e / 4.5f);
			int c = P.ramp(depth * 0.75f + 0.25f * P.fbm(x * 0.5f, y * 0.4f, 3, 12), 0xFF9BD8F6, 0xFF56A8E4, 0xFF2D78C6, 0xFF1D55A2);
			P.cells(x * 0.45f + 2.2f, y * 0.4f + 5.5f, 17, k);
			float crack = k[1] - k[0];
			if (crack < 0.035f) c = P.mix(c, 0xFFEFFAFF, 0.62f);
			else if (crack < 0.09f) c = P.mul(c, 1.14f);
			float band = (x * 0.6f + y) * 0.23f;
			float bf = band - (float) Math.floor(band);
			if (bf > 0.42f && bf < 0.5f) c = P.mix(c, 0xFFFFFFFF, 0.2f);
			if (fl < 0.36f) c = P.mul(c, 0.8f);
			float fr = frost(x, y, e);
			if (fr > 0) {
				float grain = 0.75f + 0.25f * P.noise(x * 7, y * 7, 23);
				c = P.mix(c, P.mul(0xFFF4FCFF, grain), P.sat(fr * 1.15f));
			}
			return c;
		}

		@Override
		public boolean hasGlow() {
			return true;
		}

		@Override
		public int glow(float x, float y, float e, float t) {
			// a few glints in the frost and a faint light in the snowflake
			if (!body(x, y)) return 0;
			if (flake(x, y) < 0.17f) return 0x50DFF6FF;
			int gx = (int) Math.floor(x / 1.6f), gy = (int) Math.floor(y / 1.6f);
			if (P.hash(gx, gy, 31) < 0.72f || frost(x, y, e) < 0.5f) return 0;
			float cx = (gx + 0.25f + 0.5f * P.hash(gx, gy, 5)) * 1.6f, cy = (gy + 0.25f + 0.5f * P.hash(gx, gy, 6)) * 1.6f;
			float dx = Math.abs(x - cx), dy = Math.abs(y - cy);
			float star = Math.max(P.sat(1 - dx / 0.5f) * P.sat(1 - dy / 0.1f), P.sat(1 - dy / 0.5f) * P.sat(1 - dx / 0.1f));
			return star <= 0.05f ? 0 : P.alpha(0xFFFFFFFF, Math.round(230 * star));
		}

		@Override
		public int back(float x, float y, float e) {
			if (!body(x, y)) return 0xFFB8E2F6;
			return Looks.metalBack(x, y, e, 0xFF6E9CC4, 0xFF3D5A78);
		}

		@Override
		public int grip(float u, float v) {
			return Looks.leatherGrip(u, v, 0xFF54779C);
		}
	}

	// ------------------------------------------------------------------ Molten

	/** Plates of dark basalt riding on lava: the cracks between them glow and the heat flows along them. */
	static final class Molten extends ShieldLook {
		private static final float[][] DRIPS = {{-3.2f, 10.7f}, {0.5f, 11.15f}, {3.4f, 10.4f}};
		private final float[] crack = new float[ShieldDesign.TW * ShieldDesign.TH];
		private final float[] plate = new float[ShieldDesign.TW * ShieldDesign.TH];
		private final float[] k = new float[5];

		private static int index(float x, float y) {
			int tx = Math.max(0, Math.min(ShieldDesign.TW - 1, (int) Math.floor((x + ShieldDesign.UNITS_W / 2f) * ShieldDesign.T)));
			int ty = Math.max(0, Math.min(ShieldDesign.TH - 1, (int) Math.floor((y + ShieldDesign.UNITS_H / 2f) * ShieldDesign.T)));
			return ty * ShieldDesign.TW + tx;
		}

		@Override
		public void prepare() {
			for (int ty = 0; ty < ShieldDesign.TH; ty++) {
				for (int tx = 0; tx < ShieldDesign.TW; tx++) {
					float x = ShieldDesign.x(tx), y = ShieldDesign.y(ty);
					float wx = x + (P.noise(x * 0.7f, y * 0.7f, 2) - 0.5f) * 1.1f, wy = y + (P.noise(x * 0.7f + 9, y * 0.7f, 3) - 0.5f) * 1.1f;
					P.cells(wx * 0.4f + 1.7f, wy * 0.36f + 0.3f, 14, k);
					float main = 1 - P.smooth(0.0f, 0.2f, k[1] - k[0]);
					float id = k[2];
					P.cells(wx * 0.95f + 4, wy * 0.95f, 15, k);
					float hair = (1 - P.smooth(0.0f, 0.09f, k[1] - k[0])) * 0.42f;
					crack[ty * ShieldDesign.TW + tx] = Math.max(main, hair);
					plate[ty * ShieldDesign.TW + tx] = id;
				}
			}
		}

		private static float drip(float x, float y) {
			float best = 9;
			for (float[] d : DRIPS) {
				if (y > 8.5f && y < d[1] && Math.abs(x - d[0]) < 0.4f) best = Math.min(best, Math.abs(x - d[0]) / 0.4f);
				float b = P.len(x - d[0], y - d[1]) / 0.55f;
				if (b < 1) best = Math.min(best, b);
			}
			return best;
		}

		@Override
		public boolean inside(float x, float y) {
			if (drip(x, y) < 1) return true;
			return P.roundBox(x, y - 0.1f, 5.6f, 10.2f, 1.5f) + (P.fbm(x * 0.55f, y * 0.55f, 3, 5) - 0.5f) * 1.5f < 0;
		}

		@Override
		public float relief(float x, float y, float e) {
			if (y > 9.6f && drip(x, y) < 1) return 0.25f;
			int i = index(x, y);
			float c = crack[i];
			if (c > 0.5f) return 0;
			float h = 0.5f + 0.25f * (float) Math.floor(plate[i] * 2.99f);
			if (c > 0.3f) h -= 0.25f;
			if (e < 0.35f) h -= 0.25f;
			return Math.max(0.25f, h);
		}

		private static int lava(float heat) {
			return P.ramp(heat, 0xFF7A1505, 0xFFC93208, 0xFFFF7A12, 0xFFFFC93A, 0xFFFFF4C4);
		}

		@Override
		public int front(float x, float y, float e) {
			if (y > 9.6f && drip(x, y) < 1) return lava(0.55f + 0.4f * (1 - drip(x, y)));
			int i = index(x, y);
			float c = crack[i];
			if (c > 0.5f) return lava(P.sat((c - 0.5f) * 2f));
			float rough = P.fbm(x * 1.6f, y * 1.6f, 4, 40);
			int rock = P.ramp(rough, 0xFF1E1716, 0xFF2D2422, 0xFF3D322D, 0xFF4A3E38);
			rock = P.mul(rock, 0.85f + 0.3f * plate[i]);
			if (P.noise(x * 5, y * 5, 61) > 0.8f) rock = P.mul(rock, 1.28f); // ash flecks on the crust
			return P.mix(rock, 0xFFB5330A, P.sat(c * 1.7f) * 0.85f); // hot where it meets the lava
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
			boolean dripping = y > 9.6f && drip(x, y) < 1;
			float c = dripping ? 0.85f : crack[index(x, y)];
			if (c < 0.16f) return 0;
			// the heat flows: slow blobs of brighter lava drifting up the cracks, over a steady pulse
			float flow = P.fbm(x * 0.32f + 3, y * 0.32f + t * 0.35f, 2, 70);
			float heat = c * (0.4f + 0.8f * flow) * (0.9f + 0.1f * (float) Math.sin(t * 2.1f + x));
			return P.alpha(lava(P.sat(heat * 1.05f)), Math.round(255 * P.sat((c - 0.16f) * 2.4f) * P.sat(0.45f + heat)));
		}

		@Override
		public int back(float x, float y, float e) {
			float rough = P.fbm(x * 1.6f, y * 1.6f, 4, 40);
			return P.mix(P.ramp(rough, 0xFF1E1716, 0xFF2D2422, 0xFF3D322D), 0xFF7A1505, crack[index(x, y)] * 0.5f);
		}

		@Override
		public int grip(float u, float v) {
			return Looks.leatherGrip(u, v, 0xFF3A2219);
		}
	}
}
