package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.models.PetKit.C;
import static com.stellarclient.cosmetics.models.PetKit.blink;
import static com.stellarclient.cosmetics.models.PetKit.coat;
import static com.stellarclient.cosmetics.models.PetKit.front;
import static com.stellarclient.cosmetics.models.PetKit.frontZ;
import static com.stellarclient.cosmetics.models.PetKit.lid;
import static com.stellarclient.cosmetics.models.PetKit.pivot;
import static com.stellarclient.cosmetics.models.PetKit.sq;
import static com.stellarclient.cosmetics.models.PetKit.squash;
import static com.stellarclient.cosmetics.models.PetKit.wave;
import static com.stellarclient.cosmetics.models.ShoulderPets.key;
import static com.stellarclient.cosmetics.models.ShoulderPets.window;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Model.Anchor;
import com.stellarclient.cosmetics.voxel.Voxels;

/**
 * Pets that ride on top of your head, worn in the hat slot. Each is built on the crown (voxel y = 16 up, the
 * head spanning -8..7 across and front to back) facing forward (+z), and turns and nods with your head.
 */
public final class HeadPets {
	private HeadPets() {
	}

	/** Two-voxel-tall eyes on the front of a head at these columns, with a glint, and the lids that shut over them. */
	static Voxels eyes(Voxels head, int left, int right, int y, int ink, int lidColor) {
		Voxels lids = new Voxels();
		for (int ex : new int[] {left, right}) {
			Integer z = frontZ(head, ex, y);
			Integer z2 = frontZ(head, ex, y - 1);
			if (z == null || z2 == null) continue;
			head.set(ex, y, z, ink);
			head.set(ex, y - 1, z2, ink);
			lids.set(ex, y, z + 1, lidColor);
			lids.set(ex, y - 1, Math.max(z, z2) + 1, lidColor);
		}
		return lids;
	}

	// ---- the frog ----

