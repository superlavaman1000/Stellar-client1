package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Model.Anchor;
import com.stellarclient.cosmetics.voxel.Voxels;
import org.joml.Matrix4f;

/**
 * Pets that sit on your left shoulder instead of floating beside you. They hang from the body, so they lean,
 * sneak and turn with you; the renderer moves them to the other shoulder when a real parrot sits there and
 * lays them on your back while you swim or glide (see {@link Model#shoulder}).
 *
 * <p>Each pet is built around the spot its feet rest on (+y up, +z forward like you) and keeps busy with a
 * loop of small moves {@link #LOOP} ticks long, the length the launcher records, so it plays there the same.
 */
public final class ShoulderPets {
	/** Where the feet rest: on top of the left arm, out past the side of the head (pixels, body anchor). */
	static final float PX = 6.9f, PY = 0.25f, PZ = 0f;
	/** One loop of idle moves, in ticks. */
	static final float LOOP = 240;

	private ShoulderPets() {
	}

	// ---- motion helpers ----

	static float rad(double degrees) {
		return (float) Math.toRadians(degrees);
	}

	/** Time within the loop, 0 to LOOP. */
	static float loop(float t) {
		return ((t % LOOP) + LOOP) % LOOP;
	}

	/**
	 * Poses held in turn through the loop. Each key is {tick, ease, values...}: its values are reached
	 * ease ticks after its tick (smoothly) and held until the next key; the first key is at tick 0.
	 */
	static float key(float[][] keys, float t, int value) {
		float tt = loop(t);
		int i = 0;
		for (int k = 0; k < keys.length; k++) if (keys[k][0] <= tt) i = k;
		float[] prev = keys[(i + keys.length - 1) % keys.length];
		float p = Math.min(1, (tt - keys[i][0]) / Math.max(1, keys[i][1]));
		p = p * p * (3 - 2 * p);
		return prev[2 + value] + (keys[i][2 + value] - prev[2 + value]) * p;
	}

	/** How far t is through a window of the loop (0 to 1), or -1 outside it. */
	static float window(float t, float start, float length) {
		float tt = loop(t) - start;
		return tt >= 0 && tt <= length ? tt / length : -1;
	}

	/** Turns m about a pivot (pixels): yaw around y, then pitch around x, then roll around z (degrees). */
	static void turn(Matrix4f m, float px, float py, float pz, float yaw, float pitch, float roll) {
		m.translate(px, py, pz).rotateY(rad(yaw)).rotateX(rad(pitch)).rotateZ(rad(roll)).translate(-px, -py, -pz);
	}

	static double sq(double d) {
		return d * d;
	}

	/** A rounded box (superellipsoid): p = 2 is an ellipsoid, higher is boxier. Paint 0 leaves a gap. */
	static void blob(Voxels v, double cx, double cy, double cz, double rx, double ry, double rz, double p, Voxels.Paint paint) {
		for (int x = (int) Math.floor(cx - rx); x <= (int) Math.ceil(cx + rx); x++)
			for (int y = (int) Math.floor(cy - ry); y <= (int) Math.ceil(cy + ry); y++)
				for (int z = (int) Math.floor(cz - rz); z <= (int) Math.ceil(cz + rz); z++) {
					double d = Math.pow(Math.abs(x - cx) / rx, p) + Math.pow(Math.abs(y - cy) / ry, p) + Math.pow(Math.abs(z - cz) / rz, p);
					if (d > 1) continue;
					int c = paint.at(x, y, z);
					if (c != 0) v.set(x, y, z, c);
				}
	}

	/** The outermost voxel on one side (+x for side 1, -x for side -1) at y, z, or null if the row is empty. */
	static Integer side(Voxels v, int side, int y, int z) {
		for (int i = 0; i <= 40; i++) {
			int x = side > 0 ? 20 - i : -21 + i;
			if (v.has(x, y, z)) return x;
		}
		return null;
	}

	// ---- the parrot ----

	/** Head poses, {tick, ease, yaw, tilt, pitch}: quick, bird-like turns, then a held look. */
	private static final float[][] PARROT_HEAD = {
		{0, 6, 0, 0, 0},
		{18, 5, 30, 0, -6},
		{38, 4, 30, 24, -6},
		{58, 5, 2, 0, 0},
		{74, 5, -34, -6, 4},
		{100, 4, -22, -26, 0},
		{122, 5, 6, 0, 0},
		{176, 5, 42, 14, -10},
		{198, 4, 10, -16, 2},
		{220, 6, 0, 0, 0},
	};
	/** Wing flutters, {start, length}. */
	private static final float[][] PARROT_FLUTTER = {{86, 16}, {200, 18}};

