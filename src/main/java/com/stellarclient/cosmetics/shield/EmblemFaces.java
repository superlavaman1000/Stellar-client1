package com.stellarclient.cosmetics.shield;

import static com.stellarclient.cosmetics.shield.ShieldFaces.outline;
import static com.stellarclient.cosmetics.shield.ShieldFaces.over;
import static com.stellarclient.cosmetics.shield.SkyFaces.spot;
import static com.stellarclient.cosmetics.shield.SkyFaces.wrap;

import com.stellarclient.cosmetics.shield.ShieldFaces.Face;

/**
 * Shield faces built round one emblem: Yin Yang, Phoenix, Lotus, Red Cloud and Dharma Wheel. Same units as
 * {@link ShieldFaces}: x from -5 to 5, y from -10 (top) to 10. Plain Java, no game classes.
 */
final class EmblemFaces {
	private EmblemFaces() {
	}

	/** Distance to a stroke from a to b that narrows from width wa to wb (negative inside). */
	static float taper(float x, float y, float ax, float ay, float bx, float by, float wa, float wb) {
		float vx = bx - ax, vy = by - ay, px = x - ax, py = y - ay;
		float h = P.sat((px * vx + py * vy) / (vx * vx + vy * vy));
		return P.len(px - vx * h, py - vy * h) - P.lerp(wa, wb, h);
	}

	/** Polished gold: shadow to highlight, l from 0 to 1. */
	static int gold(float l) {
		return P.ramp(l, 0xFF4A2A06, 0xFF8A5A10, 0xFFC8901E, 0xFFF0C24A, 0xFFFFF0B0);
	}

	// ------------------------------------------------------------------ Yin Yang

	/**
	 * The two halves in balance, ringed in gold on a misty ink field, with the trigrams for sky and earth above and
	 * below. The symbol turns slowly.
	 */
	static final class YinYang extends Face {
		static final float R = 3.85f;

		@Override
		public int color(float x, float y) {
			int c = P.ramp((y + 10) / 20f, 0xFF0A161C, 0xFF12262C, 0xFF0F2026, 0xFF081218);
			float mist = P.fbm(x * 0.35f + 2, y * 0.3f, 4, 301);
			c = P.add(c, 0xFF1E4248, P.sat(mist * 1.8f - 0.65f) * 0.8f);
			c = P.add(c, 0xFF14302C, spot(x, y, 7) * 0.6f);
			// a fine gold line inside the rim
			float frame = Math.abs(P.box(x, y, 4.3f, 9.3f)) - 0.1f;
			c = over(c, gold(0.55f + 0.2f * P.sat(-y / 10)), frame);
			// sky (three whole lines) above, earth (three broken lines) below
			c = trigram(c, x, y + 7.05f, false);
			c = trigram(c, x, y - 7.05f, true);
			return c;
		}

		static int trigram(int c, float x, float y, boolean broken) {
			if (Math.abs(y) > 1.3f || Math.abs(x) > 2) return c;
			for (int i = -1; i <= 1; i++) {
				float ly = y - i * 0.74f;
				float d = P.box(x, ly, 1.65f, 0.22f);
				if (broken) d = Math.max(d, 0.3f - Math.abs(x));
				int g = gold(0.75f - ly * 1.1f);
				c = over(c, g, d);
				c = outline(c, 0xFF1A1004, d, 0.04f);
			}
			return c;
		}

		/** Distance to the dark half (negative inside), the symbol turned by a. */
		static float dark(float x, float y, float a) {
			float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
			float u = x * ca + y * sa, v = -x * sa + y * ca;
			float half = R / 2;
			float top = P.len(u, v + half) - half, bottom = P.len(u, v - half) - half;
			float d = Math.max(Math.min(-u, top), -bottom);
			float dotR = R * 0.15f;
			float dotTop = P.len(u, v + half) - dotR, dotBottom = P.len(u, v - half) - dotR;
			return Math.min(Math.max(d, -dotTop), dotBottom);
		}

		static float turn(float t) {
			return t * 0.3f;
		}

		@Override
		public int animate(int c, float x, float y, float t) {
			float r = P.len(x, y);
			if (r > R + 0.75f) return c;
			// the gold ring, bevelled and lit from the top left
			float ring = Math.abs(r - (R + 0.24f)) - 0.24f;
			if (ring < 0.2f) {
				float across = (r - R) / 0.48f;
				float lit = 0.5f + 0.32f * (float) Math.cos(Math.PI * (across - 0.35f)) - 0.18f * (x + y) / r;
				c = over(c, gold(lit), ring);
				c = outline(c, 0xFF140C02, ring, 0.05f);
			}
			float disc = r - R;
			if (disc < 0.2f) {
				float d = dark(x, y, turn(t));
				// lit like a smooth stone: bright top left, falling off towards the edge
				float light = -(x + y) / (R * 1.6f);
				float edge = (r / R) * (r / R);
				int pearl = P.mul(P.mix(0xFFFBF7EC, 0xFFCFC6B4, P.sat(edge * edge * 0.9f - light * 0.4f)), 1 + 0.05f * light);
				int ink = P.mix(0xFF1A1C26, 0xFF07080C, P.sat(edge * 0.7f - light * 0.5f));
				ink = P.add(ink, 0xFF3A4050, spot(x + 1.4f, y + 1.6f, 1.8f) * 0.5f);
				int col = P.mix(ink, pearl, P.sat(0.5f + d * 5));
				c = over(c, col, disc);
			}
			return c;
		}