	/** A plump pond frog squatting on your head: its throat swells as it breathes, it blinks, and now and then it shuffles. */
	public static Model frog() {
		int green = 0xFF5DBB3F, darkGreen = 0xFF3E8F33, belly = 0xFFE9F2B0, ink = 0xFF14180E;
		Voxels.Paint skin = (x, y, z) -> {
			if (y < 16) return 0;
			float n = hash(x, y, z, 1);
			// darker blotches on the back, a pale underside
			boolean blotch = y >= 19 && hash(x / 2, y / 2, z / 2, 2) > 0.7f;
			int c = y <= 16 ? mix(green, belly, 0.55f) : blotch ? darkGreen : green;
			return shade(c, 0.94f + n * 0.1f);
		};
		Voxels body = new Voxels();
		body.ellipsoid(C, 18.0, -1.0, 4.8, 2.9, 4.6, skin);
		// Folded back legs with long webbed feet, and little front legs.
		for (int s = -1; s <= 1; s += 2) {
			body.ellipsoid(C + s * 4.9, 17.6, -2.6, 1.7, 1.9, 3.2, skin);
			body.tube(C + s * 5.2, 16.2, -0.5, C + s * 6.4, 16.1, 3.2, 0.9, 0.8, (x, y, z) -> y < 16 ? 0 : shade(darkGreen, 0.95f + hash(x, y, z, 3) * 0.1f));
			for (int k = -1; k <= 1; k++) body.set((int) Math.round(C + s * 6.4 + k), 16, 4, 0xFFF2C84A);
			body.tube(C + s * 2.8, 17.5, 3.4, C + s * 3.4, 16.2, 5.6, 0.9, 0.8, skin);
			for (int k = 0; k <= 1; k++) body.set((int) Math.round(C + s * 3.4) + k * s, 16, 6, 0xFFF2C84A);
		}
		// The head: wide and flat, a broad mouth line, nostrils.
		Voxels head = new Voxels();
		head.ellipsoid(C, 18.8, 3.4, 4.3, 2.4, 3.2, skin);
		head.recolor((x, y, z, c) -> y == 18 && z >= 4 && frontZ(head, x, 18) != null && frontZ(head, x, 18) == z, (x, y, z) -> shade(darkGreen, 0.62f));
		front(head, -2, 20, shade(darkGreen, 0.6f));
		front(head, 1, 20, shade(darkGreen, 0.6f));
		// Bulging eyes on top: gold with a wide black pupil.
		Voxels lids = new Voxels();
		for (int s = -1; s <= 1; s += 2) {
			double ex = C + s * 2.7;
			head.sphere(ex, 21.2, 3.6, 1.7, (x, y, z) -> z >= 5 ? (y == 21 || y == 22 ? ink : 0xFFF2C84A) : skin.at(x, y, z));
			for (int x = (int) Math.floor(ex - 1); x <= (int) Math.ceil(ex + 1); x++) {
				for (int y = 21; y <= 22; y++) {
					Integer z = frontZ(head, x, y);
					if (z != null && z >= 5) lids.set(x, y, z + 1, shade(green, 0.9f));
				}
			}
			head.set((int) Math.round(ex), 22, 5, 0xFFFFFFFF);
		}
		// The throat pouch under the chin.
		Voxels throat = new Voxels();
		throat.ellipsoid(C, 17.3, 5.0, 2.6, 1.3, 1.6, (x, y, z) -> y < 16 ? 0 : shade(belly, 0.94f + hash(x, y, z, 4) * 0.08f));

		Model m = new Model();
		// A shuffle: a small hop on the spot twice a loop.
		Model.Motion hop = (mm, t, move) -> {
			float u = Math.max(window(t, 96, 9), window(t, 214, 9));
			if (u >= 0) mm.translate(0, (float) Math.sin(Math.PI * u) * 0.9f, 0);
			float b = wave(t, 30, 0);
			squash(mm, C, 16, C, 1 + 0.015f * b, 1 + 0.03f * b, 1);
		};
		m.part(body, Anchor.HEAD).motion(hop);
		m.part(head, Anchor.HEAD).motion(hop);
		m.part(lids, Anchor.HEAD).motion((mm, t, move) -> {
			hop.apply(mm, t, move);
			lid(mm, blink(t, 52, 140, 150, 226), C, 22, 3);
		});
		m.part(throat, Anchor.HEAD).motion((mm, t, move) -> {
			hop.apply(mm, t, move);
			// puffs out in three quick croaks, then rests
			float u = window(t, 20, 50);
			float puff = u < 0 ? 0 : (float) Math.max(0, Math.sin(u * Math.PI * 3));
			float k = 1 + 0.55f * puff + 0.06f * wave(t, 30, 0);
			squash(mm, C, 17.6, 4.0, k, k, k);
		});
		return m.icon(-28, 16);
	}

	// ---- the chick ----

	/** Head poses, {tick, ease, yaw, pitch, roll}: quick curious tilts, and a peck at its nest. */
	private static final float[][] CHICK_HEAD = {
		{0, 5, 0, 0, 0},
		{24, 4, 28, 0, 14},
		{50, 4, -22, -6, -16},
		{78, 5, 0, 0, 0},
		{108, 3, 0, 34, 0},
		{116, 3, 0, 4, 0},
		{124, 3, 0, 34, 0},
		{132, 5, 0, 0, 0},
		{176, 4, -30, -8, 10},
		{206, 5, 0, 0, 0},
	};