	/** How far the wings are lifted by a flutter (degrees), 0 between them. */
	static float flutter(float t) {
		for (float[] f : PARROT_FLUTTER) {
			float u = window(t, f[0], f[1]);
			if (u >= 0) return (float) (Math.sin(Math.PI * u) * (40 + 26 * Math.sin(u * Math.PI * 8)));
		}
		return 0;
	}

	/** The little head-bobbing dance between ticks 128 and 168: 0 to 1 in time with the beat. */
	static float dance(float t) {
		float u = window(t, 128, 40);
		if (u < 0) return 0;
		return (float) (Math.sin(Math.PI * u) * Math.max(0, Math.sin(u * Math.PI * 10)));
	}

	/** Every parrot part moves with this first: a slow sway on its perch, a dip to the dance, a lean into a run. */
	static void parrotBody(Matrix4f m, float t, float move) {
		m.rotateX(rad(9 * move)).rotateZ(rad(Math.sin(t * Math.PI * 2 / 120) * 1.6)).translate(0, -0.3f * dance(t), 0);
	}

	/** A rainbow parrot: blue head, red and gold chest, green wings with red undersides and a long tail. */
	public static Model parrot() {
		int green = 0xFF2FA845, bright = 0xFF49C657, blueHead = 0xFF3B4FD9, violet = 0xFF6248D2, red = 0xFFE83A2B, gold = 0xFFFFB02C;
		int lime = 0xFFB4DC3A, belly = 0xFF3343B0, teal = 0xFF1F6E8C, beak = 0xFFF2592C, toe = 0xFF8D8496;

		// Body: a pear shape, the chest a little forward.
		Voxels body = new Voxels();
		Voxels.Paint plumage = (x, y, z) -> {
			float n = hash(x, y, z, 1);
			boolean front = z >= 0 && sq((x + 0.5) / 2.7) + sq((y - 6.6) / 4.2) <= 1;
			if (y >= 9) return shade(lime, 0.92f + n * 0.12f); // the collar
			if (front && y >= 5) {
				// Barred red-to-gold chest.
				float k = Math.floorMod(y, 2) == 0 && hash(x, y, 0, 2) > 0.4f ? 0.86f : 1f;
				return shade(mix(gold, red, (y - 5) / 4f), k * (0.95f + n * 0.08f));
			}
			if (front) return shade(belly, 0.92f + n * 0.12f);
			if (y <= 3 && Math.abs(x + 0.5) >= 1.5) return shade(mix(green, lime, 0.4f), 0.92f + n * 0.12f); // thighs
			// Back: green with scalloped feather rows.
			float row = Math.floorMod(y + (Math.floorMod(x, 4) < 2 ? 0 : 1), 3) == 0 ? 0.88f : 1f;
			return shade(green, row * (0.94f + n * 0.1f));
		};
		body.ellipsoid(-0.5, 4.8, -0.7, 3.0, 3.9, 3.0, plumage);
		body.ellipsoid(-0.5, 7.9, 0.0, 2.7, 2.9, 2.8, plumage);
		// Legs and feet: two toes forward, two back, gripping the shoulder.
		for (int fx : new int[] {-3, 1}) {
			body.box(fx, 1, -1, fx + 1, 1, 0, toe);
			for (int dx = 0; dx <= 1; dx++) {
				int x = fx + dx;
				body.box(x, 0, -1, x, 0, 1, toe);
				body.set(x, 0, 2, shade(toe, 0.55f));
				body.set(x, 0, -2, shade(toe, 0.55f));
			}
		}

		// Head: round, deep blue fading to violet on the crown, with a hooked orange beak.
		Voxels head = new Voxels();
		head.ellipsoid(-0.5, 12.3, 0.6, 3.1, 2.9, 3.0, (x, y, z) -> {
			float n = hash(x, y, z, 3);
			int c = mix(blueHead, violet, (y - 11) / 4f);
			if (y <= 10 && z < 1) c = lime; // the collar carries on round the nape
			return shade(c, n > 0.84f ? 1.16f : 0.93f + n * 0.08f);
		});
		head.sweep(t -> new double[] {-0.5, 12.2 - 2.6 * t * t, 3.4 + 2.1 * t - 0.6 * t * t}, t -> 1.05 * (1 - t) + 0.35, 30,
			(t, x, y, z) -> shade(mix(beak, 0xFFB8361C, (float) t), y >= 12 ? 1.08f : 0.96f));
		head.ellipsoid(-0.5, 10.8, 3.4, 1.0, 0.65, 0.9, (x, y, z) -> 0xFFB9401F);
		// Eyes on the sides: black, a red-orange ring and a glint.
		for (int s = -1; s <= 1; s += 2) {
			double ex = -0.5 + s * 2.6, ey = 12.9, ez = 1.9;
			int ss = s;
			head.recolor((x, y, z, c) -> (x + 0.5) * ss >= 1.4 && Math.sqrt(sq(x - ex) + sq(y - ey) + sq(z - ez)) <= 1.75, (x, y, z) -> {
				double d = Math.sqrt(sq(y - ey) + sq(z - ez));
				if (d <= 1.0) return y == 13 && z == 2 ? 0xFFFFFFFF : 0xFF0E0B16;
				return shade(violet, 0.72f);
			});
		}

		// Wings, folded against the sides. Each hugs the body's curve, so there's no gap.
		Voxels[] wings = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels w = new Voxels();
			double ay = 9.6, az = 0.8, by = 1.4, bz = -5.2;
			double len = Math.hypot(by - ay, bz - az);
			for (int y = 0; y <= 11; y++) {
				Integer last = null;
				for (int z = 3; z >= -7; z--) {
					Integer edge = side(body, s, y, z);
					if (edge != null) last = edge;
					if (last == null) continue;
					double t = ((y - ay) * (by - ay) + (z - az) * (bz - az)) / (len * len);
					double d = Math.abs((y - ay) * (bz - az) - (z - az) * (by - ay)) / len;
					if (t < -0.12 || t > 1) continue;
					double half = t < 0.3 ? 1.9 + Math.max(0, t) * 1.4 : 2.32 * (1 - Math.pow((t - 0.3) / 0.7, 1.6)) + 0.3;
					if (d > half) continue;
					boolean thick = d <= half - 0.9 && t > 0;
					int top;
					if (t < 0.36) {
						top = shade(Math.floorMod(y + z, 3) == 0 ? green : bright, 0.94f + hash(y, z, s, 4) * 0.1f);
					} else {
						// Flight feathers: green into deep blue at the tips, with a line between each.
						float k = Math.floorMod((int) Math.floor(z - y * 0.55), 3) == 0 ? 0.82f : 1f;
						top = shade(mix(green, teal, (float) Math.pow((t - 0.36) / 0.64, 1.3)), k * (0.95f + hash(y, z, s, 5) * 0.08f));
					}
					w.set(last + s, y, z, thick ? shade(top, 0.78f) : top);
					if (thick) w.set(last + 2 * s, y, z, top);
				}
			}
			wings[i] = w;
		}