		@Override
		public int glow(float x, float y, float t) {
			float r = P.len(x, y);
			float pulse = 0.55f + 0.45f * (float) Math.sin(t * 1.4f);
			float ring = P.sat(1 - Math.abs(r - (R + 0.24f)) / 0.55f);
			float tri = 0;
			for (int i = -1; i <= 1; i++) {
				float bar = P.box(x, Math.abs(y) - 7.05f - i * 0.74f, 1.65f, 0.22f);
				if (y > 0) bar = Math.max(bar, 0.3f - Math.abs(x));
				tri = Math.max(tri, P.sat(0.5f - bar * 4) * 0.4f);
			}
			float a = Math.max(ring * ring * 0.5f, tri) * pulse;
			return P.alpha(0xFFFFD878, Math.round(a * 140));
		}

		@Override
		public boolean glows() {
			return true;
		}
	}

	// ------------------------------------------------------------------ Phoenix

	/** A fire bird rising with its wings raised, a crest of flame and a long burning tail; embers drift up. */
	static final class Phoenix extends Face {
		/** Wing feathers, root to tip of the wing: how far along the wing's leading edge, angle (up from outward), length, width. */
		private static final float[][] WING = {
			{0.0f, -0.55f, 2.3f, 0.5f}, {0.17f, -0.22f, 2.9f, 0.55f}, {0.34f, 0.12f, 3.2f, 0.58f}, {0.5f, 0.45f, 3.3f, 0.58f},
			{0.66f, 0.78f, 3.1f, 0.56f}, {0.82f, 1.08f, 2.7f, 0.52f}, {1.0f, 1.36f, 2.0f, 0.46f},
		};
		/** Tail feathers: angle from straight down, length, width, how much it curls out. */
		private static final float[][] TAIL = {
			{-0.5f, 7.6f, 0.62f, 0.55f}, {0.5f, 7.6f, 0.62f, 0.55f}, {-0.24f, 8.8f, 0.7f, 0.3f}, {0.24f, 8.8f, 0.7f, 0.3f}, {0, 9.4f, 0.78f, 0},
		};

		/** A point on the wing's leading edge, s from the shoulder (0) to the wrist (1), on the right. */
		static float edgeX(float s) {
			return (1 - s) * (1 - s) * 0.8f + 2 * s * (1 - s) * 2.9f + s * s * 2.6f;
		}

		static float edgeY(float s) {
			return (1 - s) * (1 - s) * -3.5f + 2 * s * (1 - s) * -4.4f + s * s * -8.2f;
		}

		/**
		 * A long flame-shaped feather f (from {@link #make}): distance (negative inside), and in out[0] how far along it
		 * the point is (0 root to 1 tip), out[1] how far from its middle line (0 middle to 1 edge).
		 */
		static float feather(float x, float y, float[] f, float[] out) {
			float px = x - f[0], py = y - f[1];
			if (px * px + py * py > f[7]) return 9;
			float dx = f[2], dy = f[3], len = f[4];
			float u = px * dx + py * dy;
			if (u < -0.3f || u > len + 0.3f) return 9;
			float s = P.sat(u / len);
			// the middle line bends: tips curl
			float v = -px * dy + py * dx - f[6] * len * s * s;
			float half = f[5] * (float) Math.sin(Math.PI * Math.sqrt(s));
			out[0] = s;
			out[1] = P.sat(Math.abs(v) / Math.max(0.03f, half));
			return Math.max(Math.abs(v) - half, Math.max(-u, u - len));
		}

		/** A feather from root (rx, ry) pointing at angle a (radians, up from the +x axis), bent by bend. */
		static float[] make(float rx, float ry, float a, float len, float w, float bend) {
			float reach = len + w + Math.abs(bend) * len + 0.4f;
			return new float[] {rx, ry, (float) Math.cos(a), -(float) Math.sin(a), len, w, bend, reach * reach};
		}

		/** Every feather as it lies at time t: the tail's, the wing's long feathers and their coverts. */
		private static final class Pose {
			final float t;
			final float[][] tail = new float[TAIL.length][], wing = new float[WING.length][], coverts = new float[WING.length][];

