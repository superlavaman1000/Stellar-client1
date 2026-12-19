package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.models.PetKit.C;
import static com.stellarclient.cosmetics.models.PetKit.blink;
import static com.stellarclient.cosmetics.models.PetKit.coat;
import static com.stellarclient.cosmetics.models.PetKit.ease;
import static com.stellarclient.cosmetics.models.PetKit.front;
import static com.stellarclient.cosmetics.models.PetKit.frontZ;
import static com.stellarclient.cosmetics.models.PetKit.lid;
import static com.stellarclient.cosmetics.models.PetKit.pivot;
import static com.stellarclient.cosmetics.models.PetKit.px;
import static com.stellarclient.cosmetics.models.PetKit.sq;
import static com.stellarclient.cosmetics.models.PetKit.squash;
import static com.stellarclient.cosmetics.models.PetKit.wave;
import static com.stellarclient.cosmetics.models.ShoulderPets.blob;
import static com.stellarclient.cosmetics.models.ShoulderPets.key;
import static com.stellarclient.cosmetics.models.ShoulderPets.rad;
import static com.stellarclient.cosmetics.models.ShoulderPets.side;
import static com.stellarclient.cosmetics.models.ShoulderPets.window;
import static com.stellarclient.cosmetics.voxel.Voxels.glass;
import static com.stellarclient.cosmetics.voxel.Voxels.glow;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Model.Anchor;
import com.stellarclient.cosmetics.voxel.Voxels;
import org.joml.Matrix4f;

/**
 * Companions that hover in the air beside you and drift after you on their own (see PetFollowers): they lag
 * a little when you dash off and lean into their flight. Each is built around the spot it hovers at
 * ({@link #HX}, {@link #HY}, {@link #HZ}, its underside at y = 0) facing forward (+z) like you; in menus and
 * the launcher, where nobody moves, it floats right there.
 */
public final class Floaters {
	/** Where a hovering companion floats: beside the left shoulder (pixels, whole model). */
	static final float HX = 13, HY = 3.5f, HZ = -3;

	private Floaters() {
	}

	/** A part of a hovering companion, at the hover spot. */
	static Model.Part part(Model m, Voxels v, float scale) {
		return m.part(v, Anchor.ROOT).at(HX, HY, HZ).scale(scale);
	}

	// ---- the scout drone ----

	/** Where the camera eye looks, {tick, ease, yaw, pitch}: quick mechanical glances, then a held stare. */
	private static final float[][] DRONE_EYE = {
		{0, 5, 0, 0},
		{22, 4, 24, 4},
		{52, 4, 24, -10},
		{70, 5, -20, 0},
		{104, 4, -26, 8},
		{126, 6, 0, 0},
		{170, 4, 14, -6},
		{196, 5, -8, 6},
		{218, 6, 0, 0},
	};

	/** The drone's hover: a slight rise and fall and a slow rock, the hum of four rotors holding it up. */
	static void droneBody(Matrix4f m, float t, float move) {
		m.translate(0, wave(t, 58, 0) * 0.3f + wave(t, 7, 0) * 0.03f, 0);
		pivot(m, C, 5, C, 0, wave(t, 90, 1) * 2.2, wave(t, 70, 0) * 2.6);
	}