	/** A fluffy chick in a nest of twigs on your head: it looks about, pecks, cheeps and flutters its stubby wings. */
	public static Model chick() {
		int yellow = 0xFFFFD94A, deep = 0xFFF4B62E, orange = 0xFFF08A24, ink = 0xFF1A1408;
		Voxels.Paint down = (x, y, z) -> shade(mix(yellow, deep, hash(x, y, z, 1) > 0.8f ? 0.5f : 0), 0.95f + hash(x, y, z, 2) * 0.08f);
		// The nest: a ring of woven twigs with a few leaves and a speckled egg tucked in beside the chick.
		Voxels nest = new Voxels();
		nest.torus(C, 16.6, C, 4.9, 1.6, (x, y, z) -> {
			if (y < 16) return 0;
			float n = hash(x, y, z, 3);
			boolean strand = Math.floorMod(x + z + y * 2, 3) == 0;
			return shade(n > 0.9f ? 0xFFCDA86A : strand ? 0xFF7A5230 : 0xFF9A6C3E, 0.9f + n * 0.16f);
		});
		nest.column(C, C, 16, 16, 4.6, 4.6, (x, y, z) -> shade(0xFF6E4A2A, 0.9f + hash(x, y, z, 4) * 0.2f));
		nest.ellipsoid(3.4, 18.2, -3.4, 1.1, 0.5, 1.7, (x, y, z) -> shade(0xFF5FAE3E, 0.9f + hash(x, y, z, 5) * 0.2f));
		nest.ellipsoid(-4.6, 18.0, 2.6, 1.6, 0.5, 1.0, (x, y, z) -> shade(0xFF4C9A38, 0.9f + hash(x, y, z, 5) * 0.2f));
		nest.ellipsoid(2.6, 18.0, -1.2, 1.5, 1.9, 1.5, (x, y, z) -> hash(x, y, z, 6) > 0.8f ? 0xFF9FB7C4 : 0xFFEAF4F6);
		// The chick: a round body, a tuft of tail, orange feet.
		Voxels body = new Voxels();
		body.sphere(C - 1, 19.6, 0.2, 3.5, down);
		body.tube(C - 1, 20, -3, C - 1, 21.6, -4.6, 1.2, 0.5, down);
		Voxels head = new Voxels();
		head.sphere(C - 1, 23.6, 1.4, 2.9, down);
		// a tuft of down on the crown
		head.tube(C - 1, 26, 1, C - 0.4, 27.6, 0.2, 0.7, 0.4, (x, y, z) -> shade(deep, 1.0f));
		head.tube(C - 1.6, 26, 1.4, C - 2.6, 27.2, 1.2, 0.6, 0.4, (x, y, z) -> shade(deep, 0.94f));
		head.tube(C - 1, 23.2, 4, C - 1, 22.8, 5.8, 1.0, 0.4, (x, y, z) -> y <= 22 ? shade(orange, 0.82f) : orange);
		Voxels lids = eyes(head, -3, 0, 24, ink, shade(yellow, 0.92f));
		front(head, -4, 22, 0xFFFFA9A0);
		front(head, 1, 22, 0xFFFFA9A0);
		Voxels[] wings = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels w = new Voxels();
			w.ellipsoid(C - 1 + s * 3.6, 19.6, -0.3, 0.9, 1.9, 2.4, (x, y, z) -> shade(deep, (Math.floorMod(z, 2) == 0 ? 0.92f : 1.02f) + hash(x, y, z, 7) * 0.06f));
			wings[i] = w;
		}

