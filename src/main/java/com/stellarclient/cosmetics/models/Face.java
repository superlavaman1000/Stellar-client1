package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.models.Hats.C;
import static com.stellarclient.cosmetics.voxel.Voxels.glass;
import static com.stellarclient.cosmetics.voxel.Voxels.glow;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Model.Anchor;
import com.stellarclient.cosmetics.voxel.Voxels;

/**
 * Things worn on the face: glasses, masks, an eye patch. Half-pixel voxels on the head (x -8..7, y 0..15,
 * z -8..7): the face is the z = 7 side and the skin's outer layer covers z = 8, so face wear starts at z = 9;
 * the sides of the head are clear from x = 9 and x = -10, the back from z = -10. Eyes sit around y 6..9.
 */
public final class Face {
	private Face() {
	}

	/**
	 * A strap round the head at height y (voxels) from the face's edge on one side, round the back, to the
	 * other: {@code drop} lowers it towards the back (straps sit lower at the nape).
	 */
	static void strap(Voxels v, int y, int height, double drop, Voxels.Paint paint) {
		for (int z = 8; z >= -10; z--) {
			int yy = y - (int) Math.round(drop * (8 - z) / 18.0);
			for (int h = 0; h < height; h++) {
				v.set(9, yy + h, z, paint.at(9, yy + h, z));
				v.set(-10, yy + h, z, paint.at(-10, yy + h, z));
			}
		}
		int yb = y - (int) Math.round(drop);
		for (int x = -10; x <= 9; x++) for (int h = 0; h < height; h++) v.set(x, yb + h, -10, paint.at(x, yb + h, -10));
	}

