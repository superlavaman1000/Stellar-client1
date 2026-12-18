package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.models.PetKit.C;
import static com.stellarclient.cosmetics.models.PetKit.blink;
import static com.stellarclient.cosmetics.models.PetKit.coat;
import static com.stellarclient.cosmetics.models.PetKit.front;
import static com.stellarclient.cosmetics.models.PetKit.lid;
import static com.stellarclient.cosmetics.models.PetKit.pivot;
import static com.stellarclient.cosmetics.models.PetKit.squash;
import static com.stellarclient.cosmetics.models.PetKit.wave;
import static com.stellarclient.cosmetics.models.ShoulderPets.blob;
import static com.stellarclient.cosmetics.models.ShoulderPets.key;
import static com.stellarclient.cosmetics.models.ShoulderPets.rad;
import static com.stellarclient.cosmetics.models.ShoulderPets.window;
import static com.stellarclient.cosmetics.voxel.Voxels.glow;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Model.Anchor;
import com.stellarclient.cosmetics.voxel.Voxels;

/**
 * Pets that walk on the ground behind you (see PetFollowers): they stay put until you're a few steps off,
 * trot after you, turn to look at you when you stop, and are carried along at your side when there's no
 * ground to walk on. Each is built standing at {@link #WX}, {@link #WY}, {@link #WZ} (its feet at y = 0)
 * facing forward (+z); "move" in their motions is how fast the pet itself is going, so legs only swing while
 * it walks. In menus and the launcher it stands beside your feet.
 */
public final class Walkers {
	/** Where a walking pet stands when nobody is moving: on the ground, behind your left foot (pixels, whole model). */
	static final float WX = 11, WY = -24, WZ = -7;

	private Walkers() {
	}

	static Model.Part part(Model m, Voxels v, float scale) {
		return m.part(v, Anchor.ROOT).at(WX, WY, WZ).scale(scale);
	}

	/** The swing of a leg (degrees): phase 0 or 1 for the two halves of the stride. */
	static float stride(float t, float move, int phase, float speed, float amount) {
		return (float) Math.sin(t * speed + phase * Math.PI) * amount * Math.min(1, move * 1.6f);
	}

	/** Looks about while standing, {tick, ease, yaw, pitch, roll}. */
	private static final float[][] LOOKS = {
		{0, 8, 0, 0, 0},
		{30, 7, 24, -4, 0},
		{64, 6, 24, -10, 16},
		{92, 8, 0, 0, 0},
		{126, 7, -28, 0, -10},
		{160, 8, 0, -12, 0},
		{200, 8, 0, 0, 0},
	};

	// ---- the duck ----