			Pose(float t) {
				this.t = t;
				for (int i = 0; i < TAIL.length; i++) {
					float[] f = TAIL[i];
					float sway = t <= 0 ? 0 : 0.05f * (float) Math.sin(t * 1.6f + i * 1.3f);
					tail[i] = make(0, 0.2f, (float) (-Math.PI / 2) + f[0] + sway, f[1], f[2], -Math.signum(f[0]) * f[3] * 0.25f);
				}
				float beat = t <= 0 ? 0 : 0.07f * (float) Math.sin(t * 2.0f);
				for (int i = 0; i < WING.length; i++) {
					float[] f = WING[i];
					float a = f[1] + beat * (0.5f + f[0]);
					wing[i] = make(edgeX(f[0]), edgeY(f[0]), a, f[2], f[3], 0.12f);
					coverts[i] = make(edgeX(f[0]), edgeY(f[0]), a, f[2] * 0.48f, f[3] * 0.95f, 0.12f);
				}
			}
		}

		private volatile Pose pose;

		private Pose pose(float t) {
			Pose p = pose;
			if (p == null || p.t != t) pose = p = new Pose(t);
			return p;
		}

		/** Distance to the body, neck and head (negative inside). */
		static float body(float x, float y) {
			float chest = P.len(x / 1.15f, (y + 2.9f) / 1.55f) - 1;
			chest *= 1.15f;
			float belly = taper(x, y, 0, -2.4f, 0, 0.9f, 0.95f, 0.18f);
			float neck = taper(x, y, 0, -4.0f, 0.25f, -5.2f, 0.6f, 0.48f);
			float head = P.len(x - 0.32f, y + 5.62f) - 0.66f;
			return Math.min(Math.min(chest, belly), Math.min(neck, head));
		}

		static boolean beak(float x, float y) {
			return P.poly(x, y, 0.82f, -5.95f, 1.95f, -5.5f, 1.6f, -5.22f, 0.86f, -5.28f);
		}

		/** Distance to the crest: three flames sweeping back from the head. */
		static float crest(float x, float y, float t) {
			float w = t <= 0 ? 0 : 0.12f * (float) Math.sin(t * 3.1f);
			float d = taper(x, y, 0.15f, -6.0f, -0.8f + w, -8.1f, 0.24f, 0.02f);
			d = Math.min(d, taper(x, y, 0.45f, -6.15f, 0.25f + w * 0.7f, -8.6f, 0.22f, 0.02f));
			d = Math.min(d, taper(x, y, -0.15f, -5.7f, -1.5f + w, -7.1f, 0.2f, 0.02f));
			return d;
		}

		/** Embers rising: brightness 0 to 1. */
		static float embers(float x, float y, float t) {
			float cell = 1.15f;
			float gx = x / cell, gy = (y + t * 1.4f) / cell;
			int ix = (int) Math.floor(gx), iy = (int) Math.floor(gy);
			if (P.hash(ix, iy, 321) > 0.32f) return 0;
			float drift = 0.25f * (float) Math.sin(t * 1.5f + ix * 2.1f + iy);
			float ex = ix + 0.5f + 0.35f * (P.hash(ix, iy, 322) - 0.5f) * 2 + drift / cell, ey = iy + 0.5f;
			float d = P.len(gx - ex, gy - ey) * cell;
			float flick = 0.6f + 0.4f * (float) Math.sin(t * 7 + 6.28f * P.hash(ix, iy, 323));
			return P.sat(1 - d / 0.2f) * flick * P.sat((y + 10) / 6);
		}

		@Override
		public int color(float x, float y) {
			float r = P.len(x, (y + 3) * 0.6f);
			int c = P.ramp(P.sat(r / 6.5f), 0xFF5A1A2E, 0xFF34122E, 0xFF1C0C24, 0xFF0C0612);
			float smoke = P.fbm(x * 0.5f, y * 0.4f, 4, 331);
			c = P.add(c, 0xFF2A1030, P.sat(smoke * 1.7f - 0.7f));
			return c;
		}