		// Tail: long, pointed feathers, green above and gold beneath, hanging down behind the shoulder.
		Voxels tail = new Voxels();
		double ty0 = 3.0, tz0 = -2.4, ty1 = -6.0, tz1 = -8.2;
		double tl = Math.hypot(ty1 - ty0, tz1 - tz0);
		for (int x = -4; x <= 3; x++)
			for (int y = -8; y <= 5; y++)
				for (int z = -11; z <= 0; z++) {
					double t = ((y - ty0) * (ty1 - ty0) + (z - tz0) * (tz1 - tz0)) / (tl * tl);
					if (t < 0 || t > 1) continue;
					double n = ((y - ty0) * (tz1 - tz0) - (z - tz0) * (ty1 - ty0)) / tl; // + is the underside
					double half = 1.9 * Math.pow(1 - t, 0.8) + 0.45 - (Math.abs(x + 0.5) > 0.6 ? 0.25 : 0);
					if (Math.abs(x + 0.5) > half || Math.abs(n) > 0.75) continue;
					int top = mix(green, lime, (float) Math.max(0, (t - 0.55) / 0.45));
					float k = Math.abs(x + 0.5) < 0.6 ? 1.06f : 0.92f; // the middle feathers stand out
					tail.set(x, y, z, shade(n > 0 ? mix(top, gold, 0.6f) : top, k * (0.95f + hash(x, y, z, 6) * 0.08f)));
				}

