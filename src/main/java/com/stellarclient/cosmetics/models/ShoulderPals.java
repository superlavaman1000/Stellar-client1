package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.models.PetKit.C;
import static com.stellarclient.cosmetics.models.PetKit.blink;
import static com.stellarclient.cosmetics.models.PetKit.coat;
import static com.stellarclient.cosmetics.models.PetKit.front;
import static com.stellarclient.cosmetics.models.PetKit.lid;
import static com.stellarclient.cosmetics.models.PetKit.pivot;
import static com.stellarclient.cosmetics.models.PetKit.squash;
import static com.stellarclient.cosmetics.models.PetKit.wave;
import static com.stellarclient.cosmetics.models.ShoulderPets.PX;
import static com.stellarclient.cosmetics.models.ShoulderPets.PY;
import static com.stellarclient.cosmetics.models.ShoulderPets.PZ;
import static com.stellarclient.cosmetics.models.ShoulderPets.key;
import static com.stellarclient.cosmetics.models.ShoulderPets.window;
import static com.stellarclient.cosmetics.voxel.Voxels.glass;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Model.Anchor;
import com.stellarclient.cosmetics.voxel.Voxels;

/**
 * More pets that sit on your left shoulder (see {@link ShoulderPets} for how they're seated and how the
 * renderer moves them for a real parrot, armour, swimming and gliding). Each is built around the spot its
 * feet rest on, facing forward (+z) like you, and keeps busy through a loop of small moves.
 */
public final class ShoulderPals {
	private ShoulderPals() {
	}

	static Model.Part part(Model m, Voxels v) {
		return m.part(v, Anchor.BODY).at(PX, PY, PZ);
	}

	/** Head poses shared by the furry ones, {tick, ease, yaw, pitch, roll}: looks to each side, a tilt, a glance up. */
	private static final float[][] LOOKS = {
		{0, 8, 0, 0, 0},
		{26, 7, 26, 0, 6},
		{58, 6, 26, -8, 14},
		{84, 8, -4, 0, 0},
		{112, 7, -30, 4, -8},
		{150, 8, 0, -10, 0},
		{178, 6, 12, 0, -14},
		{210, 9, 0, 0, 0},
	};

	// ---- the axolotl ----