		@Override
		public int animate(int c, float x, float y, float t) {
			float[] o = new float[2];
			Pose pose = pose(t);
			float flickT = t <= 0 ? 0 : t;
			// heat rising through the dark
			float shimmer = P.noise(x * 0.9f, y * 0.7f + flickT * 1.1f, 333);
			c = P.add(c, 0xFF2A0A08, P.sat(shimmer - 0.55f) * 0.9f);
			// the tail, behind everything
			for (int i = 0; i < TAIL.length; i++) {
				float[] f = TAIL[i];
				float d = feather(x, y, pose.tail[i], o);
				if (d > 0.3f) continue;
				float lick = P.noise(x * 1.8f, y * 1.4f - flickT * 3, 335 + i);
				d += (lick - 0.5f) * 0.25f * o[0];
				int fire = P.ramp(P.sat(o[0] * 1.1f), 0xFFFFE080, 0xFFFFA020, 0xFFF0501A, 0xFFB01A14, 0xFF6A0C18);
				fire = P.mul(fire, 1.1f - o[1] * o[1] * 0.4f);
				// an eye of flame near the end of each feather
				float eye = P.len((o[0] - 0.62f) * f[1] / 0.8f, o[1] * f[2] * 0.75f / 0.8f);
				if (eye < 0.62f) fire = eye < 0.3f ? 0xFF8A1020 : P.mix(0xFFFFE080, 0xFFFFB030, (eye - 0.3f) / 0.32f);
				c = over(c, fire, d);
				c = outline(c, 0xFF3A0610, d, 0.05f);
			}
			// the wings: long feathers along the leading edge, coverts over their roots, then the arm
			float ax = Math.abs(x);
			if (y < -1.2f) {
				for (int pass = 0; pass < 2; pass++) {
					float[][] feathers = pass == 0 ? pose.wing : pose.coverts;
					for (float[] f : feathers) {
						float d = feather(ax, y, f, o);
						if (d > 0.3f) continue;
						int col;
						if (pass == 0) col = P.ramp(o[0], 0xFFC0200E, 0xFFE8461A, 0xFFFF8A22, 0xFFFFC84A);
						else col = P.ramp(o[0], 0xFFFF9A2A, 0xFFFFC040, 0xFFFFE68A);
						col = P.mul(col, 1.08f - o[1] * o[1] * 0.3f);
						// the shaft
						if (o[1] < 0.16f && o[0] > 0.1f && o[0] < 0.85f) col = P.mix(col, 0xFFFFF0B0, 0.4f);
						c = over(c, col, d);
						c = outline(c, pass == 0 ? 0xFF4A0808 : 0xFF8A2A08, d, 0.045f);
					}
				}
			}
			if (ax > 0.2f && ax < 3.5f && y > -8.8f && y < -2.9f) {
				float arm = 9;
				for (int k = 0; k < 8; k++) {
					float s0 = k / 8f, s1 = (k + 1) / 8f;
					arm = Math.min(arm, taper(ax, y, edgeX(s0), edgeY(s0), edgeX(s1), edgeY(s1), 0.42f - s0 * 0.25f, 0.42f - s1 * 0.25f));
				}
				c = over(c, P.mix(0xFFFFE890, 0xFFFFB040, P.sat(-arm * 3)), arm);
				c = outline(c, 0xFF7A2006, arm, 0.04f);
			}
			// crest, body and head
			if (x > -1.9f && x < 0.9f && y > -8.9f && y < -5.3f) {
				float cd = crest(x, y, t);
				if (cd < 0.2f) {
					c = over(c, P.mix(0xFFFFE070, 0xFFF0501A, P.sat((-y - 6.0f) / 2.4f)), cd);
					c = outline(c, 0xFF6A1206, cd, 0.04f);
				}
			}
			if (ax < 1.5f && y > -6.5f && y < 1.3f) {
				float bd = body(x, y);
				if (bd < 0.25f) {
					int plume = P.ramp(P.sat(ax / 1.1f * 0.7f + (y + 3) * 0.16f + 0.1f), 0xFFFFE89A, 0xFFFFB846, 0xFFF07A22, 0xFFD04A16);
					// soft rows of breast feathers
					float row = (y + 4) * 2.4f;
					float rf = row - (float) Math.floor(row);
					if (y > -3.8f && y < 0.2f) plume = P.mul(plume, 0.93f + 0.07f * rf);
					c = over(c, plume, bd);
					c = outline(c, 0xFF7A2006, bd, 0.05f);
				}
			}
			if (x > 0.8f && x < 2 && y > -6 && y < -5.2f && beak(x, y)) c = P.mix(0xFFFFF2C8, 0xFFB07A18, P.sat((x - 0.85f) * 1.1f));
			float eye = P.len(x - 0.52f, y + 5.72f);
			if (eye < 0.2f) c = eye < 0.11f ? 0xFF2A0402 : 0xFFFFFFFF;
			float e = embers(x, y, t);
			if (e > 0) c = P.mix(c, 0xFFFFC860, e);
			return c;
		}

		@Override
		public int glow(float x, float y, float t) {
			float[] o = new float[2];
			Pose pose = pose(t);
			float flickT = t <= 0 ? 0 : t;
			float flick = 0.75f + 0.25f * P.noise(x * 1.5f, y * 1.5f - flickT * 3, 341);
			float a = 0;
			float ax = Math.abs(x);
			if (ax < 1.5f && y > -6.5f && y < 1.3f && body(x, y) < 0) a = 0.18f;
			if (x > -1.9f && x < 0.9f && y > -8.9f && y < -5.3f && crest(x, y, t) < 0) a = Math.max(a, 0.5f * flick);
			for (float[] f : pose.tail) {
				float d = feather(x, y, f, o);
				if (d < 0) a = Math.max(a, (1 - o[1]) * (1 - o[0]) * 0.55f * flick);
			}
			if (y < -1.2f) {
				for (float[] f : pose.wing) {
					float d = feather(ax, y, f, o);
					if (d < 0 && o[0] > 0.6f) a = Math.max(a, (o[0] - 0.6f) * 1.1f * flick);
				}
			}
			int col = 0xFFFFB040;
			float e = embers(x, y, t);
			if (e > a) {
				a = e;
				col = 0xFFFFE090;
			}
			return P.alpha(col, Math.round(a * 200));
		}

		@Override
		public boolean glows() {
			return true;
		}
	}

	// ------------------------------------------------------------------ Lotus