	/** A mallard drake waddling after you: a glossy green head that bobs as it walks, orange feet slapping along, and a wagging curled tail. */
	public static Model duck() {
		final float scale = 1.15f;
		int green = 0xFF1F7A4A, greenHi = 0xFF35A86A, white = 0xFFF4F4F0, chestnut = 0xFF7A4226, grey = 0xFFB9B4AA, greyDark = 0xFF8D887F, bill = 0xFFF2C230, orange = 0xFFF08A24, blue = 0xFF3A62C8, ink = 0xFF0E0E10;
		Voxels body = new Voxels();
		body.ellipsoid(C, 6.2, -0.8, 3.3, 3.1, 5.0, (x, y, z) -> {
			float n = hash(x, y, z, 1);
			int c = z >= 2 ? chestnut : z <= -5 ? 0xFF2A2A30 : y <= 4 ? mix(grey, white, 0.5f) : (Math.floorMod(z + y, 3) == 0 ? greyDark : grey);
			return shade(c, 0.94f + n * 0.1f);
		});
		// a curled drake's tail feather, and white outer tail
		body.tube(C, 7.4, -5.2, C, 9.4, -6.8, 1.2, 0.6, coat(white, 0.06f, 2));
		body.set(-1, 10, -6, 0xFF2A2A30);
		body.set(0, 10, -6, 0xFF2A2A30);
		body.set(-1, 11, -5, 0xFF2A2A30);
		Voxels neck = new Voxels();
		neck.tube(C, 8.2, 2.6, C, 11.6, 3.6, 1.6, 1.4, (x, y, z) -> shade(y <= 9 ? white : green, 0.95f + hash(x, y, z, 3) * 0.08f));
		neck.ellipsoid(C, 13.2, 3.9, 2.4, 2.2, 2.5, (x, y, z) -> shade(hash(x, y, z, 4) > 0.75f ? greenHi : green, 0.95f + hash(x, y, z, 5) * 0.08f));
		// a flat yellow bill with a dark nail
		neck.ellipsoid(C, 12.4, 7.0, 1.6, 0.8, 1.9, (x, y, z) -> z >= 8 && y >= 12 ? shade(bill, 0.7f) : y <= 11 ? shade(bill, 0.82f) : bill);
		Voxels lids = new Voxels();
		for (int s = -1; s <= 1; s += 2) {
			Integer x = ShoulderPets.side(neck, s, 14, 5);
			if (x == null) continue;
			neck.set(x, 14, 5, ink);
			lids.set(x + s, 14, 5, shade(green, 0.8f));
		}
		Voxels[] wings = new Voxels[2], legs = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels w = new Voxels();
			w.ellipsoid(C + s * 3.3, 6.8, -1.2, 0.9, 2.2, 3.9, (x, y, z) -> {
				// the blue wing patch edged in white, long dark flight feathers behind it
				int c = z <= -3 ? 0xFF4A463F : y <= 6 && z <= 0 ? (y == 6 || z == 0 ? white : blue) : greyDark;
				return shade(c, 0.94f + hash(x, y, z, 6) * 0.1f);
			});
			wings[i] = w;
			Voxels l = new Voxels();
			int lx = s < 0 ? -2 : 1;
			l.box(lx, 1, 0, lx, 3, 0, shade(orange, 0.9f));
			for (int x = lx - 1; x <= lx + 1; x++)
				for (int z = 0; z <= 3; z++) if (Math.abs(x - lx) <= z) l.set(x, 0, z, z == 3 ? shade(orange, 0.82f) : orange);
			legs[i] = l;
		}