	/** A pink axolotl draped over your shoulder: feathery gills that wave, a finned tail that sways, and a permanent smile. */
	public static Model axolotl() {
		int pink = 0xFFFFA6C6, pale = 0xFFFFD3E2, gill = 0xFFE2508E, ink = 0xFF2A1420;
		Voxels.Paint skin = (x, y, z) -> shade(y <= 1 ? pale : hash(x, y, z, 1) > 0.9f ? mix(pink, gill, 0.35f) : pink, 0.95f + hash(x, y, z, 2) * 0.07f);
		Voxels body = new Voxels();
		body.ellipsoid(C, 2.2, -1.4, 2.6, 2.1, 4.4, skin);
		// four stubby legs with little toes, splayed on the shoulder
		for (int s = -1; s <= 1; s += 2) {
			for (int k = 0; k < 2; k++) {
				double z = k == 0 ? 1.2 : -3.8;
				body.tube(C + s * 2.0, 1.4, z, C + s * 3.9, 0.3, z + 0.8, 0.8, 0.6, skin);
				body.set((int) Math.round(C + s * 4.4), 0, (int) Math.round(z + 1.6), pale);
				body.set((int) Math.round(C + s * 4.4), 0, (int) Math.round(z + 0.2), pale);
			}
		}
		// The head: broad and flat, wide-set eyes, a long smile.
		Voxels head = new Voxels();
		head.ellipsoid(C, 3.0, 3.8, 3.5, 2.3, 2.7, skin);
		for (int x = -3; x <= 2; x++) front(head, x, 2, shade(gill, 0.8f));
		front(head, -4, 3, shade(gill, 0.8f));
		front(head, 3, 3, shade(gill, 0.8f));
		front(head, -3, 4, ink);
		front(head, 2, 4, ink);
		front(head, -4, 2, 0xFFFF7FA8);
		front(head, 3, 2, 0xFFFF7FA8);
		Voxels lids = new Voxels();
		for (int ex : new int[] {-3, 2}) {
			Integer z = PetKit.frontZ(head, ex, 4);
			if (z != null) lids.set(ex, 4, z + 1, shade(pink, 0.9f));
		}
		// Gills: three feathery stalks on each side of the head, deep pink with frilled edges.
		Voxels[] gills = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels g = new Voxels();
			double[][] ends = {{4.6, 6.4, 2.6}, {5.8, 4.2, 1.8}, {5.2, 1.8, 1.4}};
			for (double[] e : ends) {
				double bx = C + s * 2.6, by = 3.4, bz = 2.6;
				double ex = C + s * e[0], ey = e[1], ez = e[2];
				g.tube(bx, by, bz, ex, ey, ez, 0.6, 0.45, (x, y, z) -> shade(gill, 0.95f + hash(x, y, z, 3) * 0.1f));
				for (int k = 1; k <= 3; k++) {
					double u = k / 3.0;
					int x = (int) Math.round(bx + (ex - bx) * u), y = (int) Math.round(by + (ey - by) * u), z = (int) Math.round(bz + (ez - bz) * u);
					g.set(x, y, z - 1, shade(0xFFFF7FB4, 1.0f));
					g.set(x, y + 1, z, shade(0xFFFF7FB4, 1.06f));
				}
			}
			gills[i] = g;
		}
		// The tail: a tapering body with a see-through fin along the top, hanging down behind the shoulder.
		Voxels tail = new Voxels();
		tail.sweep(u -> new double[] {C + 1.2 * Math.sin(u * 2.6), 2.2 - 6.5 * u * u, -5.2 - 5.5 * u + 1.5 * u * u}, u -> 1.7 * (1 - u) + 0.5, 40, (u, x, y, z) -> skin.at(x, y + 2, z));
		for (int k = 0; k <= 30; k++) {
			double u = k / 30.0;
			int x = (int) Math.round(C + 1.2 * Math.sin(u * 2.6)), z = (int) Math.round(-5.2 - 5.5 * u + 1.5 * u * u);
			int y = (int) Math.round(2.2 - 6.5 * u * u + 1.7 * (1 - u) + 1.2);
			for (int d = 0; d <= 1; d++) if (!tail.has(x, y + d, z)) tail.set(x, y + d, z, glass(0xFFFF8FBE, 0xB4));
		}
		body.box(-1, 4, -4, 0, 4, 1, glass(0xFFFF8FBE, 0xB4));