	/** A lotus open on still water at dusk, lily pads about it, ripples spreading and fireflies drifting. */
	static final class Lotus extends Face {
		static final float HORIZON = 1.9f, BX = 0, BY = 3.0f;
		/** Petals, back to front: angle from straight up, length, half width, shade. */
		private static final float[][] PETALS = {
			{0, 4.0f, 1.0f, 0.82f}, {-0.42f, 3.9f, 0.95f, 0.86f}, {0.42f, 3.9f, 0.95f, 0.86f},
			{-0.95f, 3.4f, 0.9f, 0.9f}, {0.95f, 3.4f, 0.9f, 0.9f},
			{-1.45f, 2.6f, 0.75f, 0.94f}, {1.45f, 2.6f, 0.75f, 0.94f},
			{-0.62f, 3.1f, 0.95f, 1.0f}, {0.62f, 3.1f, 0.95f, 1.0f}, {0, 2.7f, 0.95f, 1.04f},
		};

		/** The flower's colour at this point, or 0 where it isn't. */
		static int flower(float x, float y) {
			// drawn a fifth bigger than its petal table
			x = BX + (x - BX) / 1.2f;
			y = BY + (y - BY) / 1.2f;
			int c = 0;
			for (float[] p : PETALS) {
				float sa = (float) Math.sin(p[0]), ca = (float) Math.cos(p[0]);
				float dx = x - BX, dy = y - BY;
				// along the petal (up and out) and across it
				float u = dx * sa - dy * ca, v = dx * ca + dy * sa;
				float l = p[1];
				if (u < -0.2f || u > l + 0.2f) continue;
				float s = P.sat(u / l);
				float wv = p[2] * (float) Math.pow(Math.sin(Math.PI * Math.pow(s, 0.75)), 0.8);
				float d = Math.max(Math.abs(v) - wv, Math.max(-u, u - l)) * 1.6f;
				if (d > 0.2f) continue;
				int pc = P.ramp(s, 0xFFE898B4, 0xFFFCDCE6, 0xFFF8A6C2, 0xFFE25A8A);
				// a soft crease down the middle and veins
				float across = Math.abs(v) / Math.max(0.05f, wv);
				pc = P.mul(pc, p[3] * (1.04f - across * across * 0.16f));
				if (across < 0.1f && s > 0.15f) pc = P.mul(pc, 0.95f);
				int under = c == 0 ? 0xFF000000 : c;
				int mixed = P.mix(under, pc, P.sat(0.5f - d * 5));
				mixed = P.mix(mixed, 0xFFA83A66, P.sat(0.5f - (Math.abs(d) - 0.04f) * 5) * 0.85f);
				c = (c == 0 && d > 0) ? P.alpha(pc, Math.round(P.sat(0.5f - d * 5) * 255)) : mixed | 0xFF000000;
			}
			// golden stamens peeking over the front petals
			float st = P.len((x - BX) / 1.1f, (y - (BY - 2.1f)) / 0.38f);
			if (st < 1 && y < BY - 1.95f) c = P.mix(0xFFFFE070, 0xFFE0A020, st);
			return c;
		}

		static float pad(float x, float y, float cx, float cy, float rx, float ry, float notch) {
			float d = (P.len((x - cx) / rx, (y - cy) / ry) - 1) * Math.min(rx, ry) * 1.3f;
			float a = (float) Math.atan2((y - cy) / ry, (x - cx) / rx);
			if (Math.abs(ShieldFaces.angle(a, notch)) < 0.22f) d = Math.max(d, 0.15f);
			return d;
		}

		private static final float[][] PADS = {{-2.9f, 4.9f, 1.9f, 0.55f, 0.9f}, {3.1f, 7.0f, 1.7f, 0.5f, 2.6f}, {2.7f, 3.35f, 1.0f, 0.28f, 2.0f},
			{-2.2f, 8.4f, 1.3f, 0.4f, -0.7f}};

		@Override
		public int color(float x, float y) {
			int c;
			if (y < HORIZON) {
				c = P.ramp((y + 10) / (HORIZON + 10), 0xFF235E6C, 0xFF4F8E94, 0xFF9CC4BC, 0xFFF0D6CC, 0xFFFCE2D2);
				// soft hills far off in the mist
				float hill = y - (0.2f + 0.7f * (float) Math.sin(x * 0.55f + 1.4f) + 0.3f * (float) Math.sin(x * 1.4f));
				c = over(c, P.mix(0xFFA8C6C0, 0xFFC8D8CC, P.sat(-hill)), -hill * 2);
				// a pale moon
				c = over(c, 0xFFFFF8EE, P.len(x - 2.6f, y + 6.2f) - 0.8f);
				c = P.mix(c, 0xFFFFFFFF, SkyFaces.dots(x, y, 0.8f, 0.3f, 357) * P.sat((-y - 2) / 5) * 0.7f);
			} else {
				float depth = (y - HORIZON) / (10 - HORIZON);
				c = P.ramp(depth, 0xFFB8D4CC, 0xFF5AA4A4, 0xFF2E7A82, 0xFF184E5A);
				// the sky's glow mirrored near the horizon
				c = P.add(c, 0xFF302018, P.sat(1 - depth * 4) * 0.6f);
			}
			for (float[] p : PADS) {
				float d = pad(x, y, p[0], p[1], p[2], p[3], p[4]);
				if (d < 0.25f) {
					float lx = (x - p[0]) / p[2], ly = (y - p[1]) / p[3];
					int g = P.mix(0xFF5AA86A, 0xFF2E6E4A, P.sat(ly * 0.5f + 0.5f + lx * 0.2f));
					// veins from the middle
					float va = (float) Math.atan2(ly, lx);
					if (Math.abs((float) Math.sin(va * 5)) < 0.12f) g = P.mul(g, 1.12f);
					c = over(c, g, d);
					c = outline(c, 0xFF1E4A34, d, 0.04f);
				}
			}
			return c;
		}