		Model m = new Model();
		// Cheeping: a quick bounce in three bursts.
		Model.Motion bounce = (mm, t, move) -> {
			float u = Math.max(window(t, 150, 22), window(t, 60, 12));
			if (u >= 0) mm.translate(0, (float) Math.abs(Math.sin(u * Math.PI * 3)) * 0.5f, 0);
		};
		m.part(nest, Anchor.HEAD);
		m.part(body, Anchor.HEAD).motion(bounce);
		Model.Motion look = (mm, t, move) -> {
			bounce.apply(mm, t, move);
			pivot(mm, C - 1, 21.6, 0.6, key(CHICK_HEAD, t, 0), key(CHICK_HEAD, t, 1), key(CHICK_HEAD, t, 2));
		};
		m.part(head, Anchor.HEAD).motion(look);
		m.part(lids, Anchor.HEAD).motion((mm, t, move) -> {
			look.apply(mm, t, move);
			lid(mm, blink(t, 40, 92, 190, 198), C - 1, 24, 1);
		});
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			m.part(wings[i], Anchor.HEAD).motion((mm, t, move) -> {
				bounce.apply(mm, t, move);
				float u = Math.max(window(t, 150, 22), window(t, 84, 10));
				float flap = u < 0 ? 0 : (float) (Math.sin(Math.PI * u) * (36 + 26 * Math.sin(u * Math.PI * 10)));
				pivot(mm, C - 1 + s * 3.0, 21.2, -0.3, 0, 0, s * (flap + 12 * move));
			});
		}
		return m.icon(-30, 16);
	}

	// ---- the snail ----

	/** A garden snail gliding nowhere in particular on your head: a spiral shell, and eye stalks that sway and duck in when it blinks. */
	public static Model snail() {
		int flesh = 0xFFE8CFA0, fleshDark = 0xFFC9A873, amber = 0xFFD98A2B, brown = 0xFF8A4A1E, cream = 0xFFF6E2B0;
		Voxels.Paint slime = (x, y, z) -> y < 16 ? 0 : shade(y == 16 ? fleshDark : hash(x, y, z, 1) > 0.85f ? fleshDark : flesh, 0.95f + hash(x, y, z, 2) * 0.08f);
		// The foot: a long soft body, flat underneath, with a frilled edge, rising to the head at the front.
		Voxels foot = new Voxels();
		foot.sweep(u -> new double[] {C, 16.6 + 0.2 * Math.sin(u * 9), -6.5 + 11.5 * u}, u -> 1.3 + 1.0 * Math.sin(Math.PI * Math.min(1, u * 1.15)), 40, (u, x, y, z) -> slime.at(x, y, z));
		foot.sweep(u -> new double[] {C, 17 + 3.4 * u * u, 5 + 1.6 * u}, u -> 1.9 - 0.3 * u, 16, (u, x, y, z) -> slime.at(x, y, z));
		front(foot, -1, 19, shade(fleshDark, 0.7f));
		front(foot, 0, 19, shade(fleshDark, 0.7f));
		// two short feelers low on the face
		for (int s = -1; s <= 1; s += 2) foot.tube(C + s * 1.2, 18.4, 7.4, C + s * 1.8, 17.6, 8.8, 0.45, 0.4, slime);
		// The shell: a fat disc standing on edge, painted as a spiral that winds in to the middle, with growth lines.
		Voxels shell = new Voxels();
		double sy = 21.2, sz = -1.6;
		shell.ellipsoid(C, sy, sz, 2.9, 4.9, 4.9, (x, y, z) -> {
			double dy = y - sy, dz = z - sz;
			double r = Math.hypot(dy, dz), a = Math.atan2(dy, dz);
			double turn = r / 1.45 + a / (Math.PI * 2);
			double f = turn - Math.floor(turn);
			int c = f < 0.22 ? brown : mix(amber, cream, (float) Math.min(1, r / 5.5));
			if (Math.floorMod((int) Math.floor(a * 5 + r), 3) == 0 && f >= 0.22) c = shade(c, 0.9f);
			if (r < 0.9) c = brown;
			// the rim of the shell is darker where it thins
			if (Math.abs(x - C) > 2.2) c = shade(c, 0.86f);
			return shade(c, 0.95f + hash(x, y, z, 3) * 0.08f);
		});
		// the lip of the opening, over the snail's neck
		shell.torus(C, 17.6, 3.0, 2.0, 0.8, (x, y, z) -> y < 16 || shell.has(x, y, z) ? 0 : shade(cream, 0.95f));
		// Eye stalks, each with a dark eye on its tip.
		Voxels[] stalks = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels st = new Voxels();
			st.tube(C + s * 1.0, 20.4, 6.4, C + s * 2.2, 24.4, 7.4, 0.55, 0.45, (x, y, z) -> shade(flesh, 0.95f + hash(x, y, z, 4) * 0.08f));
			st.sphere(C + s * 2.3, 25.2, 7.5, 1.0, (x, y, z) -> z >= 8 ? 0xFF15100C : shade(flesh, 1.05f));
			st.set((int) Math.round(C + s * 2.3), 26, 8, 0xFFFFFFFF);
			stalks[i] = st;
		}

		Model m = new Model();
		// It stretches out and draws in, as if creeping forward.
		Model.Motion creep = (mm, t, move) -> squash(mm, C, 16, -2, 1, 1, 1 + 0.045f * wave(t, 60, 0));
		m.part(foot, Anchor.HEAD).motion(creep);
		m.part(shell, Anchor.HEAD).motion((mm, t, move) -> {
			mm.translate(0, 0, 0.12f * wave(t, 60, 0.6f));
			pivot(mm, C, 17, sz, 0, wave(t, 60, 1.2f) * 2.5, wave(t, 84, 0) * 3);
		});
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			m.part(stalks[i], Anchor.HEAD).motion((mm, t, move) -> {
				creep.apply(mm, t, move);
				// one stalk at a time ducks in when something tickles it, then creeps back out
				float u = window(t, s > 0 ? 70 : 168, 34);
				float in = u < 0 ? 0 : u < 0.15f ? u / 0.15f : 1 - PetKit.ease((u - 0.15f) / 0.85f);
				squash(mm, C + s * 1.0, 20, 6.4, 1, 1 - 0.8f * in, 1);
				pivot(mm, C + s * 1.0, 20.4, 6.4, 0, wave(t, 47, s) * 12 + 14 * move, s * (wave(t, 38, 0) * 10 + 4));
			});
		}
		return m.icon(-58, 12);
	}

	// ---- the sleepy cat ----

	/** Head poses, {tick, ease, pitch (nose down), roll}: fast asleep, a slow stir, a look up, and back to sleep. */
	private static final float[][] CAT_HEAD = {
		{0, 20, 6, 0},
		{70, 30, 9, 4},
		{120, 12, -6, 0},
		{150, 20, -2, -6},
		{186, 34, 6, 0},
	};
	/** How open the eyes are, {tick, ease, open}: shut, one sleepy look around, shut again. */
	private static final float[][] CAT_EYES = {
		{0, 6, 0},
		{122, 8, 0.75f},
		{176, 5, 0.1f},
		{182, 5, 0.6f},
		{196, 14, 0},
	};

	/** A tabby cat loafing on your head, fast asleep: it breathes, its ears twitch, its tail swishes down past your ear, and once in a while it peers out. */
	public static Model cat() {
		int grey = 0xFFE9A04A, stripe = 0xFFB5601F, white = 0xFFF5F2EE, pink = 0xFFF2A0A8, ink = 0xFF1C1A20;
		Voxels.Paint tabby = (x, y, z) -> {
			if (y < 16) return 0;
			// stripes over the back, running down the sides; a pale underside
			boolean band = Math.floorMod(z + (int) Math.round(Math.abs(x - C) * 0.6), 5) <= 1 && y >= 18;
			int c = y <= 16 ? mix(grey, white, 0.5f) : band ? stripe : grey;
			return shade(c, 0.94f + hash(x, y, z, 1) * 0.1f);
		};
		// A loaf: the body lies along the head, haunches at the back, front paws tucked under at the brow.
		Voxels body = new Voxels();
		body.ellipsoid(C, 18.4, -1.6, 4.5, 3.0, 5.6, tabby);
		for (int s = -1; s <= 1; s += 2) {
			body.ellipsoid(C + s * 3.4, 17.8, -4.4, 1.9, 2.2, 2.6, tabby);
			body.ellipsoid(C + s * 1.8, 16.6, 5.6, 1.3, 0.9, 1.7, (x, y, z) -> y < 16 ? 0 : shade(white, 0.95f + hash(x, y, z, 2) * 0.06f));
		}
		body.recolor((x, y, z, c) -> z >= 3 && y <= 19 && Math.abs(x - C) <= 2.4, (x, y, z) -> shade(white, 0.95f + hash(x, y, z, 2) * 0.06f));
		// The head, resting on the paws: white muzzle, pink nose, an M of stripes on the brow.
		Voxels head = new Voxels();
		head.ellipsoid(C, 20.2, 4.8, 3.9, 3.1, 3.0, (x, y, z) -> {
			boolean mark = y >= 22 && (x == -3 || x == 2 || x == -1 || x == 0) && z >= 4;
			return shade(mark ? stripe : grey, 0.94f + hash(x, y, z, 3) * 0.1f);
		});
		head.ellipsoid(C, 18.9, 7.2, 2.1, 1.4, 1.0, (x, y, z) -> shade(white, 0.96f + hash(x, y, z, 4) * 0.05f));
		front(head, -1, 19, pink);
		front(head, 0, 19, pink);
		front(head, -1, 18, shade(stripe, 0.8f));
		front(head, 0, 18, shade(stripe, 0.8f));
		// Eyes: green, behind lids that are shut most of the time (the lids are the visible sleepy line).
		Voxels eyes = new Voxels();
		for (int ex : new int[] {-4, -3, 2, 3}) {
			Integer z = frontZ(head, ex, 21);
			if (z == null) continue;
			head.set(ex, 21, z, shade(stripe, 0.45f)); // the closed eye: a dark line
			eyes.set(ex, 21, z + 1, ex == -3 || ex == 2 ? ink : 0xFF8FD44A);
		}
		front(head, -5, 19, 0xFFF7B9A8);
		front(head, 4, 19, 0xFFF7B9A8);
		Voxels[] ears = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels e = new Voxels();
			e.tube(C + s * 2.5, 22.2, 4.4, C + s * 3.2, 25.6, 4.0, 1.5, 0.3, (x, y, z) -> shade(grey, 0.9f + hash(x, y, z, 6) * 0.1f));
			front(e, (int) Math.round(C + s * 2.6), 23, pink);
			front(e, (int) Math.round(C + s * 2.6), 24, pink);
			ears[i] = e;
		}
		// The tail: off the back, round, and hanging down past the left ear with a dark tip.
		Voxels tail = new Voxels();
		tail.sweep(u -> new double[] {C + 3 + 5.6 * Math.sin(u * Math.PI * 0.5), 17.4 - 9.5 * u * u, -5.5 + 3.0 * u}, u -> 1.25 - 0.3 * u, 50,
			(u, x, y, z) -> shade(u > 0.82 ? stripe : Math.floorMod((int) (u * 16), 3) == 0 ? stripe : grey, 0.94f + hash(x, y, z, 5) * 0.1f));

		Model m = new Model();
		Model.Motion breathe = (mm, t, move) -> {
			float b = wave(t, 56, 0);
			squash(mm, C, 16, -1.6, 1 + 0.02f * b, 1 + 0.05f * b, 1);
		};
		Model.Motion nod = (mm, t, move) -> {
			mm.translate(0, 0.06f * wave(t, 56, 0), 0);
			pivot(mm, C, 18, 3, 0, key(CAT_HEAD, t, 0), key(CAT_HEAD, t, 1));
		};
		m.part(body, Anchor.HEAD).motion(breathe);
		m.part(head, Anchor.HEAD).motion(nod);
		m.part(eyes, Anchor.HEAD).motion((mm, t, move) -> {
			nod.apply(mm, t, move);
			lid(mm, key(CAT_EYES, t, 0), C, 21, 4);
		});
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			float[] twitches = s > 0 ? new float[] {34, 128, 210} : new float[] {88, 134};
			m.part(ears[i], Anchor.HEAD).motion((mm, t, move) -> {
				nod.apply(mm, t, move);
				float flick = 0;
				for (float start : twitches) {
					float u = window(t, start, 9);
					if (u >= 0) flick = (float) (Math.sin(u * Math.PI * 2) * 26 * (1 - u * 0.5));
				}
				pivot(mm, C + s * 2.4, 22, 4.5, 0, 0, s * flick);
			});
		}
		m.part(tail, Anchor.HEAD).motion((mm, t, move) -> pivot(mm, C + 3, 17.4, -5.5, wave(t, 70, 0) * 8, wave(t, 90, 1) * 5 - 20 * move, wave(t, 44, 0) * 9 + wave(t, 23, 1) * 3));
		return m.icon(-34, 18);
	}
}