		Model m = new Model();
		// The waddle: the body rolls from foot to foot and dips with each step.
		Model.Motion waddle = (mm, t, move) -> {
			float k = Math.min(1, move * 1.6f);
			mm.translate(0, (float) Math.abs(Math.sin(t * 0.55f)) * 0.3f * k + 0.04f * wave(t, 40, 0), 0);
			pivot(mm, C, 3, C, 0, 0, Math.sin(t * 0.55f) * 9 * k);
		};
		part(m, body, scale).motion((mm, t, move) -> {
			waddle.apply(mm, t, move);
			// a tail-wag when it stops
			float u = Math.max(window(t, 44, 16), window(t, 170, 16));
			if (u >= 0) pivot(mm, C, 6, 0, Math.sin(u * Math.PI * 6) * 6 * (1 - move), 0, 0);
		});
		Model.Motion look = (mm, t, move) -> {
			waddle.apply(mm, t, move);
			float k = Math.min(1, move * 1.6f);
			// pumps forward and back with each step; looks about when standing
			mm.translate(0, 0, (float) Math.sin(t * 1.1f) * 0.45f * k);
			pivot(mm, C, 8.2, 2.6, key(LOOKS, t, 0) * (1 - k), key(LOOKS, t, 1) * (1 - k), key(LOOKS, t, 2) * (1 - k));
		};
		part(m, neck, scale).motion(look);
		part(m, lids, scale).motion((mm, t, move) -> {
			look.apply(mm, t, move);
			if (blink(t, 58, 148, 228) <= 0.03f) mm.translate(PetKit.px(C), PetKit.px(14), PetKit.px(4)).scale(0.001f);
		});
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1, ph = i;
			part(m, wings[i], scale).motion((mm, t, move) -> {
				waddle.apply(mm, t, move);
				float u = window(t, 100, 20);
				float flap = u < 0 ? 0 : (float) (Math.sin(Math.PI * u) * (40 + 26 * Math.sin(u * Math.PI * 8))) * (1 - move);
				pivot(mm, C + s * 2.6, 8.6, 0, 0, 0, s * flap);
			});
			part(m, legs[i], scale).motion((mm, t, move) -> pivot(mm, C + s * 1.5, 3.4, 0, 0, -stride(t, move, ph, 0.55f, 38), 0));
		}
		m.walking(WX, WY, WZ);
		return m.shadow(5.5f).icon(-36, 10);
	}

	// ---- the mini golem ----

	/** The golem's lumbering sway: it rocks from foot to foot as it stomps along. */
	static void golemBody(org.joml.Matrix4f mm, float t, float move) {
		float k = Math.min(1, move * 1.6f);
		mm.translate(0, (float) Math.abs(Math.sin(t * 0.42f)) * 0.45f * k, 0);
		pivot(mm, C, 4, C, 0, 4 * k, Math.sin(t * 0.42f) * 7 * k);
	}

	/** A small mossy stone golem stomping along behind you: a rune glowing in its chest, lantern eyes, swinging fists, and a flower growing on its head. */
	public static Model golem() {
		final float scale = 1.15f;
		int stone = 0xFF8A8E96, stoneDark = 0xFF5E626C, moss = 0xFF5E9A3C, mossHi = 0xFF86C25A, cyan = 0xFF6CF0FF;
		Voxels.Paint rock = (x, y, z) -> {
			float n = hash(x, y, z, 1);
			// chipped stone: the odd darker pit and paler chip, cracks along a few lines
			boolean crack = hash(x / 3, y, z / 3, 2) > 0.9f || (Math.floorMod(x * 3 + y * 5 + z, 11) == 0);
			return shade(crack ? stoneDark : n > 0.9f ? 0xFFA8ACB4 : stone, 0.93f + n * 0.1f);
		};
		Voxels.Paint mossy = (x, y, z) -> shade(hash(x, y, z, 3) > 0.6f ? mossHi : moss, 0.92f + hash(x, y, z, 4) * 0.14f);
		Voxels torso = new Voxels();
		blob(torso, C, 8.6, C, 4.6, 3.8, 3.4, 4, rock);
		blob(torso, C, 4.8, C, 3.2, 1.6, 2.6, 4, (x, y, z) -> shade(stoneDark, 0.95f + hash(x, y, z, 5) * 0.1f));
		// moss over the shoulders and down the back
		torso.recolor((x, y, z, c) -> y >= 11 && hash(x, 0, z, 6) > 0.35f || y >= 9 && z <= -2 && hash(x, y, z, 6) > 0.55f, mossy);
		// The rune in its chest: a carved diamond with a bright heart.
		Voxels rune = new Voxels();
		for (int x = -3; x <= 2; x++)
			for (int y = 6; y <= 11; y++) {
				double d = Math.abs(x - C) + Math.abs(y - 8.5);
				if (d > 2.6) continue;
				PetKit.front(torso, x, y, d > 1.6 ? shade(stoneDark, 0.6f) : glow(cyan));
			}
		rune.set(-1, 8, 3, glow(0xFFFFFFFF));
		rune.set(0, 8, 3, glow(0xFFFFFFFF));
		rune.set(-1, 9, 3, glow(0xFFFFFFFF));
		rune.set(0, 9, 3, glow(0xFFFFFFFF));
		// The head: a squared boulder with a heavy brow and two glowing eyes; a daisy grows from the moss on top.
		Voxels head = new Voxels();
		blob(head, C, 14.4, 0.4, 2.9, 2.3, 2.7, 4, rock);
		head.box(-3, 16, 3, 2, 16, 3, shade(stoneDark, 0.9f));
		for (int ex : new int[] {-2, 1}) {
			front(head, ex, 15, glow(cyan));
			front(head, ex, 14, glow(mix(cyan, 0xFFFFFFFF, 0.5f)));
		}
		front(head, -1, 13, shade(stoneDark, 0.6f));
		front(head, 0, 13, shade(stoneDark, 0.6f));
		head.recolor((x, y, z, c) -> y >= 16 && z <= 2 && hash(x, 1, z, 7) > 0.3f, mossy);
		Voxels flower = new Voxels();
		flower.tube(C + 1, 17, -0.5, C + 1.5, 20, -0.2, 0.4, 0.4, (x, y, z) -> 0xFF4C9A38);
		flower.set(1, 21, 0, 0xFFFFD84A);
		for (int[] d : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}}) flower.set(1 + d[0], 21 + d[1], d[2], 0xFFFFFFFF);
		flower.set(2, 18, 0, 0xFF5FAE3E);
		Voxels lids = new Voxels();
		for (int ex : new int[] {-2, 1}) {
			Integer z = PetKit.frontZ(head, ex, 15);
			if (z == null) continue;
			lids.set(ex, 15, z + 1, stone);
			lids.set(ex, 14, z + 1, stone);
		}
		// Arms: long, hanging to the ground, ending in big fists. Legs: short and stout.
		Voxels[] arms = new Voxels[2], legs = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels a = new Voxels();
			blob(a, C + s * 6.0, 10.2, C, 1.7, 1.9, 1.8, 4, rock);
			a.recolor((x, y, z, c) -> y >= 11 && hash(x, 2, z, 8) > 0.4f, mossy);
			blob(a, C + s * 6.2, 6.6, 0.2, 1.3, 2.4, 1.4, 4, (x, y, z) -> shade(stoneDark, 0.95f + hash(x, y, z, 9) * 0.1f));
			blob(a, C + s * 6.4, 3.0, 0.6, 2.0, 2.0, 2.1, 4, rock);
			arms[i] = a;
			Voxels l = new Voxels();
			blob(l, C + s * 2.0, 1.8, C, 1.8, 2.2, 2.0, 4, rock);
			l.box(s < 0 ? -4 : 0, 0, -2, s < 0 ? -1 : 3, 0, 2, shade(stoneDark, 0.9f));
			legs[i] = l;
		}

		Model m = new Model();
		part(m, torso, scale).motion(Walkers::golemBody);
		part(m, rune, scale).motion((mm, t, move) -> {
			golemBody(mm, t, move);
			float k = 0.7f + 0.3f * wave(t, 36, 0);
			squash(mm, C, 8.5, 3, k, k, 1);
		});
		Model.Motion look = (mm, t, move) -> {
			golemBody(mm, t, move);
			float k = 1 - Math.min(1, move * 1.6f);
			pivot(mm, C, 12.2, 0, key(LOOKS, t, 0) * k, key(LOOKS, t, 1) * k, key(LOOKS, t, 2) * 0.5 * k);
		};
		part(m, head, scale).motion(look);
		part(m, flower, scale).motion((mm, t, move) -> {
			look.apply(mm, t, move);
			pivot(mm, C + 1, 17, -0.5, 0, wave(t, 33, 0) * 8 - 20 * move, wave(t, 41, 1) * 10);
		});
		part(m, lids, scale).motion((mm, t, move) -> {
			look.apply(mm, t, move);
			lid(mm, blink(t, 76, 180, 188), C, 15, 1);
		});
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1, ph = i;
			part(m, arms[i], scale).motion((mm, t, move) -> {
				golemBody(mm, t, move);
				pivot(mm, C + s * 6.0, 11, C, 0, stride(t, move, ph, 0.42f, 30) + wave(t, 70, s) * 2, s * 3);
			});
			part(m, legs[i], scale).motion((mm, t, move) -> {
				float lift = Math.max(0, -stride(t, move, ph, 0.42f, 1));
				mm.translate(0, lift * 0.9f, 0);
				pivot(mm, C + s * 2.0, 4, C, 0, -stride(t, move, ph, 0.42f, 26), 0);
			});
		}
		m.walking(WX, WY, WZ);
		return m.shadow(6.5f).icon(-30, 10);
	}

	// ---- the puppy ----

	/** A golden puppy with a red collar trotting at your heels: floppy ears, a lolling tongue, and a tail that never stops. */
	public static Model puppy() {
		final float scale = 1.15f;
		int gold = 0xFFE3A84E, deep = 0xFFC4802E, cream = 0xFFFBF0DA, ink = 0xFF16100C, red = 0xFFD8323C;
		Voxels.Paint fur = (x, y, z) -> shade(hash(x, y, z, 1) > 0.85f ? deep : gold, 0.94f + hash(x, y, z, 2) * 0.1f);
		Voxels body = new Voxels();
		body.ellipsoid(C, 6.4, -1.2, 2.9, 2.8, 4.8, (x, y, z) -> y <= 4 || z >= 2 && y <= 6 && Math.abs(x - C) <= 1.8 ? shade(cream, 0.95f + hash(x, y, z, 3) * 0.06f) : fur.at(x, y, z));
		// the collar, with a gold tag
		body.torus(C, 8.4, 2.6, 2.3, 0.75, (x, y, z) -> red);
		Voxels head = new Voxels();
		head.ellipsoid(C, 11.0, 4.0, 3.1, 2.9, 2.9, fur);
		head.ellipsoid(C, 9.8, 6.6, 1.9, 1.5, 1.6, coat(cream, 0.06f, 4));
		head.recolor((x, y, z, c) -> z >= 5 && Math.abs(x - C) < 1 && y >= 11, coat(cream, 0.06f, 4)); // a blaze up the forehead
		front(head, -1, 10, ink);
		front(head, 0, 10, ink);
		front(head, -1, 11, ink);
		front(head, 0, 11, ink);
		Voxels lids = HeadPets.eyes(head, -3, 2, 12, ink, shade(gold, 0.92f));
		front(head, -3, 12, 0xFFFFFFFF);
		front(head, 2, 12, 0xFFFFFFFF);
		for (int ex : new int[] {-3, 2}) {
			Integer z = PetKit.frontZ(head, ex, 11);
			if (z != null) head.set(ex, 12, z, 0xFFFFFFFF);
		}
		Voxels tag = new Voxels();
		tag.box(-1, 6, 5, 0, 7, 5, 0xFFF2C24A);
		Voxels tongue = new Voxels();
		tongue.box(-1, 7, 7, 0, 8, 7, 0xFFF27C94);
		tongue.box(-1, 8, 6, 0, 8, 6, 0xFFE0607C);
		Voxels[] ears = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels e = new Voxels();
			e.sweep(u -> new double[] {C + s * (2.4 + 1.4 * u), 13.0 - 3.6 * u * u, 3.6 + 0.6 * u}, u -> 1.25 - 0.3 * u, 16, (u, x, y, z) -> shade(deep, 0.92f + hash(x, y, z, 5) * 0.1f));
			ears[i] = e;
		}
		Voxels tail = new Voxels();
		tail.sweep(u -> new double[] {C, 7.6 + 4.2 * u, -5.4 - 2.2 * Math.sin(u * 2)}, u -> 1.1 - 0.4 * u, 20, (u, x, y, z) -> u > 0.75 ? shade(cream, 0.97f) : fur.at(x, y, z));
		Voxels[] legs = new Voxels[4];
		for (int i = 0; i < 4; i++) {
			int s = i % 2 == 0 ? -1 : 1;
			double z = i < 2 ? 2.0 : -4.2;
			Voxels l = new Voxels();
			l.tube(C + s * 1.7, 4.6, z, C + s * 1.7, 1.2, z, 1.05, 0.95, fur);
			l.ellipsoid(C + s * 1.7, 0.5, z + 0.6, 1.1, 0.7, 1.5, coat(cream, 0.06f, 6)); // white socks
			legs[i] = l;
		}

		Model m = new Model();
		// Trotting: a bounce with every step. Standing: a happy wiggle of the hips.
		Model.Motion trot = (mm, t, move) -> {
			float k = Math.min(1, move * 1.6f);
			mm.translate(0, (float) Math.abs(Math.sin(t * 0.8f)) * 0.5f * k, 0);
			pivot(mm, C, 4, 2, wave(t, 9, 0) * 2.5 * (1 - k), 0, 0);
		};
		part(m, body, scale).motion(trot);
		Model.Motion look = (mm, t, move) -> {
			trot.apply(mm, t, move);
			float k = 1 - Math.min(1, move * 1.6f);
			pivot(mm, C, 8.4, 2.6, key(LOOKS, t, 0) * k, key(LOOKS, t, 1) * k - 6 * (1 - k), key(LOOKS, t, 2) * k);
		};
		part(m, head, scale).motion(look);
		part(m, tag, scale).motion((mm, t, move) -> {
			trot.apply(mm, t, move);
			pivot(mm, C, 8, 5, 0, 0, wave(t, 11, 0) * 14 * Math.min(1, move * 1.6f + 0.2f));
		});
		part(m, lids, scale).motion((mm, t, move) -> {
			look.apply(mm, t, move);
			lid(mm, blink(t, 48, 110, 118, 204), C, 12, 3);
		});
		part(m, tongue, scale).motion((mm, t, move) -> {
			look.apply(mm, t, move);
			// panting
			squash(mm, C, 8.5, 6, 1, 1 + 0.3f * wave(t, 7, 0), 1);
		});
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			part(m, ears[i], scale).motion((mm, t, move) -> {
				look.apply(mm, t, move);
				// they flap up as it bounces along
				float k = Math.min(1, move * 1.6f);
				pivot(mm, C + s * 2.4, 13, 3.6, 0, 0, s * (float) (Math.abs(Math.sin(t * 0.8f + 0.6f)) * 34 * k + wave(t, 50, s) * 3));
			});
		}
		part(m, tail, scale).motion((mm, t, move) -> {
			trot.apply(mm, t, move);
			pivot(mm, C, 7.6, -5.2, wave(t, 6.5f, 0) * (30 + 8 * wave(t, 90, 0)), 0, 0);
		});
		for (int i = 0; i < 4; i++) {
			int s = i % 2 == 0 ? -1 : 1;
			double z = i < 2 ? 2.0 : -4.2;
			int ph = (i == 0 || i == 3) ? 0 : 1; // diagonal pairs step together
			part(m, legs[i], scale).motion((mm, t, move) -> pivot(mm, C + s * 1.7, 5, z, 0, -stride(t, move, ph, 0.8f, 36), 0));
		}
		m.walking(WX, WY, WZ);
		return m.shadow(5.5f).icon(-34, 10);
	}

	// ---- the turtle ----

	/** A little green turtle plodding after you as fast as it can: a patterned shell, paddling flippers, and a head that pokes out to look around. */
	public static Model turtle() {
		final float scale = 1.15f;
		int skin = 0xFF7FC46A, skinDark = 0xFF4E9448, shellA = 0xFF4A7A3C, shellB = 0xFF8A6A34, rim = 0xFFD8C27A, plastron = 0xFFF0E2A8, ink = 0xFF10140E;
		Voxels shell = new Voxels();
		// The shell: a dome of plates with pale seams, a rim round the edge, and a cream underside.
		for (int x = -6; x <= 5; x++)
			for (int y = 2; y <= 8; y++)
				for (int z = -7; z <= 6; z++) {
					double d = PetKit.sq((x - C) / 5.2) + PetKit.sq((y - 3) / 5.2) + PetKit.sq((z - C) / 6.2);
					if (d > 1 || y < 2) continue;
					int c;
					if (y == 2) c = plastron;
					else if (y == 3) c = rim;
					else {
						// plates: seams on a skewed grid
						int gx = Math.floorMod(x + 12 + (Math.floorMod(Math.floorDiv(z + 14, 4), 2) == 0 ? 0 : 2), 4), gz = Math.floorMod(z + 14, 4);
						c = gx == 0 || gz == 0 ? rim : mix(shellA, shellB, hash(Math.floorDiv(x + 12 + (Math.floorMod(Math.floorDiv(z + 14, 4), 2) == 0 ? 0 : 2), 4), 0, Math.floorDiv(z + 14, 4), 1));
						if (gx == 2 && gz == 2) c = shade(c, 1.2f);
					}
					shell.set(x, y, z, shade(c, 0.94f + hash(x, y, z, 2) * 0.1f));
				}
		shell.tube(C, 3, -6.4, C, 2.4, -8.4, 0.7, 0.3, coat(skin, 0.1f, 3));
		// The head on its neck.
		Voxels head = new Voxels();
		head.tube(C, 3.4, 4.6, C, 5.0, 7.4, 1.2, 1.3, coat(skin, 0.1f, 4));
		head.ellipsoid(C, 5.6, 8.6, 2.0, 1.8, 2.1, (x, y, z) -> shade(y >= 7 && hash(x, y, z, 5) > 0.5f ? skinDark : skin, 0.94f + hash(x, y, z, 6) * 0.1f));
		front(head, -1, 5, skinDark);
		front(head, 0, 5, skinDark);
		Voxels lids = new Voxels();
		for (int s = -1; s <= 1; s += 2) {
			Integer x = ShoulderPets.side(head, s, 6, 9);
			if (x == null) continue;
			head.set(x, 6, 9, ink);
			head.set(x, 7, 9, 0xFFFFFFFF);
			lids.set(x + s, 6, 9, skinDark);
			lids.set(x + s, 7, 9, skinDark);
		}
		Voxels[] legs = new Voxels[4];
		for (int i = 0; i < 4; i++) {
			int s = i % 2 == 0 ? -1 : 1;
			boolean frontLeg = i < 2;
			double z = frontLeg ? 3.6 : -4.0;
			Voxels l = new Voxels();
			l.tube(C + s * 3.4, 2.6, z, C + s * 5.6, 0.6, z + (frontLeg ? 1.6 : -1.0), 1.3, 1.1, (x, y, zz) -> shade(hash(x, y, zz, 7) > 0.7f ? skinDark : skin, 0.94f + hash(x, y, zz, 8) * 0.1f));
			l.ellipsoid(C + s * 6.0, 0.4, z + (frontLeg ? 2.2 : -1.2), 1.3, 0.6, 1.6, coat(skinDark, 0.1f, 9));
			legs[i] = l;
		}

		Model m = new Model();
		Model.Motion plod = (mm, t, move) -> {
			float k = Math.min(1, move * 1.6f);
			mm.translate(0, 0.12f * (float) Math.sin(t * 0.7f) * k, 0);
			pivot(mm, C, 2, C, 0, 0, Math.sin(t * 0.35f) * 5 * k);
		};
		part(m, shell, scale).motion(plod);
		Model.Motion look = (mm, t, move) -> {
			plod.apply(mm, t, move);
			float k = 1 - Math.min(1, move * 1.6f);
			// tucks its head in for a moment now and then, when it's standing
			float u = window(t, 204, 30);
			float in = u < 0 ? 0 : (float) Math.sin(Math.PI * u) * k;
			mm.translate(0, 0, -1.6f * in);
			pivot(mm, C, 3.4, 4.6, key(LOOKS, t, 0) * k, key(LOOKS, t, 1) * k - 8 * (1 - k), 0);
		};
		part(m, head, scale).motion(look);
		part(m, lids, scale).motion((mm, t, move) -> {
			look.apply(mm, t, move);
			if (blink(t, 36, 120, 128) <= 0.03f && window(t, 204, 30) < 0) mm.translate(PetKit.px(C), PetKit.px(6), PetKit.px(8)).scale(0.001f);
		});
		for (int i = 0; i < 4; i++) {
			int s = i % 2 == 0 ? -1 : 1;
			double z = i < 2 ? 3.6 : -4.0;
			int ph = (i == 0 || i == 3) ? 0 : 1;
			part(m, legs[i], scale).motion((mm, t, move) -> {
				plod.apply(mm, t, move);
				// paddles: each flipper sweeps back along the ground and lifts forward
				float sw = stride(t, move, ph, 0.7f, 30);
				pivot(mm, C + s * 3.4, 2.6, z, s * -sw, 0, s * Math.max(0, stride(t, move, ph, 0.7f, 14)));
			});
		}
		m.walking(WX, WY, WZ);
		return m.shadow(6f).icon(-40, 16);
	}
}