		@Override
		public int animate(int c, float x, float y, float t) {
			// ripples on the water and rings spreading from the flower's stem
			if (y > HORIZON) {
				float depth = (y - HORIZON) / (10 - HORIZON);
				float lines = (float) Math.sin(y * (9 - depth * 5) - t * 1.2f + (float) Math.sin(x * 0.8f + t * 0.5f) * 1.2f);
				if (lines > 0.8f && open(x, y)) c = P.add(c, 0xFF406060, (lines - 0.8f) * 2 * (1 - depth * 0.5f));
				for (int i = 0; i < 2; i++) {
					float rr = wrap(t * 0.55f + i * 1.6f, 3.2f) + 0.9f;
					float ring = Math.abs(P.len((x - BX) / 1.0f, (y - BY - 0.1f) / 0.3f) - rr);
					if (ring < 0.25f && open(x, y)) c = P.add(c, 0xFF50706C, (1 - ring / 0.25f) * (1 - (rr - 0.9f) / 3.2f) * 0.5f);
				}
				// the flower mirrored in the water, broken by the ripples
				float my = 2 * BY + 0.15f - y;
				if (my < BY && my > BY - 5.2f) {
					float rx = x + 0.12f * (float) Math.sin(y * 7 - t * 2);
					int f = flowerAt(rx, my);
					if ((f >>> 24) > 0 && open(x, y)) c = P.mix(c, f | 0xFF000000, (f >>> 24) / 255f * 0.45f);
				}
			}
			int f = flowerAt(x, y);
			if ((f >>> 24) > 0) c = P.mix(c, f | 0xFF000000, (f >>> 24) / 255f);
			// fireflies
			float fl = fireflies(x, y, t);
			if (fl > 0) c = P.mix(c, 0xFFFFF4A8, fl);
			return c;
		}

		/** The flower and the open water (no lily pad) worked out once for every pixel of the face: they never move. */
		private volatile int[] flowers;
		private volatile boolean[] water;

		private void cache() {
			int w = ShieldTexture.ART_W, h = ShieldTexture.ART_H;
			int[] fl = new int[w * h];
			boolean[] wa = new boolean[w * h];
			for (int j = 0; j < h; j++) {
				for (int i = 0; i < w; i++) {
					float x = -5 + (i + 0.5f) / ShieldTexture.SCALE, y = -10 + (j + 0.5f) / ShieldTexture.SCALE;
					fl[j * w + i] = flower(x, y);
					wa[j * w + i] = padAt(x, y) > 0;
				}
			}
			water = wa;
			flowers = fl;
		}

		/** The flower's colour at the pixel nearest (x, y), or 0 where it isn't. */
		int flowerAt(float x, float y) {
			if (flowers == null) cache();
			return flowers[SkyFaces.cell(x, y)];
		}

		/** True on open water, off the lily pads. */
		boolean open(float x, float y) {
			if (flowers == null) cache();
			return water[SkyFaces.cell(x, y)];
		}

		static float padAt(float x, float y) {
			float d = 9;
			for (float[] p : PADS) d = Math.min(d, pad(x, y, p[0], p[1], p[2], p[3], p[4]));
			return d;
		}

		static float fireflies(float x, float y, float t) {
			float best = 0;
			for (int i = 0; i < 7; i++) {
				float fx = -3.8f + 7.6f * P.hash(i, 1, 351) + 0.8f * (float) Math.sin(t * (0.4f + 0.3f * P.hash(i, 2, 351)) + i * 2);
				float fy = -4.5f + 7.5f * P.hash(i, 3, 351) + 0.6f * (float) Math.cos(t * (0.35f + 0.3f * P.hash(i, 4, 351)) + i);
				float blink = 0.5f + 0.5f * (float) Math.sin(t * (1.2f + P.hash(i, 5, 351)) + i * 1.7f);
				best = Math.max(best, spot(x - fx, y - fy, 0.32f) * (0.4f + 0.6f * blink));
			}
			return best;
		}

		@Override
		public int glow(float x, float y, float t) {
			float fl = fireflies(x, y, t);
			int f = flowerAt(x, y);
			float petal = (f >>> 24) > 128 ? 0.1f + 0.06f * (float) Math.sin(t * 1.1f) : 0;
			if (fl * 0.9f > petal) return P.alpha(0xFFFFF0A0, Math.round(fl * 0.9f * 230));
			return P.alpha(0xFFFFD8E8, Math.round(petal * 230));
		}