	/** Gold-rimmed aviators: teardrop lenses of smoked glass with a glint, a double bridge and slim arms. */
	public static Model sunglasses() {
		Voxels v = new Voxels();
		int gold = 0xFFE9BE55;
		Voxels.Paint wire = (x, y, z) -> shade(gold, 0.9f + hash(x, y, z, 1) * 0.16f);
		for (int s = -1; s <= 1; s += 2) {
			double cx = C + s * 4.3;
			for (int x = -9; x <= 8; x++)
				for (int y = 3; y <= 11; y++) {
					double px = (x - cx) * s, py = y - 7.4;
					// a teardrop: wider and lower towards the cheek
					double d = Math.hypot(px / 4.1, (py + 0.3 * px) / (py > 0 ? 3.0 : 3.9));
					if (d > 1.0) continue;
					if (d > 0.8) {
						v.set(x, y, 9, wire.at(x, y, 9));
						continue;
					}
					// smoked glass, darker at the top, with a pale glint across the upper corner
					float f = (float) ((py + 3) / 6.0);
					boolean glint = Math.abs((px + 1.4) - (py - 0.6) * 0.8) < 0.3 && py > 0.2 && py < 2.4;
					v.set(x, y, 9, glint ? glass(0xFFDDE9F2, 0xC8) : glass(mix(0xFF4A3A22, 0xFF14181E, f), 0xDC));
				}
			// arm: from the hinge back along the side of the head, hooking down behind the ear
			int ax = s > 0 ? 9 : -10;
			for (int z = 9; z >= -5; z--) v.set(ax, 9, z, z > 7 ? shade(gold, 1.1f) : wire.at(ax, 9, z));
			v.set(ax, 9, 9, shade(gold, 1.15f));
			for (int k = 0; k <= 3; k++) v.set(ax, 8 - k, -5 - (k > 1 ? 1 : 0), k > 0 ? 0xFF2A2420 : wire.at(ax, 8, -5));
		}
		// hinge blocks and the double bridge
		v.box(-10, 8, 9, -9, 9, 9, wire);
		v.box(8, 8, 9, 9, 9, 9, wire);
		v.box(-2, 9, 9, 1, 9, 9, wire);
		v.box(-1, 7, 9, 0, 7, 9, wire);
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-24, 8);
	}

	/** A gold monocle over the right eye, with a fine chain that loops back to the ear. */
	public static Model monocle() {
		Model m = new Model();
		Voxels v = new Voxels();
		int gold = 0xFFE9BE55;
		double cx = C - 4.3, cy = 7.2;
		for (int x = -10; x <= 0; x++)
			for (int y = 2; y <= 12; y++) {
				double d = Math.hypot(x - cx, y - cy);
				if (d > 3.9) continue;
				if (d > 2.7) {
					for (int z = 9; z <= 10; z++) v.set(x, y, z, shade(gold, (z == 10 ? 1.0f : 0.8f) + hash(x, y, z, 1) * 0.14f));
				} else {
					boolean glint = Math.abs((x - cx) + (y - cy)) < 0.7 && y > cy - 0.5;
					v.set(x, y, 9, glint ? glass(0xFFFFFFFF, 0x90) : glass(0xFFCFE8F4, 0x38));
				}
			}
		// the little ring the chain hangs from
		v.set(-9, 4, 10, shade(gold, 1.1f));
		v.set(-9, 3, 10, shade(gold, 0.85f));
		m.part(v, Anchor.HEAD);
		// The chain: a loose loop from the ring down past the cheek and up to a clip behind the ear. It's a
		// part of its own so it can swing a little.
		Voxels chain = new Voxels();
		for (int i = 0; i <= 60; i++) {
			double t = i / 60.0;
			double x = -9.6 - 0.6 * Math.sin(t * Math.PI);
			double z = 9.5 - 13.5 * t;
			double y = 3 + 5.5 * t - 7.5 * Math.sin(t * Math.PI);
			int xi = (int) Math.round(x), yi = (int) Math.round(y), zi = (int) Math.round(z);
			chain.set(xi, yi, zi, shade(gold, (Math.floorMod(yi + zi, 2) == 0 ? 0.78f : 1.08f)));
		}
		chain.set(-10, 9, -4, shade(gold, 1.1f));
		chain.set(-10, 10, -4, shade(gold, 0.9f));
		m.part(chain, Anchor.HEAD).sway((mm, pose) -> {
			// swings from its two ends like a skipping rope, more when you move
			float a = (float) (Math.sin(pose.phase * 1.2f) * (2.5 + 7 * pose.move) + pose.dragSide * 0.5);
			mm.translate(-4.55f, 1.75f, 5f).rotate((float) Math.toRadians(a), 0, 0.377f, -0.926f).translate(4.55f, -1.75f, -5f);
		});
		return m.icon(-30, 8);
	}

	/** A red lacquer oni mask: heavy gold-edged brows over glowing eyes, tusks, a snarling mouth and two ivory horns. */
	public static Model oniMask() {
		Voxels v = new Voxels();
		int red = 0xFFC42126, deep = 0xFF7E1019, ivory = 0xFFF3EAD3, gold = 0xFFE8B53A;
		Voxels.Paint lacquer = (x, y, z) -> {
			// a glossy streak down the wearer's right cheek
			double sheen = Math.pow(Math.max(0, 1 - Math.abs((x + 5.5) + (y - 8) * 0.25) / 2.2), 2) * 0.2;
			return shade(mix(red, deep, (float) Math.pow(Math.max(0, (7 - y) / 9.0), 1.4)), (float) (0.94 + sheen + hash(x, y, z, 1) * 0.08));
		};
		// The face plate: a rounded shield a little bigger than the face, narrowing to a strong chin.
		for (int x = -10; x <= 9; x++)
			for (int y = -2; y <= 16; y++) {
				double px = x - C, py = y - 7.5;
				double w = py < 0 ? 9.6 - 2.6 * Math.pow(-py / 9.5, 2.2) : 9.6;
				if (Math.abs(px) > w || Voxels.squircle(px / 9.6, py / 9.4, 5) > 1) continue;
				v.set(x, y, 9, lacquer.at(x, y, 9));
				// the cheeks and forehead swell out a little
				boolean swell = Math.hypot((Math.abs(px) - 5.2) / 3.2, (py + 2.8) / 2.8) < 1 || (py > 4.2 && Math.abs(px) < 7.5 && py < 7.6);
				if (swell) v.set(x, y, 10, lacquer.at(x, y, 10));
			}
		// Brows: thick ridges slanting down to the nose, gold along the top.
		for (int s = -1; s <= 1; s += 2) {
			v.tube(C + s * 8.2, 12.6, 10.4, C + s * 1.6, 9.4, 11.2, 1.45, 1.7, (x, y, z) -> shade(deep, 0.86f + hash(x, y, z, 2) * 0.14f));
			v.tube(C + s * 8.4, 14.0, 10.6, C + s * 2.0, 10.9, 11.4, 0.7, 0.8, (x, y, z) -> shade(gold, 0.92f + hash(x, y, z, 3) * 0.14f));
			// Eyes: dark slanted sockets with a glowing iris.
			for (int i = 0; i < 5; i++) {
				int x = (int) Math.round(C + s * (2.6 + i * 1.15));
				int y = 8 + (i >= 3 ? 1 : 0);
				for (int dy = -1; dy <= 0; dy++) {
					v.clear(x, y + dy, 10);
					v.set(x, y + dy, 9, 0xFF16090B);
				}
				if (i == 1 || i == 2) v.set(x, y, 9, glow(i == 1 ? 0xFFFFE27A : 0xFFFFA928));
			}
		}
		// Nose: broad, with flared nostrils.
		v.ellipsoid(C, 6.0, 10.8, 2.3, 2.2, 1.9, (x, y, z) -> z < 9 ? 0 : shade(red, 1.02f + hash(x, y, z, 4) * 0.08f));
		v.tube(C, 9.6, 10.4, C, 6.6, 11.6, 1.0, 1.2, (x, y, z) -> shade(red, 1.06f));
		v.set(-2, 5, 12, 0xFF3A0B10);
		v.set(1, 5, 12, 0xFF3A0B10);
		// Mouth: a wide snarl, upper teeth, and two tusks rising from the lower jaw.
		for (int x = -7; x <= 6; x++) {
			double px = x - C;
			int top = 3 + (Math.abs(px) > 4.5 ? 1 : 0), bottom = 1 + (Math.abs(px) > 5.5 ? 1 : 0);
			for (int y = bottom; y <= top; y++) {
				v.clear(x, y, 10);
				v.set(x, y, 9, 0xFF2A070C);
			}
			// upper teeth with gaps, and a dark lip above them
			if (Math.abs(px) < 5 && Math.floorMod(x, 3) != 0) v.set(x, top, 10, shade(ivory, 0.96f));
			v.set(x, top + 1, 10, shade(deep, 0.8f));
			v.set(x, bottom - 1, 10, shade(deep, 0.85f));
		}
		for (int s = -1; s <= 1; s += 2) {
			int sd = s;
			v.sweep(t -> new double[] {C + sd * (4.6 + 1.1 * t * t), 1.2 + 5.4 * t, 10.6 + 1.4 * Math.sin(t * Math.PI)},
				t -> 1.15 * (1 - t) + 0.45, 30, (t, x, y, z) -> shade(mix(ivory, 0xFFCDBB95, (float) (1 - t)), 0.95f + hash(x, y, z, 5) * 0.08f));
		}
		// Forehead: a gold flame jewel and carved wrinkles.
		for (int[] p : new int[][] {{-1, 12}, {0, 12}, {-1, 13}, {0, 13}, {-1, 14}, {0, 14}, {-2, 12}, {1, 12}, {-1, 15}}) v.set(p[0], p[1], 11, shade(gold, 0.95f + hash(p[0], p[1], 0, 6) * 0.12f));
		v.set(-1, 13, 11, glow(0xFFFF8A3D));
		v.set(0, 13, 11, glow(0xFFFFC14D));
		for (int x = -7; x <= 6; x++) {
			if (Math.abs(x - C) < 2.5) continue;
			v.paint(x, 15, 9, shade(deep, 0.9f));
		}
		// Horns: ivory, curving up and out, ringed dark at the base.
		for (int s = -1; s <= 1; s += 2) {
			int sd = s;
			v.sweep(t -> new double[] {C + sd * (5.2 + 3.2 * t + 1.6 * t * t), 15 + 12 * t - 1.5 * t * t, 9.2 - 2.4 * t * t},
				t -> 2.1 * (1 - t) + 0.45, 60,
				(t, x, y, z) -> {
					if (t < 0.12) return shade(gold, 0.9f + hash(x, y, z, 7) * 0.12f);
					boolean ring = t < 0.5 && Math.floorMod((int) Math.floor(t * 22), 3) == 0;
					return shade(mix(0xFFD9C8A2, ivory, (float) t), (ring ? 0.82f : 0.96f) + hash(x, y, z, 8) * 0.08f);
				});
		}
		// Black cords round the head, knotted at the back with two hanging ends.
		strap(v, 8, 2, 2, (x, y, z) -> shade(0xFF1D1A22, 0.9f + hash(x, y, z, 9) * 0.25f));
		v.sphere(C, 6.8, -11, 1.5, (x, y, z) -> shade(0xFF8E1620, 0.9f + hash(x, y, z, 10) * 0.2f));
		v.tube(C - 0.8, 6, -11, C - 2.2, 1, -11, 0.7, 0.6, (x, y, z) -> shade(0xFF8E1620, 0.85f + hash(x, y, z, 10) * 0.2f));
		v.tube(C + 0.8, 6, -11, C + 1.8, 2, -11, 0.7, 0.6, (x, y, z) -> shade(0xFF8E1620, 0.85f + hash(x, y, z, 10) * 0.2f));
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-26, 8);
	}

	/** A plague doctor's mask: stitched dark leather, a long beak, round brass goggles with red glass, and buckled straps. */
	public static Model plagueMask() {
		Voxels v = new Voxels();
		int leather = 0xFF3A2C26, brass = 0xFFC9963C;
		Voxels.Paint hide = (x, y, z) -> shade(leather, 0.84f + hash(x, y, z, 1) * 0.26f);
		// The hood plate over the face, from the brow to the cheeks.
		for (int x = -9; x <= 8; x++)
			for (int y = 1; y <= 14; y++) {
				double px = x - C, py = y - 7.5;
				if (Voxels.squircle(px / 9.2, py / 6.8, 4) > 1) continue;
				v.set(x, y, 9, hide.at(x, y, 9));
			}
		// The beak: long, drooping, flattened side to side, with a stitched seam along the top.
		Voxels.Curve beak = t -> new double[] {C, 6.2 - 1.2 * t - 3.6 * t * t, 9 + 16 * t};
		v.sweep(beak, t -> 4.3 * Math.pow(1 - t, 0.8) + 0.8, 80, (t, x, y, z) -> {
			if (z < 9) return 0;
			double[] c = beak.at(t);
			if (Math.abs(x - C) > (4.3 * Math.pow(1 - t, 0.8) + 0.8) * 0.72) return 0;
			boolean seam = (x == -1 || x == 0) && y >= c[1] + 1.2;
			if (seam) return Math.floorMod(z, 2) == 0 ? 0xFFD8C9A8 : shade(leather, 0.7f);
			// the underside is lighter, worn leather
			return shade(mix(leather, 0xFF5A4636, (float) Math.max(0, Math.min(1, (c[1] - y) / 3.0))), 0.86f + hash(x, y, z, 2) * 0.22f);
		});
		// breathing holes on each side of the beak, and a brass cap on its tip
		for (int s = -1; s <= 1; s += 2) {
			for (int k = 0; k < 3; k++) {
				int z = 14 + k * 2, y = 4 - k / 2;
				Integer x = ShoulderPets.side(v, s, y, z);
				if (x != null) v.set(x, y, z, 0xFF120C0A);
			}
		}
		v.recolor((x, y, z, c) -> z >= 24, (x, y, z) -> shade(brass, 0.85f + hash(x, y, z, 3) * 0.2f));
		// Goggles: brass rings standing off the leather, red glass with a glare, tiny rivets.
		for (int s = -1; s <= 1; s += 2) {
			double cx = C + s * 4.4, cy = 9.6;
			for (int x = -10; x <= 9; x++)
				for (int y = 5; y <= 14; y++) {
					double d = Math.hypot(x - cx, y - cy);
					if (d > 3.3) continue;
					if (d > 2.2) {
						for (int z = 10; z <= 11; z++) v.set(x, y, z, shade(brass, (z == 11 ? 1.0f : 0.78f) + hash(x, y, z, 4) * 0.14f));
					} else {
						boolean glare = (x - cx) * s < -0.4 && y - cy > 0.3 && d < 1.9;
						v.set(x, y, 10, glare ? glass(0xFFFFD9D0, 0xB4) : glass(mix(0xFF8E1218, 0xFF3A0508, (float) (d / 2.2)), 0xD2));
					}
				}
			// rivets at the corners of the hood
			v.set((int) Math.round(C + s * 8), 3, 10, shade(brass, 1.1f));
			v.set((int) Math.round(C + s * 8), 13, 10, shade(brass, 1.1f));
		}
		// Straps with a brass buckle on each side.
		strap(v, 9, 2, 3, (x, y, z) -> shade(0xFF241A16, 0.85f + hash(x, y, z, 5) * 0.25f));
		for (int s = -1; s <= 1; s += 2) {
			int ax = s > 0 ? 10 : -11;
			v.box(ax, 8, 1, ax, 11, 3, (x, y, z) -> (y == 8 || y == 11 || z == 1 || z == 3) ? shade(brass, 0.95f + hash(x, y, z, 6) * 0.12f) : 0);
		}
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-38, 8);
	}

	/** A black leather eye patch over the left eye, stitched round the edge, on a cord tied at the back. */
	public static Model eyePatch() {
		Voxels v = new Voxels();
		int black = 0xFF1E1C24;
		double cx = C + 4.2, cy = 7.3;
		for (int x = 0; x <= 9; x++)
			for (int y = 3; y <= 12; y++) {
				double px = x - cx, py = y - cy;
				// a rounded shield: flat on top, curved underneath
				double d = py > 0 ? Voxels.squircle(px / 3.7, py / 2.6, 4) : Math.hypot(px / 3.7, py / 3.7);
				if (d > 1) continue;
				boolean stitch = d > 0.72 && Math.floorMod(x + y, 2) == 0;
				v.set(x, y, 9, stitch ? 0xFF8A8794 : shade(black, 0.9f + hash(x, y, 9, 1) * 0.3f));
				if (d < 0.6) v.set(x, y, 10, shade(black, 1.05f + hash(x, y, 10, 2) * 0.3f));
			}
		// a small silver cross stitched on the patch
		for (int[] p : new int[][] {{4, 7}, {3, 6}, {5, 8}, {3, 8}, {5, 6}}) v.set(p[0], p[1], 10, 0xFFC9CED6);
		// The cord: up across the brow to the right, round the back, and back along the left side.
		Voxels.Paint cord = (x, y, z) -> shade(black, 0.95f + hash(x, y, z, 3) * 0.35f);
		for (int x = 1; x >= -9; x--) {
			int y = 10 + (int) Math.round((1 - x) * 0.42);
			v.set(x, y, 9, cord.at(x, y, 9));
		}
		for (int z = 9; z >= -10; z--) {
			v.set(-10, 14 - (int) Math.round((9 - z) * 0.2), z, cord.at(-10, 14, z));
			v.set(9, 8 + (int) Math.round((9 - z) * 0.12), z, cord.at(9, 8, z));
		}
		for (int x = -10; x <= 9; x++) v.set(x, 10, -10, cord.at(x, 10, -10));
		v.set(8, 8, 9, cord.at(8, 8, 9));
		// the knot and its two short ends
		v.sphere(C, 10, -11, 1.3, cord);
		v.tube(C - 0.6, 9.5, -11, C - 2.4, 5.5, -11, 0.6, 0.5, cord);
		v.tube(C + 0.6, 9.5, -11, C + 1.6, 6.5, -11, 0.6, 0.5, cord);
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-22, 8);
	}

	/** A gas mask: black rubber, round green-tinted lenses in steel rims, twin filter canisters and a webbing harness. */
	public static Model gasMask() {
		Voxels v = new Voxels();
		int rubber = 0xFF24262C, steel = 0xFF9AA3AE, olive = 0xFF5C6B3A;
		Voxels.Paint skin = (x, y, z) -> shade(rubber, 0.86f + hash(x, y, z, 1) * 0.22f);
		// The facepiece: covers the whole face, bulging over the mouth and nose.
		for (int x = -9; x <= 8; x++)
			for (int y = -1; y <= 14; y++) {
				double px = x - C, py = y - 6.5;
				if (Voxels.squircle(px / 9.2, py / 8.0, 3.4) > 1) continue;
				v.set(x, y, 9, skin.at(x, y, 9));
			}
		v.ellipsoid(C, 3.2, 9.5, 5.2, 4.2, 3.6, (x, y, z) -> z < 9 ? 0 : skin.at(x, y, z));
		// a moulded ridge round the edge of the facepiece
		v.recolor((x, y, z, c) -> z == 9 && (!v.has(x - 1, y, 9) || !v.has(x + 1, y, 9) || !v.has(x, y + 1, 9) || !v.has(x, y - 1, 9)),
			(x, y, z) -> shade(rubber, 1.35f + hash(x, y, z, 2) * 0.2f));
		// Lenses: big round eyepieces, green glass with a glare, steel rims.
		for (int s = -1; s <= 1; s += 2) {
			double cx = C + s * 4.4, cy = 9.8;
			for (int x = -10; x <= 9; x++)
				for (int y = 5; y <= 15; y++) {
					double d = Math.hypot(x - cx, y - cy);
					if (d > 3.6) continue;
					if (d > 2.5) {
						for (int z = 10; z <= 11; z++) v.set(x, y, z, shade(steel, (z == 11 ? 1.0f : 0.72f) + hash(x, y, z, 3) * 0.12f));
					} else {
						boolean glare = (x - cx) * s < -0.3 && y - cy > 0.2 && d < 2.1;
						v.set(x, y, 10, glare ? glass(0xFFE4FFE9, 0xB0) : glass(mix(0xFF3E7A46, 0xFF10301C, (float) (d / 2.5)), 0xC4));
					}
				}
		}
		// The exhale valve in the middle: a steel disc with a slotted cover.
		for (int x = -3; x <= 2; x++)
			for (int y = 1; y <= 6; y++) {
				double d = Math.hypot(x - C, y - 3.5);
				if (d > 2.9) continue;
				v.set(x, y, 13, d > 2.0 ? shade(steel, 0.9f + hash(x, y, 13, 4) * 0.12f) : y % 2 == 0 ? 0xFF14161A : shade(steel, 0.7f));
				v.set(x, y, 12, shade(rubber, 1.1f));
			}
		// Filter canisters: angled down and out from the cheeks, with a hazard band and a vented cap.
		for (int s = -1; s <= 1; s += 2) {
			double ax = C + s * 4.2, ay = 2.6, az = 11.0;
			double bx = C + s * 9.4, by = -1.2, bz = 14.2;
			double len = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
			v.tube(ax, ay, az, bx, by, bz, 3.0, 3.0, (x, y, z) -> {
				if (z < 9) return 0;
				double t = ((x - ax) * (bx - ax) + (y - ay) * (by - ay) + (z - az) * (bz - az)) / (len * len);
				if (t > 0.92) return Math.floorMod(x + y, 2) == 0 ? 0xFF14161A : shade(steel, 0.8f);
				if (t > 0.78) return shade(steel, 0.9f + hash(x, y, z, 5) * 0.14f);
				if (t > 0.5 && t < 0.64) return Math.floorMod((int) Math.floor((x + y + z) / 2.0), 2) == 0 ? 0xFFE9B91E : 0xFF1A1A1E;
				if (t < 0.22) return shade(rubber, 1.2f);
				return shade(olive, 0.88f + hash(x, y, z, 6) * 0.18f);
			});
		}
		// Harness: webbing round the head and a strap over the top.
		Voxels.Paint web = (x, y, z) -> shade(0xFF3C4034, (Math.floorMod(x + y + z, 2) == 0 ? 0.85f : 1.05f));
		strap(v, 9, 2, 3, web);
		strap(v, 2, 2, -2, web);
		for (int z = 9; z >= -10; z--) for (int x = -1; x <= 0; x++) v.set(x, 17, z, web.at(x, 17, z));
		for (int y = 14; y <= 17; y++) for (int x = -1; x <= 0; x++) v.set(x, y, 9, web.at(x, y, 9));
		for (int y = 6; y <= 17; y++) for (int x = -1; x <= 0; x++) v.set(x, y, -10, web.at(x, y, -10));
		// steel buckles where the side straps meet the facepiece
		for (int s = -1; s <= 1; s += 2) {
			int ax = s > 0 ? 9 : -10;
			v.box(ax, 9, 7, ax, 10, 8, (x, y, z) -> shade(steel, 0.95f));
			v.box(ax, 2, 7, ax, 3, 8, (x, y, z) -> shade(steel, 0.95f));
		}
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-30, 8);
	}

	/** A one-piece visor that glows in the Stellar colours, with a bright line that sweeps across it. */
	public static Model stellarVisor() {
		Model m = new Model();
		Voxels v = new Voxels();
		int frame = 0xFF1B1930;
		Voxels.Paint shell = (x, y, z) -> shade(frame, 0.9f + hash(x, y, z, 1) * 0.3f);
		// The glowing band across the eyes, wrapping round to the temples.
		for (int x = -10; x <= 9; x++) {
			double px = x - C;
			float f = (float) ((px + 9.5) / 19.0);
			int top = Math.abs(px) < 2 ? 9 : 10, bottom = Math.abs(px) < 2.6 ? 6 : 5;
			for (int y = bottom - 1; y <= top + 1; y++) {
				boolean edge = y < bottom || y > top;
				int z = Math.abs(px) > 8.6 ? 9 : 10;
				if (edge) {
					v.set(x, y, 9, shell.at(x, y, 9));
					v.set(x, y, z, shell.at(x, y, z));
				} else {
					int c = mix(0xFF8B5CF6, 0xFF22D3EE, f);
					// a brighter core line along the middle
					v.set(x, y, 9, glow(shade(c, y == 7 || y == 8 ? 1.15f : 0.82f)));
				}
			}
		}
		// Side arms: dark, with a small glowing emitter at each temple and a ridge back to the ear.
		for (int s = -1; s <= 1; s += 2) {
			int ax = s > 0 ? 9 : -10;
			for (int z = 9; z >= -4; z--) {
				int h = z > 4 ? 3 : z > 0 ? 2 : 1;
				for (int k = 0; k < h; k++) v.set(ax, 6 + k + (h == 1 ? 1 : 0), z, shell.at(ax, 7 + k, z));
			}
			v.set(ax, 7, 6, glow(s > 0 ? 0xFF22D3EE : 0xFF8B5CF6));
			v.set(ax, 7, 5, glow(s > 0 ? 0xFF22D3EE : 0xFF8B5CF6));
			v.set(ax, 8, 3, shade(0xFF6E6A8E, 1.0f));
			for (int k = 0; k <= 2; k++) v.set(ax, 6 - k, -4, shell.at(ax, 6 - k, -4));
		}
		// nose rest
		v.box(-1, 4, 9, 0, 5, 9, shell);
		m.part(v, Anchor.HEAD);
		// The scan line: a thin white bar that glides from side to side, just proud of the glass.
		Voxels scan = new Voxels();
		scan.box(-1, 6, 0, 1, 9, 0, (x, y, z) -> x == 0 ? glow(0xFFFFFFFF) : glow(0xFFD9F7FF));
		m.part(scan, Anchor.HEAD).at(-0.25f, 0, 5.02f).scale(1f).motion((mm, t, move) -> {
			float u = (float) Math.sin(t * 0.07);
			mm.translate(u * 3.4f, 0, 0);
		});
		return m.icon(-26, 8);
	}
}