	/** A little four-rotor scout drone: a camera eye that looks about, spinning rotors and a blinking beacon. */
	public static Model drone() {
		final float scale = 1.1f;
		int hull = 0xFF3B4254, plate = 0xFF5F6B88, dark = 0xFF1C202B, cyan = 0xFF5CE1FF, amber = 0xFFFFB648;
		Voxels body = new Voxels();
		// The pod: boxy, a lighter armour plate on top with a seam under it, darker underneath.
		blob(body, C, 5, C, 4.0, 3.0, 5.0, 3, (x, y, z) -> {
			int c = y >= 7 ? plate : y == 6 ? dark : y <= 3 ? shade(hull, 0.8f) : hull;
			if (y >= 7 && (Math.floorMod(z, 4) == 0 || x == -1 || x == 0)) c = shade(plate, 0.88f); // panel lines
			return shade(c, 0.95f + hash(x, y, z, 1) * 0.08f);
		});
		// A glowing stripe down each side, and cooling slits across the back.
		for (int s = -1; s <= 1; s += 2) {
			for (int z = -3; z <= 2; z++) {
				Integer x = side(body, s, 5, z);
				if (x != null) body.set(x, 5, z, glow(z == 2 ? 0xFFFFFFFF : cyan));
			}
		}
		for (int x = -3; x <= 2; x += 2) {
			for (int y = 4; y <= 5; y++) {
				for (int z = -8; z <= 0; z++) {
					if (body.has(x, y, z)) {
						body.set(x, y, z, 0xFF0C0E14);
						break;
					}
				}
			}
		}
		// A sensor dome and an aerial on top.
		body.ellipsoid(C, 8.4, -1.5, 1.9, 1.5, 1.9, (x, y, z) -> y <= 8 ? 0 : shade(0xFF8F9BB8, 0.92f + hash(x, y, z, 2) * 0.1f));
		body.tube(2, 8, -3, 3, 13, -4, 0.45, 0.4, (x, y, z) -> shade(dark, 1.2f));
		// The camera housing on the nose: a dark collar the eye sits in.
		body.ellipsoid(C, 4.6, 4.2, 2.9, 2.6, 1.6, (x, y, z) -> shade(dark, 0.95f + hash(x, y, z, 3) * 0.2f));
		// Four arms to the motors, each in a guard ring with a strut across it, and a running light under it.
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				double mx = C + sx * 7, mz = C + sz * 6.5;
				body.tube(C + sx * 2.5, 5.4, C + sz * 3, mx, 6, mz, 0.95, 0.8, (x, y, z) -> shade(plate, 0.85f + hash(x, y, z, 4) * 0.1f));
				body.tube(mx - 3.4, 7, mz, mx + 3.4, 7, mz, 0.4, 0.4, (x, y, z) -> shade(dark, 1.15f));
				body.column(mx, mz, 5, 8, 1.5, 1.5, (x, y, z) -> shade(y == 8 ? 0xFF8F9BB8 : dark, 1 + hash(x, y, z, 5) * 0.2f));
				body.torus(mx, 8, mz, 3.5, 0.6, (x, y, z) -> shade(hull, 1.0f + hash(x, y, z, 6) * 0.14f));
				int light = glow(sz > 0 ? 0xFF7CFF9A : 0xFFFF5A5A);
				for (int x = (int) Math.floor(mx); x <= (int) Math.ceil(mx); x++)
					for (int z = (int) Math.floor(mz); z <= (int) Math.ceil(mz); z++) body.set(x, 4, z, light);
			}
		}
		// Landing skids on four short legs, and a lamp on the belly.
		for (int s = -1; s <= 1; s += 2) {
			double sx = C + s * 3;
			body.tube(sx, 0, -4.5, sx, 0, 3.5, 0.5, 0.5, (x, y, z) -> shade(dark, 1.3f));
			body.set((int) Math.round(sx), 0, 4, shade(plate, 1.1f));
			body.set((int) Math.round(sx), 0, -5, shade(plate, 1.1f));
			for (int z = -3; z <= 2; z += 5) body.tube(C + s * 2.2, 2.5, z, sx, 0.5, z, 0.45, 0.45, (x, y, z2) -> shade(dark, 1.3f));
		}
		body.box(-1, 1, -1, 0, 1, 0, glow(amber));

		// The eye: a dark ball with a glowing iris ring and a pupil with a glint. It swivels in its collar.
		Voxels eye = new Voxels();
		eye.sphere(C, 4.6, 5.0, 2.0, (x, y, z) -> {
			double d = Math.hypot(x - C, y - 4.6);
			if (z < 6) return shade(0xFF10131B, 1f);
			if (d <= 0.8) return x == 0 && y == 5 ? 0xFFFFFFFF : 0xFF06121A;
			return d <= 1.7 ? glow(mix(0xFFB8F4FF, cyan, (float) (d / 1.7))) : 0xFF10131B;
		});

		// The beacon at the tip of the aerial.
		Voxels beacon = new Voxels();
		beacon.box(3, 13, -4, 3, 14, -4, glow(0xFFFF4E4E));

		Model m = new Model();
		part(m, body, scale).motion(Floaters::droneBody);
		part(m, eye, scale).motion((mm, t, move) -> {
			droneBody(mm, t, move);
			pivot(mm, C, 4.6, 4.0, key(DRONE_EYE, t, 0), key(DRONE_EYE, t, 1), 0);
		});
		part(m, beacon, scale).motion((mm, t, move) -> {
			droneBody(mm, t, move);
			// two short flashes, then dark
			float u = t % 40;
			boolean on = u < 3 || u >= 7 && u < 10;
			squash(mm, 3, 13.5, -4, on ? 1 : 0.001f, on ? 1 : 0.001f, on ? 1 : 0.001f);
		});
		// Rotors: two crossed blades and the blur they make, spinning opposite ways on neighbouring arms.
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				double mx = C + sx * 7, mz = C + sz * 6.5;
				int x0 = (int) Math.floor(mx), z0 = (int) Math.floor(mz);
				Voxels rotor = new Voxels();
				for (int dx = -3; dx <= 4; dx++) {
					for (int dz = -3; dz <= 4; dz++) {
						double d = Math.hypot(dx - 0.5, dz - 0.5);
						boolean hub = dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1;
						boolean blade = (dx >= 0 && dx <= 1 || dz >= 0 && dz <= 1) && d <= 2.9;
						if (hub) rotor.set(x0 + dx, 9, z0 + dz, 0xFF2A2F3C);
						else if (blade) rotor.set(x0 + dx, 9, z0 + dz, glass(0xFFE4ECF8, 0xB4));
						else if (d <= 2.9) rotor.set(x0 + dx, 9, z0 + dz, glass(0xFFDCE6F4, 0x34));
					}
				}
				int dir = sx * sz;
				part(m, rotor, scale).motion((mm, t, move) -> {
					droneBody(mm, t, move);
					mm.translate(px(mx), 0, px(mz)).rotateY(rad(dir * t * (52 + 20 * move))).translate(-px(mx), 0, -px(mz));
				});
			}
		}
		m.floating(HX, HY, HZ);
		return m.icon(-32, 20);
	}

	// ---- the wisp ----

	/** The wisp's body: it swells and settles like a breath. */
	static void wispBody(Matrix4f m, float t, float move) {
		m.translate(0, wave(t, 64, 0) * 0.7f, 0);
		float b = wave(t, 36, 0);
		squash(m, C, 5, C, 1 + 0.035f * b, 1 - 0.045f * b, 1 + 0.035f * b);
	}

	/** A will-o'-the-wisp: a glowing heart in a cool flame, with a flickering tip and three motes circling it. */
	public static Model wisp() {
		final float scale = 1.15f;
		int core = 0xFFF4FFFC, mid = 0xFF9CF7E4, outer = 0xFF37C6D9, deep = 0xFF2A7FC4, ink = 0xFF0E2A4A;
		Voxels.Paint heart = (x, y, z) -> glow(mix(core, mid, (float) (Math.sqrt(sq(x - C) + sq(y - 5.2) + sq(z - C)) / 3.3)));
		Voxels body = new Voxels();
		body.sphere(C, 5.2, C, 3.3, heart);
		// The flame around it: see-through, bluer toward the edge and the bottom.
		Voxels.Paint veil = (x, y, z) -> {
			if (body.has(x, y, z)) return 0;
			double d = Math.sqrt(sq(x - C) + sq(y - 5.2) + sq(z - C));
			return glass(mix(outer, deep, (float) ((d - 3.3) / 2.2) + (5 - y) * 0.06f), 0x8C);
		};
		body.sphere(C, 5.2, C, 5.0, veil);
		// Three tails of flame curling down behind it.
		for (int i = 0; i < 3; i++) {
			double a = Math.toRadians(200 + i * 70);
			double tx = Math.cos(a) * 3.2, tz = Math.sin(a) * 2.6 - 1;
			body.sweep(u -> new double[] {C + tx * (0.5 + 0.5 * u), 2.2 - 4.2 * u, C + tz * (0.4 + 0.9 * u)}, u -> 1.5 * (1 - u) + 0.35, 24,
				(u, x, y, z) -> body.has(x, y, z) ? 0 : glass(mix(outer, deep, (float) u), 0x80));
		}
		// The face: two dark eyes, a little mouth and a blush, on the front of the flame.
		for (int ex : new int[] {-3, 2}) {
			front(body, ex, 6, ink);
			front(body, ex, 5, ink);
		}
		front(body, -1, 3, ink);
		front(body, 0, 3, ink);
		front(body, -4, 4, glass(0xFFFF9EC8, 0xE6));
		front(body, 3, 4, glass(0xFFFF9EC8, 0xE6));
		Voxels lids = new Voxels();
		for (int ex : new int[] {-3, 2}) {
			Integer z = frontZ(body, ex, 6);
			if (z == null) continue;
			lids.set(ex, 6, z + 1, glass(outer, 0xF0));
			lids.set(ex, 5, z + 1, glass(outer, 0xF0));
		}

		// The tip of the flame: a brighter tongue inside a see-through one, which sways and streams back.
		Voxels tip = new Voxels();
		tip.sweep(u -> new double[] {C + 1.4 * u * u, 8 + 6.0 * u, C - 1.6 * u * u}, u -> 2.0 * (1 - u) + 0.3, 30,
			(u, x, y, z) -> body.has(x, y, z) ? 0 : glow(mix(core, mid, (float) (0.25 + 0.75 * u))));
		tip.sweep(u -> new double[] {C + 1.8 * u * u, 7.5 + 8.6 * u, C - 2.2 * u * u}, u -> 3.7 * Math.pow(1 - u, 0.8) + 0.4, 40,
			(u, x, y, z) -> body.has(x, y, z) || tip.has(x, y, z) ? 0 : glass(mix(outer, deep, (float) u * 0.8f), 0x8C));

		Model m = new Model();
		part(m, body, scale).motion(Floaters::wispBody);
		part(m, lids, scale).motion((mm, t, move) -> {
			wispBody(mm, t, move);
			lid(mm, blink(t, 44, 118, 126, 201), C, 6, 3);
		});
		part(m, tip, scale).motion((mm, t, move) -> {
			wispBody(mm, t, move);
			pivot(mm, C, 8, C, 0, -34 * move + wave(t, 23, 0) * 4, wave(t, 31, 0) * 9 + wave(t, 13, 1) * 4);
		});
		// Motes: tiny sparks on tilted orbits.
		float[][] orbits = {{7.4f, 6.5f, 24, 0}, {8.6f, 4.0f, -34, 2.1f}, {6.6f, 8.5f, 58, 4.2f}};
		for (int i = 0; i < orbits.length; i++) {
			float[] o = orbits[i];
			Voxels mote = new Voxels();
			int cx = Math.round(o[0]), cy = Math.round(o[1]);
			mote.set(cx, cy, 0, glow(core));
			mote.set(cx - 1, cy, 0, glow(mid));
			mote.set(cx + 1, cy, 0, glow(mid));
			mote.set(cx, cy + 1, 0, glow(mid));
			mote.set(cx, cy - 1, 0, glow(mid));
			mote.set(cx, cy, 1, glow(mid));
			mote.set(cx, cy, -1, glow(mid));
			float speed = i == 1 ? -4.2f : 5.4f - i;
			part(m, mote, scale).motion((mm, t, move) -> {
				wispBody(mm, t, move);
				float cyp = px(o[1]);
				mm.translate(0, cyp, 0).rotateZ(rad(o[2] * 0.4f)).rotateX(rad(o[2] * 0.3f)).rotateY(rad(t * speed) + o[3]).translate(0, -cyp, 0);
				// each twinkles: it shrinks and swells about its own centre
				float k = 0.75f + 0.25f * wave(t, 17 + o[1], o[3]);
				squash(mm, cx, cy, 0, k, k, k);
			});
		}
		m.floating(HX, HY, HZ);
		return m.icon(-24, 8).iconTime(8);
	}

	// ---- the spellbook ----

	/** When a page turns, {start, length} in ticks. */
	private static final float[][] BOOK_TURNS = {{30, 26}, {112, 26}, {138, 22}, {200, 26}};

	/** How far each cover is lifted from flat (degrees): the book beats like wings, harder when it flies. */
	static float bookOpen(float t, float move, int side) {
		return 13 + wave(t, 44, side * 0.25f) * (8 + 9 * move) + 6 * move;
	}

	/** The whole book: it hangs tilted so the pages face up and forward, the way you face, and rides its wingbeats. */
	static void bookBody(Matrix4f m, float t, float move) {
		m.translate(0, 3.2f + wave(t, 44, 2.2f) * (0.45f + 0.3f * move), 0);
		m.rotateY(rad(180));
		m.rotateX(rad(-34 + wave(t, 88, 0) * 3)).rotateZ(rad(wave(t, 120, 1) * 3));
	}

	/** A floating spellbook, open, flapping its covers like wings: pages turn by themselves and runes drift up. */
	public static Model spellbook() {
		final float scale = 1.1f;
		int leather = 0xFF4A2B80, leatherDark = 0xFF341C5E, gold = 0xFFE8B84C, page = 0xFFF4E8C8, ink = 0xFF7D6A52, rune = 0xFFB48CFF;
		// The book lies open on the x-z plane, its spine along z: boards at y = 0, pages at y = 1 and 2.
		Voxels[] halves = new Voxels[2];
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			Voxels h = new Voxels();
			for (int a = 0; a <= 10; a++) {
				int x = s > 0 ? a : -1 - a;
				for (int z = -8; z <= 7; z++) {
					// The board: leather with a gold line inset from the edge, gold corners and a diamond in the middle.
					boolean edgeZ = z == -8 || z == 7, edgeX = a == 10;
					boolean corner = (a >= 9 && (z <= -7 || z >= 6)) || (a == 8 && edgeZ) || (edgeX && (z == -6 || z == 5));
					boolean line = (a == 8 && z >= -6 && z <= 5) || ((z == -6 || z == 5) && a >= 2 && a <= 8);
					boolean gem = Math.abs(a - 5) + Math.abs(z + 0.5) <= 2.5;
					int c = corner ? gold : gem ? (Math.abs(a - 5) + Math.abs(z + 0.5) <= 1 ? glow(rune) : gold) : line ? shade(gold, 0.85f) : (a <= 1 ? leatherDark : leather);
					h.set(x, 0, z, corner || gem || line ? c : shade(c, 0.92f + hash(x, 0, z, 1) * 0.12f));
					if (a > 9 || edgeZ) continue;
					// The pages: a cream block, striped at its edges where the sheets show.
					boolean rim = a == 9 || z == -7 || z == 6;
					h.set(x, 1, z, rim ? shade(page, 0.84f) : page);
					int top = shade(page, 0.97f + hash(x, 2, z, 2) * 0.05f);
					// Lines of writing, and a glowing sigil at the foot of each page.
					boolean row = Math.floorMod(z, 2) == 0 && z >= -2 && z <= 4 && a >= 2 && a <= 7 && hash(x, 9, z, 3) > 0.22f;
					boolean sigil = Math.abs(a - 4.5) + Math.abs(z + 4.5) <= 1.5 && !(a == 4 && z == -5 || a == 5 && z == -4);
					if (z == 4 && a >= 6) row = false; // a short last line
					h.set(x, 2, z, sigil ? glow(s > 0 ? rune : 0xFF7CE0FF) : row ? ink : rim ? shade(page, 0.9f) : top);
				}
			}
			halves[i] = h;
		}
		// The spine, with raised gold bands, and a ribbon marker hanging from its foot.
		Voxels spine = new Voxels();
		for (int z = -8; z <= 7; z++) {
			boolean band = z == -6 || z == -2 || z == 1 || z == 5;
			for (int x = -1; x <= 0; x++) {
				spine.set(x, -1, z, band ? gold : shade(leatherDark, 0.95f + hash(x, 0, z, 4) * 0.1f));
				spine.set(x, 0, z, shade(leatherDark, 0.8f));
			}
		}
		Voxels ribbon = new Voxels();
		for (int k = 0; k <= 8; k++) {
			int z = -8 - (k < 2 ? k : 2), y = k < 2 ? 1 : 1 - (k - 2);
			for (int x = -1; x <= 0; x++) {
				if (k == 8 && x == 0) continue; // a notched end
				ribbon.set(x, y, z, shade(0xFFD8324A, k % 2 == 0 ? 1f : 0.86f));
			}
		}
		ribbon.set(-1, -6, -10, shade(0xFFD8324A, 0.86f));
		// The page that turns: one sheet, pivoting on the spine from the right side over to the left.
		Voxels leaf = new Voxels();
		for (int x = 0; x <= 9; x++) {
			for (int z = -7; z <= 6; z++) {
				boolean row = Math.floorMod(z, 2) == 0 && z >= -4 && z <= 4 && x >= 2 && x <= 7 && hash(x, 5, z, 5) > 0.3f;
				leaf.set(x, 3, z, row ? shade(page, 0.8f) : shade(page, 1.02f));
			}
		}

		Model m = new Model();
		part(m, spine, scale).motion(Floaters::bookBody);
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			part(m, halves[i], scale).motion((mm, t, move) -> {
				bookBody(mm, t, move);
				mm.rotateZ(rad(s * bookOpen(t, move, s)));
			});
		}
		part(m, ribbon, scale).motion((mm, t, move) -> {
			bookBody(mm, t, move);
			// it hangs straight down whatever the book's tilt, and trails as the book flies
			pivot(mm, C, 1, -8, wave(t, 37, 0) * 6, 34 - 40 * move + wave(t, 44, 0.8f) * 9, wave(t, 53, 0) * 7);
		});
		part(m, leaf, scale).motion((mm, t, move) -> {
			bookBody(mm, t, move);
			float u = -1;
			for (float[] w : BOOK_TURNS) u = Math.max(u, window(t, w[0], w[1]));
			if (u < 0) {
				mm.translate(0, 0.4f, 0).scale(0.001f);
				return;
			}
			float from = bookOpen(t, move, 1), to = 180 - bookOpen(t, move, -1);
			mm.translate(0, 1.5f, 0).rotateZ(rad(from + (to - from) * ease(u))).translate(0, -1.5f, 0);
		});
		// Runes: glowing marks that rise off the pages, grow, and fade out.
		int[][] marks = {{4, -3, 0}, {-6, 1, 20}, {6, 3, 41}};
		for (int[] k : marks) {
			Voxels r = new Voxels();
			int col = glow(k[0] > 0 ? rune : 0xFF7CE0FF);
			r.set(k[0], 4, k[1], col);
			r.set(k[0], 5, k[1], col);
			r.set(k[0] + 1, 5, k[1], col);
			r.set(k[0] - 1, 6, k[1], col);
			r.set(k[0], 6, k[1], glow(0xFFFFFFFF));
			r.set(k[0], 7, k[1], col);
			part(m, r, scale).motion((mm, t, move) -> {
				bookBody(mm, t, move);
				float u = ((t + k[2]) % 60) / 60f;
				float size = (float) Math.sin(Math.PI * u);
				mm.translate(0, u * 5.5f, 0);
				mm.translate(px(k[0]), px(5.5), px(k[1])).rotateY(rad(u * 200)).scale(Math.max(0.001f, size)).translate(-px(k[0]), -px(5.5), -px(k[1]));
			});
		}
		m.floating(HX, HY, HZ);
		return m.icon(160, 34).iconTime(46);
	}

	// ---- the pocket moon ----

	/** Craters: {direction x, y, z, angular radius}. */
	private static final double[][] CRATERS = {
		{-0.55, 0.62, 0.56, 0.36}, {0.62, 0.25, 0.74, 0.27}, {0.15, -0.72, 0.68, 0.3}, {-0.8, -0.2, 0.56, 0.2}, {0.8, 0.55, -0.2, 0.34},
		{-0.3, 0.3, -0.9, 0.42}, {0.4, -0.5, -0.76, 0.3}, {-0.75, -0.55, -0.35, 0.3}, {0.1, 0.98, -0.1, 0.25}, {0.95, -0.25, 0.2, 0.22},
	};

	static void moonBody(Matrix4f m, float t, float move) {
		m.translate(0, wave(t, 76, 0) * 0.5f, 0);
		pivot(m, C, 6, C, wave(t, 160, 0) * 16, wave(t, 97, 1) * 4, wave(t, 120, 0) * 6);
	}

	/** A pocket-sized moon that circles your head: cratered, softly shining, dozing, with a ring of stardust and a tiny star in orbit. */
	public static Model moon() {
		final float scale = 1.1f;
		double r = 5.3, cy = 6;
		double ll = Math.sqrt(0.45 * 0.45 + 0.6 * 0.6 + 0.66 * 0.66);
		double lx = -0.45 / ll, ly = 0.6 / ll, lz = 0.66 / ll;
		int light = 0xFFFFF6D2, dusk = 0xFF7C86BE, shadow = 0xFF4A5290;
		Voxels v = new Voxels();
		v.sphere(C, cy, C, r, (x, y, z) -> {
			double nx = x - C, ny = y - cy, nz = z - C;
			double len = Math.max(1e-6, Math.sqrt(nx * nx + ny * ny + nz * nz));
			nx /= len;
			ny /= len;
			nz /= len;
			// Sunlit on one side, a soft edge into its night side: it shines by itself, so this is painted on.
			float lit = ease((float) ((nx * lx + ny * ly + nz * lz + 0.42) / 0.9));
			float k = 1;
			for (double[] c : CRATERS) {
				double cl = Math.sqrt(c[0] * c[0] + c[1] * c[1] + c[2] * c[2]);
				double a = Math.acos(Math.max(-1, Math.min(1, (nx * c[0] + ny * c[1] + nz * c[2]) / cl)));
				if (a < c[3]) k = Math.min(k, 0.72f);
				else if (a < c[3] + 0.13) k = Math.max(k, 1.07f);
			}
			int col = mix(lit < 0.5f ? mix(shadow, dusk, lit * 2) : mix(dusk, light, lit * 2 - 1), 0xFFC9CDE6, hash(x, y, z, 1) * 0.16f);
			return glow(shade(col, k * (0.97f + hash(x, y, z, 2) * 0.05f)));
		});
		// Asleep: two closed eyes, a small mouth, rosy cheeks.
		int ink = 0xFF3A3F78;
		for (int s = -1; s <= 1; s += 2) {
			int e = s < 0 ? -3 : 2;
			front(v, e - 1, 7, ink);
			front(v, e, 6, ink);
			front(v, e + 1, 7, ink);
			front(v, s < 0 ? -5 : 4, 5, glow(0xFFFFA8C0));
		}
		front(v, -1, 4, ink);
		front(v, 0, 4, ink);

		// A ring of stardust, tipped over, turning slowly.
		Voxels ring = new Voxels();
		for (int i = 0; i < 46; i++) {
			double a = Math.PI * 2 * i / 46 + hash(i, 0, 0, 3) * 0.1;
			double rr = 8.3 + hash(i, 1, 0, 3) * 1.6;
			int x = (int) Math.floor(C + Math.cos(a) * rr + 0.5), z = (int) Math.floor(C + Math.sin(a) * rr + 0.5);
			float h = hash(i, 2, 0, 3);
			if (h < 0.22f) continue;
			ring.set(x, (int) cy + (hash(i, 3, 0, 3) > 0.8f ? 1 : 0), z, glow(h > 0.8f ? 0xFFFFFFFF : h > 0.5f ? 0xFFFFE7A0 : 0xFFAFC4FF));
		}
		// A tiny star on a wider, faster orbit the other way.
		Voxels star = new Voxels();
		int sx = 11, sy = (int) cy;
		star.set(sx, sy, 0, glow(0xFFFFFFFF));
		for (int[] d : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) star.set(sx + d[0], sy + d[1], d[2], glow(0xFFFFD866));
		star.set(sx, sy + 2, 0, glow(0xFFFFE9A0));
		star.set(sx, sy - 2, 0, glow(0xFFFFE9A0));

		Model m = new Model();
		m.part(v, Anchor.ROOT).at(HX, 6, 0).scale(scale).motion(Floaters::moonBody);
		float cyp = px(cy);
		m.part(ring, Anchor.ROOT).at(HX, 6, 0).scale(scale).motion((mm, t, move) -> {
			mm.translate(0, wave(t, 76, 0) * 0.5f, 0);
			mm.translate(0, cyp, 0).rotateZ(rad(14)).rotateX(rad(26)).rotateY(rad(t * 1.5f)).translate(0, -cyp, 0);
		});
		m.part(star, Anchor.ROOT).at(HX, 6, 0).scale(scale).motion((mm, t, move) -> {
			mm.translate(0, wave(t, 76, 0) * 0.5f, 0);
			mm.translate(0, cyp, 0).rotateZ(rad(-28)).rotateX(rad(12)).rotateY(rad(-t * 4.5f)).translate(0, -cyp, 0);
			float k = 0.8f + 0.2f * wave(t, 14, 0);
			squash(mm, sx, sy, 0, k, k, k);
		});
		m.orbiting(HX, 9.3f, 0);
		return m.icon(-18, 14);
	}

	// ---- the baby jellyfish ----

	/** One beat of the bell, 0 to 1: a quick squeeze, then a slow opening out. */
	static float jellyBeat(float t) {
		float u = (t % 44) / 44f;
		return u < 0.28f ? ease(u / 0.28f) : 1 - ease((u - 0.28f) / 0.72f);
	}

	/** The jellyfish rises a little with every squeeze of its bell and sinks back between them. */
	static void jellyBody(Matrix4f m, float t, float move) {
		float u = (t % 44) / 44f;
		float lift = (float) Math.sin(Math.PI * Math.min(1, u * 1.25f + 0.1f));
		m.translate(0, 0.9f * lift - 0.3f, 0);
	}

	/** A baby jellyfish: a see-through bell with a glowing heart that squeezes as it swims, and trailing tentacles. */
	public static Model jellyfish() {
		final float scale = 1.15f;
		int pink = 0xFFFF8FD6, violet = 0xFFA98CFF, pale = 0xFFFFE6F7, ink = 0xFF3B1E52;
		// The bell: a dome, pink at the rim and violet at the crown, freckled with lighter spots.
		Voxels bell = new Voxels();
		for (int x = -7; x <= 6; x++)
			for (int y = 8; y <= 14; y++)
				for (int z = -7; z <= 6; z++) {
					double d = sq((x - C) / 5.8) + sq((y - 8) / 5.6) + sq((z - C) / 5.8);
					if (d > 1) continue;
					boolean skin = d > 0.62;
					int c = mix(pink, violet, (y - 8) / 6f);
					if (skin && hash(x, y, z, 1) > 0.86f) bell.set(x, y, z, glass(0xFFFFFFFF, 0xD8));
					else bell.set(x, y, z, glass(c, skin ? 0x9A : 0x58));
				}
		// A scalloped frill round the rim.
		for (int i = 0; i < 48; i++) {
			double a = Math.PI * 2 * i / 48;
			int x = (int) Math.floor(C + Math.cos(a) * 5.7 + 0.5), z = (int) Math.floor(C + Math.sin(a) * 5.7 + 0.5);
			bell.set(x, 8, z, glass(pale, 0xE0));
			if (i % 4 < 2) bell.set(x, 7, z, glass(mix(pale, pink, 0.4f), 0xD0));
		}
		// The glowing heart: four lobes like a clover, seen through the bell.
		for (int sx = -1; sx <= 1; sx += 2)
			for (int sz = -1; sz <= 1; sz += 2) bell.sphere(C + sx * 1.7, 10.6, C + sz * 1.7, 1.5, (x, y, z) -> glow(mix(0xFFFFFFFF, 0xFFFFB4E6, hash(x, y, z, 2) * 0.7f)));
		// A face on the front of the bell.
		for (int ex : new int[] {-3, 2}) {
			front(bell, ex, 10, ink);
			front(bell, ex, 9, ink);
		}
		front(bell, -1, 8, ink);
		front(bell, 0, 8, ink);
		front(bell, -4, 8, glass(0xFFFF6FA8, 0xF0));
		front(bell, 3, 8, glass(0xFFFF6FA8, 0xF0));
		Voxels lids = new Voxels();
		for (int ex : new int[] {-3, 2}) {
			Integer z = frontZ(bell, ex, 10);
			if (z == null) continue;
			lids.set(ex, 10, z + 1, glass(pink, 0xF4));
			lids.set(ex, 9, z + 1, glass(pink, 0xF4));
		}

		// The frilly arms under the middle: four short ruffled ribbons.
		Voxels arms = new Voxels();
		for (int i = 0; i < 4; i++) {
			double a = Math.PI / 4 + Math.PI / 2 * i;
			double ax = Math.cos(a) * 1.5, az = Math.sin(a) * 1.5;
			int n = i;
			arms.sweep(u -> new double[] {C + ax * (1 + 0.5 * Math.sin(u * 9 + n)), 8 - 7.5 * u, C + az * (1 + 0.5 * Math.cos(u * 9 + n))}, u -> 1.25 * (1 - u * 0.6), 30,
				(u, x, y, z) -> glass(mix(pale, pink, (float) u * 0.8f + hash(x, y, z, 3) * 0.2f), 0xD2));
		}

		Model m = new Model();
		Model.Motion beat = (mm, t, move) -> {
			jellyBody(mm, t, move);
			float b = jellyBeat(t);
			squash(mm, C, 8, C, 1 - 0.13f * b, 1 + 0.14f * b, 1 - 0.13f * b);
		};
		part(m, bell, scale).motion(beat);
		part(m, lids, scale).motion((mm, t, move) -> {
			beat.apply(mm, t, move);
			lid(mm, blink(t, 60, 150, 158), C, 10, 3);
		});
		part(m, arms, scale).motion((mm, t, move) -> {
			jellyBody(mm, t, move);
			float b = jellyBeat(t - 5);
			squash(mm, C, 8, C, 1 - 0.2f * b, 1 + 0.08f * b, 1 - 0.2f * b);
			pivot(mm, C, 8, C, 0, 30 * move + wave(t, 61, 0) * 4, wave(t, 47, 0) * 4);
		});
		// Tentacles: thin threads from the rim, each swaying in its own time, swept in on every squeeze.
		for (int i = 0; i < 6; i++) {
			double a = Math.PI * 2 * i / 6 + 0.3;
			double rx = Math.cos(a) * 4.6, rz = Math.sin(a) * 4.6;
			int n = i;
			double len = 10 + 3 * hash(i, 0, 0, 4);
			Voxels tentacle = new Voxels();
			tentacle.sweep(u -> new double[] {C + rx + Math.sin(u * 7 + n * 2) * 0.9, 7.5 - len * u, C + rz + Math.cos(u * 6 + n) * 0.9}, u -> 0.62, 40,
				(u, x, y, z) -> u > 0.9 ? glow(0xFFFFE0F4) : glass(mix(pink, violet, (float) u), 0xB8));
			part(m, tentacle, scale).motion((mm, t, move) -> {
				jellyBody(mm, t, move);
				float b = jellyBeat(t - 6);
				// swings in toward the middle on a squeeze, and trails behind as the jellyfish moves
				double in = -14 * b + wave(t, 52 + n * 7, n) * 7;
				mm.translate(px(C + rx), px(7.5), px(C + rz));
				mm.rotateX(rad(34 * move)).rotateY((float) -a).rotateZ(rad(in)).rotateY((float) a);
				mm.translate(-px(C + rx), -px(7.5), -px(C + rz));
			});
		}
		m.floating(HX, HY, HZ);
		return m.icon(-22, 6).iconTime(30);
	}

	// ---- the lantern spirit ----

	/** The lantern swings gently from where it would hang. */
	static void lanternBody(Matrix4f m, float t, float move) {
		m.translate(0, wave(t, 70, 0) * 0.55f, 0);
		pivot(m, C, 15, C, 0, wave(t, 84, 1) * 3, wave(t, 56, 0) * 5);
	}

	/** A paper lantern with a friendly spirit in it: it glows from inside, blinks, and its tassel swings behind. */
	public static Model lantern() {
		final float scale = 1.1f;
		int paper = 0xFFFF5F36, warm = 0xFFFFC76A, wood = 0xFF3A2620, gold = 0xFFE9B84A, ink = 0xFF4A1608;
		Voxels v = new Voxels();
		// The paper: a barrel, brightest round the middle where the light is, ribbed with bamboo hoops.
		for (int x = -7; x <= 6; x++)
			for (int y = 3; y <= 13; y++)
				for (int z = -7; z <= 6; z++) {
					double rr = 5.6 * Math.sqrt(Math.max(0, 1 - sq((y - 8) / 7.4)));
					double d = Math.hypot(x - C, z - C);
					if (d > rr) continue;
					float heat = (float) Math.max(0, 1 - Math.abs(y - 7.5) / 5.5);
					int c = mix(paper, warm, heat * heat * 0.9f);
					if (Math.floorMod(y, 2) == 1) c = shade(c, 0.84f);
					v.set(x, y, z, glow(shade(c, 0.97f + hash(x, y, z, 1) * 0.05f)));
				}
		// Dark wooden caps with gold bands, top and bottom.
		v.column(C, C, 14, 15, 3.6, 3.2, (x, y, z) -> shade(wood, 0.95f + hash(x, y, z, 2) * 0.2f));
		v.column(C, C, 1, 2, 3.2, 3.6, (x, y, z) -> shade(wood, 0.95f + hash(x, y, z, 2) * 0.2f));
		v.ring(C, C, 14, 14, 3.0, 4.2, (x, y, z) -> shade(gold, 0.9f + hash(x, y, z, 3) * 0.15f));
		v.ring(C, C, 2, 2, 3.0, 4.2, (x, y, z) -> shade(gold, 0.9f + hash(x, y, z, 3) * 0.15f));
		// The spirit's face showing through the paper: eyes, a smile, and a warm blush.
		for (int ex : new int[] {-3, 2}) {
			front(v, ex, 9, ink);
			front(v, ex, 8, ink);
			front(v, ex + (ex < 0 ? -1 : 1), 6, glow(0xFFFF9A7A));
		}
		front(v, -2, 6, ink);
		front(v, 1, 6, ink);
		front(v, -1, 5, ink);
		front(v, 0, 5, ink);
		Voxels lids = new Voxels();
		for (int ex : new int[] {-3, 2}) {
			Integer z = frontZ(v, ex, 9);
			if (z == null) continue;
			lids.set(ex, 9, z + 1, glow(mix(paper, warm, 0.7f)));
			lids.set(ex, 8, z + 1, glow(mix(paper, warm, 0.7f)));
		}
		// A carrying loop of cord over the top.
		for (int i = 0; i <= 20; i++) {
			double a = Math.PI * i / 20;
			v.set((int) Math.floor(C + Math.cos(a) * 2.6 + 0.5), (int) Math.round(15.5 + Math.sin(a) * 3.2), -1, shade(wood, 1.5f));
		}

		// The spirit's flame, flickering out of the top.
		Voxels flame = new Voxels();
		flame.sweep(u -> new double[] {C + 0.8 * u, 16 + 4.6 * u, C + 1.5}, u -> 1.5 * (1 - u) + 0.3, 20,
			(u, x, y, z) -> glow(mix(0xFFFFF3B0, 0xFFFF8A2E, (float) u)));

		// The tassel: a gold knot, a bead, and a skirt of red threads with gold tips.
		Voxels tassel = new Voxels();
		tassel.sphere(C, -0.2, C, 1.3, (x, y, z) -> shade(gold, 0.9f + hash(x, y, z, 4) * 0.15f));
		tassel.column(C, C, -2, -2, 0.9, 0.9, (x, y, z) -> 0xFFB3122E);
		for (int x = -2; x <= 1; x++)
			for (int z = -2; z <= 1; z++) {
				if ((x == -2 || x == 1) && (z == -2 || z == 1)) continue;
				int len = 5 + (int) (hash(x, 0, z, 5) * 2.4f);
				for (int k = 0; k < len; k++) tassel.set(x, -3 - k, z, k == len - 1 ? gold : shade(0xFFD42A3A, 0.82f + hash(x, k, z, 6) * 0.26f));
			}

		Model m = new Model();
		part(m, v, scale).motion(Floaters::lanternBody);
		part(m, lids, scale).motion((mm, t, move) -> {
			lanternBody(mm, t, move);
			lid(mm, blink(t, 36, 96, 172, 180), C, 9, 3);
		});
		part(m, flame, scale).motion((mm, t, move) -> {
			lanternBody(mm, t, move);
			float f = 1 + 0.16f * wave(t, 9, 0) + 0.1f * wave(t, 5.3f, 1);
			squash(mm, C, 16, 1, 1, f, 1);
			pivot(mm, C, 16, 1, 0, -30 * move, wave(t, 13, 0) * 8);
		});
		part(m, tassel, scale).motion((mm, t, move) -> {
			lanternBody(mm, t, move);
			// swings a beat behind the lantern, and streams back as it flies
			pivot(mm, C, 1, C, 0, 38 * move + wave(t, 84, 0.2f) * 5, -wave(t, 56, -0.9f) * 13);
		});
		m.floating(HX, HY + 2, HZ);
		return m.icon(-24, 8);
	}

	// ---- the tiny UFO ----

	/** Where the pilot looks, {tick, ease, yaw, pitch}. */
	private static final float[][] UFO_PILOT = {
		{0, 8, 0, 0},
		{26, 6, 34, 0},
		{60, 6, 34, 10},
		{84, 8, -30, 0},
		{124, 6, -12, 12},
		{150, 6, 0, 14},
		{208, 8, 0, 0},
	};

	/** The saucer wobbles like a spun coin as it hovers. */
	static void ufoBody(Matrix4f m, float t, float move) {
		m.translate(0, wave(t, 52, 0) * 0.45f, 0);
		pivot(m, C, 4, C, 0, wave(t, 66, 0) * 5, wave(t, 66, (float) (Math.PI / 2)) * 5);
	}

	/** A tiny flying saucer with a glass dome, a little green pilot who looks about, running lights and, now and then, a beam. */
	public static Model ufo() {
		final float scale = 1.1f;
		int metal = 0xFFB4BDCC, steel = 0xFF7A8499, dark = 0xFF3A4152, lime = 0xFFB8FF7A, skin = 0xFF7BDC6A;
		Voxels hull = new Voxels();
		// The saucer: a lens of metal with panel lines from the middle, a darker band round the rim.
		hull.ellipsoid(C, 4, C, 9.2, 2.6, 9.2, (x, y, z) -> {
			double d = Math.hypot(x - C, z - C);
			double a = Math.atan2(z - C, x - C) + Math.PI;
			boolean seam = Math.abs(((a / (Math.PI / 4)) % 1) - 0.5) > 0.42 && d > 4.5;
			int c = y >= 4 ? (d > 7.8 ? steel : seam ? shade(metal, 0.8f) : metal) : (d > 7.8 ? dark : shade(steel, 0.82f));
			return shade(c, 0.95f + hash(x, y, z, 1) * 0.08f);
		});
		// Underneath: a glowing ring where the beam comes from, and three stubby feet.
		hull.ring(C, C, 1, 1, 2.0, 3.6, (x, y, z) -> glow(lime));
		hull.column(C, C, 1, 1, 1.6, 1.6, (x, y, z) -> dark);
		for (int i = 0; i < 3; i++) {
			double a = Math.PI * 2 * i / 3 + Math.PI / 2;
			hull.sphere(C + Math.cos(a) * 6, 1.2, C + Math.sin(a) * 6, 1.1, (x, y, z) -> shade(dark, 1.2f));
		}
		// The collar the dome sits in.
		hull.torus(C, 6.4, C, 4.5, 0.9, (x, y, z) -> shade(0xFFE0B64E, 0.9f + hash(x, y, z, 2) * 0.16f));
		// The dome: clear blue glass with a highlight.
		Voxels dome = new Voxels();
		for (int x = -5; x <= 4; x++)
			for (int y = 7; y <= 12; y++)
				for (int z = -5; z <= 4; z++) {
					double d = Math.sqrt(sq(x - C) + sq(y - 6.6) + sq(z - C));
					if (d > 4.6 || d < 3.5) continue;
					boolean shine = x <= -3 && y >= 10 && z <= 0 && z >= -1;
					dome.set(x, y, z, glass(shine ? 0xFFFFFFFF : 0xFF8FE6FF, shine ? 0xC0 : 0x48));
				}
		// The pilot: a big green head with huge dark eyes, sitting up to its shoulders in the cockpit.
		Voxels pilot = new Voxels();
		pilot.ellipsoid(C, 8.9, C, 2.5, 2.2, 2.3, (x, y, z) -> shade(mix(skin, 0xFF4FB850, (10 - y) / 5f), 0.95f + hash(x, y, z, 3) * 0.08f));
		pilot.ellipsoid(C, 6.6, C, 1.7, 1.2, 1.5, (x, y, z) -> shade(0xFF4FB850, 0.9f + hash(x, y, z, 3) * 0.1f));
		for (int s = -1; s <= 1; s += 2) {
			int e = s < 0 ? -2 : 1;
			front(pilot, e, 9, 0xFF0C1018);
			front(pilot, e, 8, 0xFF0C1018);
			front(pilot, e + s, 9, 0xFF0C1018);
			front(pilot, e + s, 10, 0xFF0C1018);
		}
		front(pilot, -1, 7, 0xFF2F7A3A);
		front(pilot, 0, 7, 0xFF2F7A3A);
		pilot.tube(C - 1.4, 10.6, C, C - 2.0, 11.6, C, 0.4, 0.4, (x, y, z) -> shade(skin, 0.8f));
		pilot.set(-3, 12, -1, glow(0xFFFFF27A));

		// Running lights round the rim, on a band that turns.
		Voxels lights = new Voxels();
		for (int i = 0; i < 10; i++) {
			double a = Math.PI * 2 * i / 10;
			int x = (int) Math.floor(C + Math.cos(a) * 8.9 + 0.5), z = (int) Math.floor(C + Math.sin(a) * 8.9 + 0.5);
			int col = glow(i % 2 == 0 ? 0xFFFFE25A : 0xFFFF6AD0);
			lights.set(x, 4, z, col);
			lights.set((int) Math.floor(C + Math.cos(a) * 9.6 + 0.5), 4, (int) Math.floor(C + Math.sin(a) * 9.6 + 0.5), col);
		}
		// The beam: a faint widening cone of light with sparkles in it.
		Voxels beam = new Voxels();
		for (int y = 0; y >= -11; y--) {
			double rr = 2.2 + (-y) * 0.34;
			for (int x = -7; x <= 6; x++)
				for (int z = -7; z <= 6; z++) {
					double d = Math.hypot(x - C, z - C);
					if (d > rr) continue;
					if (hash(x, y, z, 4) > 0.985f) beam.set(x, y, z, glow(0xFFFFFFFF));
					else if (d > rr - 1.1) beam.set(x, y, z, glass(lime, 0x30));
				}
		}

		Model m = new Model();
		part(m, hull, scale).motion(Floaters::ufoBody);
		part(m, pilot, scale).motion((mm, t, move) -> {
			ufoBody(mm, t, move);
			pivot(mm, C, 7, C, key(UFO_PILOT, t, 0), key(UFO_PILOT, t, 1), wave(t, 40, 0) * 3);
		});
		part(m, dome, scale).motion(Floaters::ufoBody);
		part(m, lights, scale).motion((mm, t, move) -> {
			ufoBody(mm, t, move);
			mm.rotateY(rad(t * (3.2f + 5 * move)));
		});
		part(m, beam, scale).motion((mm, t, move) -> {
			ufoBody(mm, t, move);
			// switched on while the pilot looks down (ticks 150 to 204): it snaps open, shimmers, and shuts
			float u = window(t, 152, 50);
			float on = u < 0 ? 0 : Math.min(1, Math.min(u, 1 - u) * 9);
			if (on <= 0) {
				mm.translate(0, 1.2f, 0).scale(0.001f);
				return;
			}
			float w = on * (0.94f + 0.06f * wave(t, 3, 0));
			squash(mm, C, 0.5, C, w, on, w);
			mm.rotateY(rad(t * 9));
		});
		m.floating(HX, HY + 1, HZ);
		return m.icon(-26, 18).iconTime(176);
	}
}