		@Override
		public boolean glows() {
			return true;
		}
	}

	// ------------------------------------------------------------------ Red Cloud

	/** Black cloth with red curling clouds outlined in white, drifting slowly; a sheen moves over the cloth. */
	static final class RedCloud extends Face {
		/** Per cloud: x, y, scale, mirrored (1 or -1), drift phase. */
		private static final float[][] CLOUDS = {{0.15f, -0.4f, 1.75f, 1, 0}, {-1.2f, -6.7f, 1.2f, -1, 2.1f}, {1.2f, 6.3f, 1.3f, -1, 4.2f}};

		/** Distance to a cloud in its own units (negative inside), and in out[0] the distance to its white curl. */
		static float cloud(float x, float y, float[] out) {
			float d = P.len(x, y) - 1.0f;
			d = Math.min(d, P.len(x + 1.15f, y - 0.32f) - 0.68f);
			d = Math.min(d, P.len(x - 1.12f, y - 0.22f) - 0.74f);
			d = Math.min(d, P.len(x - 0.42f, y + 0.72f) - 0.55f);
			// a long wisp trailing from the left lobe
			d = Math.min(d, taper(x, y, -1.4f, 0.55f, -3.0f, 0.95f, 0.42f, 0.08f));
			d = Math.max(d, y - 0.85f);
			// the curl: a spiral turning in from the main lobe's edge
			float a = (float) Math.atan2(y + 0.05f, x - 0.05f);
			float r = P.len(x - 0.05f, y + 0.05f);
			float turns = (a + (float) Math.PI) / (float) (Math.PI * 2);
			float best = 9;
			for (int k = 0; k < 2; k++) {
				float sr = 0.16f + 0.48f * (turns + k);
				if (sr > 0.78f) continue;
				best = Math.min(best, Math.abs(r - sr));
			}
			out[0] = best - 0.085f;
			return d;
		}

		@Override
		public int color(float x, float y) {
			// heavy black cloth: a coarse weave and long soft folds
			float weave = ((int) Math.floor(x * 8) + (int) Math.floor(y * 8) & 1) == 0 ? 1.06f : 0.94f;
			float fold = 0.8f + 0.35f * (float) Math.sin(x * 1.1f + (float) Math.sin(y * 0.3f) * 1.5f);
			int c = P.mul(0xFF17161C, weave * fold);
			// a red seam just inside the rim
			float seam = Math.abs(P.box(x, y, 4.3f, 9.3f)) - 0.07f;
			c = over(c, 0xFF7A0C12, seam);
			return c;
		}

		@Override
		public int animate(int c, float x, float y, float t) {
			float[] o = new float[1];
			for (float[] cl : CLOUDS) {
				float bob = t <= 0 ? 0 : 0.3f * (float) Math.sin(t * 0.45f + cl[4]);
				float lx = (x - cl[0] - bob) / cl[2] * cl[3], ly = (y - cl[1] - bob * 0.25f) / cl[2];
				if (Math.abs(lx) > 3.4f || Math.abs(ly) > 1.7f) continue;
				float d = cloud(lx, ly, o) * cl[2];
				float line = o[0] * cl[2];
				if (d < 0.35f) {
					int red = P.mix(0xFFE0262C, 0xFF9A0E16, P.sat(ly * 0.55f + 0.45f));
					red = P.add(red, 0xFF401010, P.sat(-ly - 0.3f) * 0.6f);
					// the white outline
					c = over(c, 0xFFF6F0E8, d - 0.2f);
					c = over(c, red, d + 0.02f);
					if (d < 0) c = over(c, 0xFFF6F0E8, line);
				}
			}
			// a soft sheen moving over the cloth
			float s = ShieldFaces.sweep(x, y, t <= 0 ? 2.5f : t, 7, 2.6f);
			return s > 0 ? P.add(c, 0xFF302830, s * 0.3f) : c;
		}

		@Override
		public boolean glows() {
			return false;
		}
	}

	// ------------------------------------------------------------------ Dharma Wheel

	/**
	 * An ornate golden wheel of eight spokes with handles round its rim, glowing softly on a deep field of rays. It
	 * turns one spoke at a time, with a flash of light each turn.
	 */
	static final class DharmaWheel extends Face {
		static final float CY = -0.4f;
		static final float RIM = 3.2f, RIM_W = 0.36f, HUB = 1.05f;
		static final float STEP = 4.0f, TURNING = 0.8f;

		/** How far the wheel has turned at time t (in spokes), resting between turns. */
		static float turn(float t) {
			if (t <= 0) return 0;
			float n = (float) Math.floor(t / STEP);
			float f = P.sat((t - n * STEP) / TURNING);
			// ease in, overshoot a touch and settle
			float e = f < 1 ? 1 - (float) Math.pow(1 - f, 3) * (float) Math.cos(f * 4.2f) : 1;
			return n + e;
		}