		Model m = new Model();
		Model.Motion breathe = (mm, t, move) -> squash(mm, C, 0, -1, 1 + 0.02f * wave(t, 50, 0), 1 + 0.04f * wave(t, 50, 0), 1);
		Model.Motion look = (mm, t, move) -> pivot(mm, C, 2.4, 1.6, key(LOOKS, t, 0) * 0.6, key(LOOKS, t, 1) * 0.7, key(LOOKS, t, 2));
		part(m, body).motion(breathe);
		part(m, head).motion(look).riding((mm, t, ride) -> pivot(mm, C, 2.4, 1.6, 0, 30 * ride, 0));
		part(m, lids).motion((mm, t, move) -> {
			look.apply(mm, t, move);
			lid(mm, blink(t, 46, 132, 140, 222), C, 4, 2);
		});
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			part(m, gills[i]).motion((mm, t, move) -> {
				look.apply(mm, t, move);
				pivot(mm, C + s * 2.6, 3.4, 2.6, s * (wave(t, 34, s) * 12 - 22 * move), wave(t, 52, 0) * 6, s * wave(t, 41, 1) * 9);
			});
		}
		part(m, tail).motion((mm, t, move) -> pivot(mm, C, 2.2, -5.2, wave(t, 64, 0) * 16 + wave(t, 27, 1) * 5, -18 * move, 0))
			.riding((mm, t, ride) -> pivot(mm, C, 2.2, -5.2, 0, 50 * ride, 0));
		m.shoulder(PX, PY, PZ);
		return m.icon(-38, 16);
	}

	// ---- the red panda ----

	/** A red panda sitting on your shoulder: a white-masked face that looks about, twitching ears, and a thick ringed tail swishing down your back. */
	public static Model redPanda() {
		int rust = 0xFFC9572A, deep = 0xFFA03F1E, dark = 0xFF2E1C18, white = 0xFFFBF3E8, cream = 0xFFF0C08A, ink = 0xFF120C0A;
		Voxels body = new Voxels();
		// Sitting up: rust back, dark belly and legs.
		body.ellipsoid(C, 3.8, -0.6, 2.9, 3.8, 3.0, (x, y, z) -> shade(z >= 2 && Math.abs(x - C) <= 1.6 && y <= 4 ? dark : y >= 4 ? rust : deep, 0.93f + hash(x, y, z, 1) * 0.12f));
		for (int s = -1; s <= 1; s += 2) {
			body.ellipsoid(C + s * 2.0, 1.0, 1.6, 1.2, 1.1, 1.9, coat(dark, 0.14f, 2));
		}
		// The head: rust, with white brows, cheeks and muzzle, and rust tear-marks from the eyes.
		Voxels head = new Voxels();
		head.ellipsoid(C, 9.2, 0.8, 3.5, 2.9, 2.9, (x, y, z) -> {
			double ax = Math.abs(x - C);
			boolean face = z >= 1;
			boolean cheek = face && y <= 8 && ax >= 2.0;
			boolean brow = face && y == 11 && ax >= 1 && ax <= 2.6;
			boolean tear = false;
			int c = cheek || brow ? white : tear ? deep : rust;
			return shade(c, 0.94f + hash(x, y, z, 3) * 0.1f);
		});
		head.ellipsoid(C, 8.0, 3.4, 2.1, 1.5, 1.2, coat(white, 0.06f, 4));
		front(head, -1, 9, ink);
		front(head, 0, 9, ink);
		Voxels lids = HeadPets.eyes(head, -3, 2, 10, ink, shade(rust, 0.95f));
		front(head, -3, 10, 0xFFFFFFFF);
		front(head, 2, 10, 0xFFFFFFFF);
		Voxels[] ears = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels e = new Voxels();
			e.tube(C + s * 2.6, 11, 0.4, C + s * 3.4, 12.8, 0.2, 1.7, 1.0, (x, y, z) -> z >= 1 ? shade(white, 0.97f) : shade(rust, 0.92f + hash(x, y, z, 5) * 0.1f));
			front(e, (int) Math.round(C + s * 3.0), 12, shade(dark, 1.3f));
			ears[i] = e;
		}
		// The tail: thick, ringed rust and cream, dark at the tip, hanging down behind the shoulder.
		Voxels tail = new Voxels();
		tail.sweep(u -> new double[] {C + 1.6 * Math.sin(u * 2.4), 2.2 - 11 * u + 1.5 * u * u, -3.2 - 3.4 * Math.sin(u * Math.PI * 0.8)}, u -> 1.5 + 0.9 * Math.sin(Math.PI * Math.min(1, u * 1.2)), 60,
			(u, x, y, z) -> shade(u > 0.9 ? dark : Math.floorMod((int) (u * 11), 2) == 0 ? rust : cream, 0.93f + hash(x, y, z, 6) * 0.12f));

		Model m = new Model();
		Model.Motion sit = (mm, t, move) -> {
			squash(mm, C, 0, C, 1 + 0.015f * wave(t, 52, 0), 1 + 0.03f * wave(t, 52, 0), 1);
			mm.rotateX(ShoulderPets.rad(7 * move));
		};
		Model.Motion look = (mm, t, move) -> {
			sit.apply(mm, t, move);
			pivot(mm, C, 7, 0.4, key(LOOKS, t, 0), key(LOOKS, t, 1), key(LOOKS, t, 2));
		};
		part(m, body).motion(sit);
		part(m, head).motion(look).riding((mm, t, ride) -> pivot(mm, C, 7, 0.4, 0, 40 * ride, 0));
		part(m, lids).motion((mm, t, move) -> {
			look.apply(mm, t, move);
			lid(mm, blink(t, 40, 100, 164, 172), C, 10, 1);
		}).riding((mm, t, ride) -> pivot(mm, C, 7, 0.4, 0, 40 * ride, 0));
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			float[] twitches = s > 0 ? new float[] {30, 122, 200} : new float[] {74, 160};
			part(m, ears[i]).motion((mm, t, move) -> {
				look.apply(mm, t, move);
				float flick = 0;
				for (float start : twitches) {
					float u = window(t, start, 9);
					if (u >= 0) flick = (float) (Math.sin(u * Math.PI * 2) * 24 * (1 - u * 0.5));
				}
				pivot(mm, C + s * 2.6, 11, 0.6, 0, 0, s * flick);
			}).riding((mm, t, ride) -> pivot(mm, C, 7, 0.4, 0, 40 * ride, 0));
		}
		part(m, tail).motion((mm, t, move) -> pivot(mm, C, 2.2, -3.2, wave(t, 72, 0) * 14 + wave(t, 31, 1) * 4, -16 * move + wave(t, 90, 0) * 4, wave(t, 72, 1.2f) * 6))
			.riding((mm, t, ride) -> pivot(mm, C, 2.2, -3.2, 0, 60 * ride, 0));
		m.shoulder(PX, PY, PZ);
		return m.icon(-34, 10);
	}

	// ---- the bat ----

	/** A small fruit bat perched on your shoulder: enormous ears, shiny eyes, tiny fangs, and leathery wings it stretches wide now and then. */
	public static Model bat() {
		int fur = 0xFF5A4670, furDark = 0xFF3C2E50, chest = 0xFFB89A8A, skin = 0xFF8A5A84, ink = 0xFF0E0A14;
		Voxels body = new Voxels();
		body.ellipsoid(C, 3.4, C, 2.4, 3.3, 2.3, (x, y, z) -> shade(z >= 1 && Math.abs(x - C) <= 1.6 && y <= 5 ? chest : fur, 0.92f + hash(x, y, z, 1) * 0.14f));
		for (int s = -1; s <= 1; s += 2) {
			body.box(s < 0 ? -2 : 1, 0, -1, s < 0 ? -2 : 1, 0, 1, shade(skin, 0.8f));
			body.set(s < 0 ? -2 : 1, 0, 2, shade(skin, 0.6f));
		}
		Voxels head = new Voxels();
		head.ellipsoid(C, 8.0, 0.6, 2.9, 2.6, 2.6, coat(fur, 0.14f, 2));
		head.ellipsoid(C, 7.2, 2.9, 1.4, 1.1, 1.0, coat(chest, 0.08f, 3));
		front(head, -1, 8, shade(skin, 0.7f));
		front(head, 0, 8, shade(skin, 0.7f));
		front(head, -2, 6, 0xFFFFFFFF);
		front(head, 1, 6, 0xFFFFFFFF);
		Voxels lids = HeadPets.eyes(head, -3, 2, 9, ink, shade(fur, 0.95f));
		front(head, -3, 9, 0xFFFFFFFF);
		front(head, 2, 9, 0xFFFFFFFF);
		for (int ex : new int[] {-3, 2}) {
			Integer z = PetKit.frontZ(head, ex, 8);
			if (z != null) head.set(ex + (ex < 0 ? 1 : -1), 9, z, ink);
		}
		// Ears: tall and pointed, pink inside.
		Voxels[] ears = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels e = new Voxels();
			e.tube(C + s * 1.9, 9.8, 0.4, C + s * 3.6, 15, -0.2, 1.7, 0.3, coat(furDark, 0.12f, 4));
			for (int y = 11; y <= 13; y++) front(e, (int) Math.round(C + s * (2.0 + (y - 10) * 0.33)), y, 0xFFE08AA8);
			ears[i] = e;
		}
		// Wings: a leathery sheet with three finger bones, folded down each side; they open out sideways.
		Voxels[] wings = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels w = new Voxels();
			int x = s < 0 ? -4 : 3;
			for (int y = -3; y <= 6; y++) {
				for (int z = -4; z <= 2; z++) {
					// a scalloped bottom edge between the fingers
					double bottom = -3 + Math.abs(Math.sin((z + 4) * Math.PI / 3)) * 2.2 + (z + 4) * 0.25;
					if (y < bottom || y > 6 - Math.max(0, -z - 1) * 0.6) continue;
					boolean bone = Math.floorMod(z + 4, 3) == 0 || y == 6;
					w.set(x, y, z, shade(bone ? furDark : skin, 0.92f + hash(x, y, z, 5) * 0.12f));
				}
			}
			w.set(x, 7, 1, 0xFFE8E0D0); // the thumb claw
			wings[i] = w;
		}

		Model m = new Model();
		Model.Motion sit = (mm, t, move) -> mm.rotateX(ShoulderPets.rad(8 * move)).translate(0, 0.05f * wave(t, 44, 0), 0);
		Model.Motion look = (mm, t, move) -> {
			sit.apply(mm, t, move);
			pivot(mm, C, 6, 0.4, key(LOOKS, t, 0) * 1.2, key(LOOKS, t, 1), key(LOOKS, t, 2) * 1.5);
		};
		part(m, body).motion(sit);
		part(m, head).motion(look);
		part(m, lids).motion((mm, t, move) -> {
			look.apply(mm, t, move);
			lid(mm, blink(t, 64, 124, 206), C, 9, 1);
		});
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			part(m, ears[i]).motion((mm, t, move) -> {
				look.apply(mm, t, move);
				// the ears swivel one after the other, listening
				pivot(mm, C + s * 1.9, 9.8, 0.4, s * Math.max(0, wave(t, 60, s * 1.5f)) * 22, 0, s * wave(t, 37, s) * 5);
			});
			part(m, wings[i]).motion((mm, t, move) -> {
				sit.apply(mm, t, move);
				// a big stretch, a shake, and folded again
				float u = Math.max(window(t, 90, 44), window(t, 190, 20) * 0.5f);
				float open = u < 0 ? 0 : (float) (Math.sin(Math.PI * Math.min(1, u * 1.1)) * (74 + 8 * Math.sin(u * Math.PI * 9)));
				pivot(mm, C + s * 2.4, 6, 0, 0, 0, s * (open + 20 * move + 4));
			}).riding((mm, t, ride) -> pivot(mm, C + s * 2.4, 6, 0, 0, 0, s * 50 * ride));
		}
		m.shoulder(PX, PY, PZ);
		return m.icon(-28, 8).iconTime(104);
	}

	// ---- the crow ----

	/** Head poses, {tick, ease, yaw, pitch, roll}: sharp, clever looks, and two caws with the beak thrown up. */
	private static final float[][] CROW_HEAD = {
		{0, 4, 0, 0, 0},
		{20, 3, 36, 0, 0},
		{44, 3, 36, 6, 22},
		{66, 4, -10, 0, 0},
		{90, 3, -40, 4, -18},
		{118, 4, 0, 0, 0},
		{140, 3, 0, -30, 0},
		{148, 3, 0, 6, 0},
		{156, 3, 0, -30, 0},
		{164, 4, 0, 0, 0},
		{196, 3, 22, 10, 12},
		{220, 5, 0, 0, 0},
	};

	/** A glossy black crow on your shoulder, a gold ring in its beak: sharp looks, a shrug of the wings, and a flick of the tail. */
	public static Model crow() {
		int black = 0xFF282A3A, sheenBlue = 0xFF2C3A6E, sheenViolet = 0xFF4A2F6E, beak = 0xFF2E2F38, gold = 0xFFF2C24A;
		Voxels.Paint feathers = (x, y, z) -> {
			float n = hash(x, y, z, 1);
			// an oily sheen: blue on the back, violet on the head and chest, catching the light here and there
			int c = n > 0.7f ? (z < 0 ? sheenBlue : sheenViolet) : Math.floorMod(y + (Math.floorMod(x, 2) == 0 ? 0 : 1), 3) == 0 ? shade(black, 0.8f) : black;
			return shade(c, 0.95f + hash(x, y, z, 2) * 0.1f);
		};
		Voxels body = new Voxels();
		body.ellipsoid(C, 4.4, -0.8, 2.8, 3.8, 3.2, feathers);
		body.ellipsoid(C, 7.4, 0.2, 2.4, 2.4, 2.4, feathers);
		for (int fx : new int[] {-2, 1}) {
			body.box(fx, 0, -1, fx, 1, 0, 0xFF3A3A44);
			body.box(fx, 0, 1, fx, 0, 2, 0xFF3A3A44);
			body.set(fx, 0, -2, 0xFF22222A);
		}
		Voxels head = new Voxels();
		head.ellipsoid(C, 11.0, 0.8, 2.7, 2.5, 2.7, feathers);
		// a strong, slightly hooked beak, with a gold ring held in its tip
		head.sweep(u -> new double[] {C, 10.8 - 1.0 * u * u, 3.2 + 3.6 * u}, u -> 1.1 * (1 - u) + 0.45, 24, (u, x, y, z) -> shade(beak, y >= 11 ? 1.25f : 0.9f));
		head.torus(C, 8.6, 6.6, 1.5, 0.55, (x, y, z) -> 0);
		for (int a = 0; a < 16; a++) {
			double an = Math.PI * 2 * a / 16;
			head.set((int) Math.floor(C + Math.cos(an) * 1.0 + 0.5), (int) Math.round(8.6 + Math.sin(an) * 1.0), 7, PetKit.sq(Math.sin(an * 2)) > 0.7 ? 0xFFFFE89A : gold);
		}
		// pale, watchful eyes on the sides
		Voxels lids = new Voxels();
		for (int s = -1; s <= 1; s += 2) {
			Integer x = ShoulderPets.side(head, s, 11, 2);
			if (x == null) continue;
			head.set(x, 11, 2, 0xFF0A0A10);
			head.set(x, 12, 2, 0xFFBFD4F2);
			head.set(x, 11, 1, 0xFFBFD4F2);
			lids.set(x + s, 11, 2, shade(black, 1.4f));
			lids.set(x + s, 12, 2, shade(black, 1.4f));
			lids.set(x + s, 11, 1, shade(black, 1.4f));
		}
		Voxels[] wings = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels w = new Voxels();
			for (int y = 0; y <= 8; y++) {
				for (int z = -7; z <= 2; z++) {
					double u = (8 - y) / 8.0;
					if (z > 2 - u * 1.5 || z < -2.5 - u * 4.5 || y < 1 - (z + 7) * 0.0 && z > -3) continue;
					Integer edge = ShoulderPets.side(body, s, Math.max(1, y), Math.max(-3, z));
					int x = edge == null ? (s < 0 ? -3 : 2) : edge;
					boolean bar = Math.floorMod(z + y, 3) == 0;
					w.set(x + s, y, z, shade(u > 0.5 && bar ? sheenBlue : bar ? shade(black, 0.75f) : black, 0.95f + hash(y, z, s, 3) * 0.1f));
				}
			}
			wings[i] = w;
		}
		Voxels tail = new Voxels();
		for (int k = 0; k <= 9; k++) {
			int half = k < 7 ? 2 : 1;
			for (int x = -1 - half; x <= half; x++) {
				int y = (int) Math.round(2.4 - k * 0.62), z = -4 - (int) Math.round(k * 0.72);
				tail.set(x, y, z, shade(Math.floorMod(x, 2) == 0 ? black : shade(black, 0.78f), 0.95f + hash(x, y, z, 4) * 0.1f));
				tail.set(x, y - 1, z, shade(black, 0.7f));
			}
		}

		Model m = new Model();
		Model.Motion perch = (mm, t, move) -> mm.rotateX(ShoulderPets.rad(9 * move)).rotateZ(ShoulderPets.rad(wave(t, 110, 0) * 1.5));
		Model.Motion look = (mm, t, move) -> {
			perch.apply(mm, t, move);
			pivot(mm, C, 9, 0.4, key(CROW_HEAD, t, 0), key(CROW_HEAD, t, 1), key(CROW_HEAD, t, 2));
		};
		part(m, body).motion(perch);
		part(m, head).motion(look).riding((mm, t, ride) -> pivot(mm, C, 9, 0.4, 0, 40 * ride, 0));
		part(m, lids).motion((mm, t, move) -> {
			look.apply(mm, t, move);
			float shut = blink(t, 56, 128, 208);
			if (shut <= 0.03f) mm.translate(PetKit.px(C), PetKit.px(11), PetKit.px(1)).scale(0.001f);
		});
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			part(m, wings[i]).motion((mm, t, move) -> {
				perch.apply(mm, t, move);
				float u = Math.max(window(t, 70, 18), window(t, 168, 22));
				float shrug = u < 0 ? 0 : (float) (Math.sin(Math.PI * u) * (30 + 16 * Math.sin(u * Math.PI * 6)));
				pivot(mm, C + s * 2.2, 8, 0, 0, 0, s * (shrug + 14 * move));
			}).riding((mm, t, ride) -> pivot(mm, C + s * 2.2, 8, 0, 0, 0, s * 26 * ride));
		}
		part(m, tail).motion((mm, t, move) -> {
			perch.apply(mm, t, move);
			float u = Math.max(window(t, 88, 14), window(t, 190, 14));
			float flick = u < 0 ? 0 : (float) (Math.sin(u * Math.PI * 4) * 16 * (1 - u));
			pivot(mm, C, 2.4, -3.6, wave(t, 80, 0) * 4 + flick, 10 * move - Math.abs(flick) * 0.6, 0);
		}).riding((mm, t, ride) -> pivot(mm, C, 2.4, -3.6, 0, 55 * ride, 0));
		m.shoulder(PX, PY, PZ);
		return m.icon(-36, 10);
	}
}