		Model m = new Model();
		m.part(body, Anchor.BODY).at(PX, PY, PZ).motion(ShoulderPets::parrotBody);
		m.part(tail, Anchor.BODY).at(PX, PY, PZ).motion((mm, t, move) -> {
			parrotBody(mm, t, move);
			float wag = 0;
			for (float[] f : PARROT_FLUTTER) {
				float u = window(t, f[0] + f[1], 12);
				if (u >= 0) wag = (float) (Math.sin(u * Math.PI * 6) * 16 * (1 - u));
			}
			float lift = flutter(t) * 0.35f + 10 * move;
			turn(mm, 0, 1.4f, -1.2f, (float) Math.sin(t * Math.PI * 2 / 80) * 5 + wag, lift, 0);
		}).riding((mm, t, ride) -> turn(mm, 0, 1.4f, -1.2f, 0, 62 * ride, 0));
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			m.part(wings[i], Anchor.BODY).at(PX, PY, PZ).motion((mm, t, move) -> {
				parrotBody(mm, t, move);
				turn(mm, s * 1.3f, 4.9f, 0.3f, 0, 0, s * (flutter(t) + 14 * move));
			}).riding((mm, t, ride) -> turn(mm, s * 1.3f, 4.9f, 0.3f, 0, 0, s * 26 * ride));
		}
		m.part(head, Anchor.BODY).at(PX, PY, PZ).motion((mm, t, move) -> {
			parrotBody(mm, t, move);
			float nod = dance(t) * 16;
			turn(mm, 0, 5.0f, 0.2f, key(PARROT_HEAD, t, 0), key(PARROT_HEAD, t, 2) + nod, key(PARROT_HEAD, t, 1));
		}).riding((mm, t, ride) -> turn(mm, 0, 5.0f, 0.2f, 0, 40 * ride, 0));
		m.shoulder(PX, PY, PZ);
		return m.icon(-32, 10);
	}

	// ---- the capybara ----

	/** Head poses, {tick, ease, pitch (nose down), yaw}: slow looks, dozing off, and catching itself. */
	private static final float[][] CAPY_HEAD = {
		{0, 20, 0, 0},
		{40, 30, 0, 10},
		{84, 30, 0, 0},
		{110, 55, 12, -2},
		{168, 6, -3, 0},
		{186, 24, 0, -14},
		{218, 20, 0, 0},
	};
	/** How open the eyes are, {tick, ease, open}: half-shut, slow blinks, nodding off, then wide awake. */
	private static final float[][] CAPY_EYES = {
		{0, 9, 0.55f},
		{36, 8, 0.08f},
		{46, 12, 0.55f},
		{110, 50, 0.08f},
		{168, 4, 1f},
		{182, 30, 0.55f},
		{222, 7, 0.08f},
		{231, 8, 0.55f},
	};

	/** Slow breaths, five a loop: -1 to 1. */
	static float breath(float t) {
		return (float) Math.sin(t * Math.PI * 2 / 48);
	}

	/** The capybara's head: its pose plus the rise of each breath. Ears and eyes ride on it. */
	static void capyHead(Matrix4f m, float t) {
		m.translate(0, 0.09f * breath(t), 0);
		turn(m, 0, 2.6f, 1.4f, key(CAPY_HEAD, t, 1), key(CAPY_HEAD, t, 0), 0);
	}

	/** A sleepy capybara lying on your shoulder, a little orange balanced on its head. */
	public static Model capybara() {
		int fur = 0xFFA66E3E, back = 0xFF8A5631, light = 0xFFC08D5C, pad = 0xFF4A3426, dark = 0xFF2A1A12;
		Voxels.Paint coat = (x, y, z) -> {
			float n = hash(x, y, z, 11);
			// Coarse fur: darker along the back, lighter underneath, with the odd darker hair.
			int c = y >= 6 ? mix(fur, back, (y - 6) / 3f) : mix(light, fur, Math.min(1, (y - 1) / 4f));
			return shade(c, (n > 0.92f ? 0.94f : 1f) * (0.95f + hash(x, y, z, 12) * 0.08f));
		};
		// Body: a round barrel lying down, haunches at the back, front paws tucked under the chin.
		Voxels body = new Voxels();
		body.ellipsoid(-0.5, 4.0, -2.0, 3.7, 3.6, 5.4, coat);
		for (int s = -1; s <= 1; s += 2) {
			body.ellipsoid(-0.5 + s * 2.6, 2.8, -4.8, 1.4, 2.2, 2.4, coat);
			body.ellipsoid(-0.5 + s * 1.5, 1.3, 3.9, 0.9, 0.8, 1.3, (x, y, z) -> shade(0xFF7A4C2E, 0.92f + hash(x, y, z, 13) * 0.1f));
		}

		// Head: long, blunt and boxy, with a flat top sloping down to a deep square muzzle.
		Voxels head = new Voxels();
		for (int z = 1; z <= 10; z++) {
			double u = (z - 1) / 9.0;
			double hw = 2.9 - 0.45 * u * u, top = 9.0 - 0.9 * u, bottom = 3.4 + 0.5 * u;
			double cap = z == 10 ? 0.8 : z == 9 ? 0.94 : 1;
			double cy = (top + bottom) / 2, hh = (top - bottom) / 2 * cap;
			for (int x = -5; x <= 4; x++)
				for (int y = 2; y <= 10; y++) {
					double d = Math.pow(Math.abs(x + 0.5) / (hw * cap), 3) + Math.pow(Math.abs(y - cy) / hh, 3);
					if (d <= 1) head.set(x, y, z, coat.at(x, y, z));
				}
		}
		// The nose pad across the top of the muzzle, two nostrils, and a little mouth.
		head.recolor((x, y, z, c) -> z >= 9 && y >= 7 && Math.abs(x + 0.5) <= 2, (x, y, z) -> shade(pad, 0.94f + hash(x, y, z, 15) * 0.08f));
		Hats.frontPaint(head, -2, 7, dark);
		Hats.frontPaint(head, 1, 7, dark);
		Hats.frontPaint(head, -1, 6, 0xFF5A3A28);
		Hats.frontPaint(head, 0, 6, 0xFF5A3A28);
		for (int x = -2; x <= 1; x++) Hats.frontPaint(head, x, 4, 0xFF6E4630);
		// A little orange with a leaf, balanced on top.
		head.sphere(-0.5, 9.9, 5.0, 1.5, (x, y, z) -> shade(Math.floorMod(x + y + z, 3) == 0 ? 0xFFF08A1E : 0xFFF89C30, 0.95f + hash(x, y, z, 16) * 0.08f));
		head.set(-1, 12, 5, 0xFF5B3A1E);
		head.set(0, 12, 5, 0xFF3E9A3A);
		head.set(0, 12, 6, 0xFF4CB04A);

		// Eyes: small and high on the head, cut out of it so they can close into their sockets.
		Voxels[] eyes = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels e = new Voxels();
			for (int y = 6; y <= 7; y++)
				for (int z = 5; z <= 6; z++) {
					Integer x = side(head, s, y, z);
					if (x == null) continue;
					head.clear(x, y, z);
					head.set(x - s, y, z, shade(fur, 0.6f));
					e.set(x, y, z, y == 7 && z == 6 ? 0xFF4A3A32 : 0xFF140D0A);
				}
			eyes[i] = e;
		}

		// Ears: small and round, darker inside.
		Voxels[] ears = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels e = new Voxels();
			e.ellipsoid(-0.5 + s * 2.3, 9.2, 2.4, 0.85, 0.95, 0.6, (x, y, z) -> z >= 3 ? 0xFF5A3524 : shade(back, 0.9f + hash(x, y, z, 17) * 0.1f));
			ears[i] = e;
		}

		Model m = new Model();
		float pz = -0.5f;
		m.part(body, Anchor.BODY).at(PX, PY, pz).motion((mm, t, move) -> {
			float b = breath(t);
			mm.scale(1 + 0.012f * b, 1 + 0.035f * b, 1);
		});
		m.part(head, Anchor.BODY).at(PX, PY, pz).motion((mm, t, move) -> capyHead(mm, t));
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			m.part(eyes[i], Anchor.BODY).at(PX, PY, pz).motion((mm, t, move) -> {
				capyHead(mm, t);
				float open = key(CAPY_EYES, t, 0);
				mm.translate(0, 3.0f, 0).scale(1, Math.max(0.02f, open), 1).translate(0, -3.0f, 0);
			});
			float[] twitches = s > 0 ? new float[] {28, 130, 204} : new float[] {72, 158};
			m.part(ears[i], Anchor.BODY).at(PX, PY, pz).motion((mm, t, move) -> {
				capyHead(mm, t);
				float flick = 0;
				for (float start : twitches) {
					float u = window(t, start, 9);
					if (u >= 0) flick = (float) (Math.sin(u * Math.PI * 2) * 28 * (1 - u * 0.5));
				}
				turn(mm, s * 1.1f, 4.3f, 1.45f, 0, 0, s * flick);
			});
		}
		m.shoulder(PX, PY, pz);
		return m.icon(-40, 14);
	}
}