		/** The flash of a turn, 0 to 1. */
		static float flash(float t) {
			if (t <= 0) return 0;
			float f = (t % STEP) / TURNING;
			return f < 1 ? (float) Math.sin(Math.PI * f) : 0;
		}

		/** Distance to the gold of the wheel (negative inside), turned by a radians. */
		static float wheel(float x, float y, float a) {
			float dy = y - CY;
			float r = P.len(x, dy);
			float ang = (float) Math.atan2(dy, x) - a;
			// fold into one spoke's slice
			float seg = (float) (Math.PI / 4);
			float k = ang / seg - (float) Math.floor(ang / seg) - 0.5f;
			float local = k * seg;
			float sx = r * (float) Math.cos(local), sy = r * (float) Math.sin(local);
			float d = Math.abs(r - RIM) - RIM_W;
			d = Math.min(d, Math.abs(r - (HUB - 0.12f)) - 0.17f);
			d = Math.min(d, P.len(x, dy) - 0.42f);
			// spokes with a diamond bulge halfway
			if (sx > HUB - 0.2f && sx < RIM) {
				float bulge = P.sat(1 - Math.abs(sx - 2.05f) / 0.55f);
				d = Math.min(d, Math.abs(sy) - (0.16f + 0.26f * bulge));
			}
			// handles beyond the rim ending in round knobs
			d = Math.min(d, Math.max(Math.abs(sy) - 0.12f, Math.max(RIM - sx, sx - 4.25f)));
			d = Math.min(d, P.len(sx - 4.32f, sy) - 0.28f);
			return d;
		}

		@Override
		public int color(float x, float y) {
			float dy = y - CY;
			float r = P.len(x, dy * 0.85f);
			int c = P.ramp(P.sat(r / 9), 0xFF5A1626, 0xFF3A0E22, 0xFF1E0818, 0xFF10040C);
			// rays from behind the wheel
			float a = (float) Math.atan2(dy, x);
			float ray = 0.5f + 0.5f * (float) Math.cos(a * 16);
			c = P.add(c, 0xFF40200C, ray * ray * P.sat(1 - r / 10) * 0.5f);
			// a halo
			c = P.add(c, 0xFF5A3A10, P.sat(1 - Math.abs(r - 4.9f) / 1.1f) * 0.35f);
			// a row of gold beads along the top and bottom
			for (int side = -1; side <= 1; side += 2) {
				float by = side * 8.4f;
				float bx = x - Math.round(x) * 1.0f;
				float bd = P.len(bx, y - by) - 0.26f;
				if (Math.abs(x) < 4) c = over(c, gold(0.7f - (y - by) * 1.5f), bd);
				float line = Math.abs(y - (by - side * 0.55f)) - 0.05f;
				if (Math.abs(x) < 4.1f) c = over(c, gold(0.55f), line);
			}
			return c;
		}

		@Override
		public int animate(int c, float x, float y, float t) {
			float dy = y - CY;
			if (P.len(x, dy) > 4.8f) return c;
			float a = turn(t) * (float) (Math.PI / 4);
			float d = wheel(x, y, a);
			if (d < 0.3f) {
				// bevel: light from the top left on the slopes near the edge, flat and bright on top
				float e = 0.03f;
				float nx = wheel(x + e, y, a) - wheel(x - e, y, a), ny = wheel(x, y + e, a) - wheel(x, y - e, a);
				float nl = Math.max(1e-4f, P.len(nx, ny));
				float slope = P.sat(1 + d / 0.16f);
				float lit = 0.62f + slope * (-(nx - ny) / nl) * 0.0f + slope * ((nx + ny) / nl) * -0.3f;
				lit += 0.15f * (float) Math.cos((float) Math.atan2(dy, x) * 2 - a * 2 + 0.8f);
				lit += flash(t) * 0.2f;
				int g = gold(lit);
				// a groove round the middle of the rim
				if (Math.abs(P.len(x, dy) - RIM) < 0.08f) g = P.mul(g, 0.7f);
				c = over(c, g, d);
				c = outline(c, 0xFF1E0E02, d, 0.045f);
			}
			// a ruby at the hub
			float gem = P.len(x, dy) - 0.3f;
			if (gem < 0.1f) c = over(c, P.mix(0xFFFF6A5A, 0xFF9A0A1A, P.sat((x + dy) * 1.5f + 0.5f)), gem);
			return c;
		}

		@Override
		public int glow(float x, float y, float t) {
			float dy = y - CY;
			float r = P.len(x, dy);
			if (r > 5.6f) return 0;
			float a = turn(t) * (float) (Math.PI / 4);
			float d = wheel(x, y, a);
			float f = flash(t);
			float halo = P.sat(1 - Math.max(0, d) / 0.6f) * (0.22f + 0.4f * f);
			float breathe = 0.85f + 0.15f * (float) Math.sin(t * 1.3f);
			if (r < 0.3f) halo = Math.max(halo, 0.5f);
			return P.alpha(0xFFFFD060, Math.round(halo * breathe * 255));
		}

		@Override
		public boolean glows() {
			return true;
		}
	}
}
