package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.models.PetKit.px;
import static com.stellarclient.cosmetics.models.PetKit.squash;
import static com.stellarclient.cosmetics.models.PetKit.wave;
import static com.stellarclient.cosmetics.voxel.Voxels.glass;
import static com.stellarclient.cosmetics.voxel.Voxels.glow;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Model.Anchor;
import com.stellarclient.cosmetics.voxel.Voxels;

/**
 * The music set: a retro boombox (as a hovering companion and worn on the back), a halo of sheet music and
 * wings made of piano keys.
 */
public final class MusicGear {
	private MusicGear() {
	}

	// ---- the boombox ----

	/** Ticks per beat: 120 beats a minute. */
	static final float BEAT = 10;

	/** The kick of the beat, 1 on the beat dying away to 0 before the next. */
	static float kick(float t) {
		float u = (t % BEAT + BEAT) % BEAT;
		return (float) Math.exp(-u / 2.2);
	}

	/** Where the speakers sit on the front of the boombox (voxels). */
	static final double[][] SPEAKERS = {{-9, 6}, {8, 6}};
	static final double SPEAKER_R = 4.5;

	/** Where the eyes look, {tick, x, y} in voxels: glances about, held a while, then back to you. */
	private static final float[][] GAZE = {{0, 0, 0}, {30, 1.2f, 0.4f}, {70, 1.2f, 0.4f}, {80, -1.2f, -0.3f}, {120, -1.2f, -0.3f}, {130, 0, 0.8f}, {175, 0, 0.8f}, {185, 0, 0}, {240, 0, 0}};

	/** The eyes' offset at time t (pixels), easing from one glance to the next. */
	static float[] gaze(float t) {
		float u = ShoulderPets.loop(t);
		for (int i = 0; i + 1 < GAZE.length; i++) {
			float[] a = GAZE[i], b = GAZE[i + 1];
			if (u > b[0]) continue;
			float f = PetKit.ease((u - a[0]) / Math.max(1, Math.min(8, b[0] - a[0])));
			return new float[] {(a[1] + (b[1] - a[1]) * f) * 0.5f, (a[2] + (b[2] - a[2]) * f) * 0.5f};
		}
		return new float[] {0, 0};
	}

	/** Places one part of a boombox and gives it its motion (on top of how that boombox moves as a whole). */
	@FunctionalInterface
	interface Placer {
		Model.Part place(Voxels v, Model.Motion own);
	}

	/**
	 * Builds a boombox facing +z, its underside at y = 0, centred on x = -0.5: the case with chrome trim,
	 * two speakers that thump on the beat, a cassette deck behind a smoked window, a glowing equaliser, a
	 * tuning strip, knobs, piano-style buttons on top, a carry handle, a telescopic aerial, and music notes
	 * drifting up out of it.
	 */
	static void boombox(Placer place) {
		int body = 0xFF2B2E3A, panel = 0xFF1C1E27, chrome = 0xFFD5DAE4, dark = 0xFF101118, pink = 0xFFFF4FA8, cyan = 0xFF3FE6FF;
		Voxels v = new Voxels();
		// The case: rounded at the corners, a little lighter on top.
		v.box(-14, 0, -4, 13, 13, 2, (x, y, z) -> {
			int c = y == 13 ? shade(body, 1.18f) : z == -4 ? shade(body, 0.85f) : body;
			return shade(c, 0.94f + hash(x, y, z, 1) * 0.08f);
		});
		v.carve((x, y, z, c) -> (x == -14 || x == 13) && (y == 0 || y == 13) || (x == -14 || x == 13) && (z == -4 || z == 2) && (y == 0 || y == 13));
		// Chrome trim round the front, and the front panel inside it.
		for (int x = -14; x <= 13; x++)
			for (int y = 0; y <= 13; y++) {
				if (!v.has(x, y, 2)) continue;
				boolean rim = x == -14 || x == 13 || y == 0 || y == 13;
				v.set(x, y, 2, rim ? shade(chrome, 0.9f + hash(x, y, 2, 2) * 0.15f) : panel);
			}
		// The eyes, where the speakers would be: a chrome ring round each, and the white of the eye inside it,
		// a touch darker toward the rim so it reads as round.
		for (double[] s : SPEAKERS) {
			for (int x = -14; x <= 13; x++)
				for (int y = 0; y <= 13; y++) {
					double d = Math.hypot(x - s[0], y - s[1]);
					if (d > SPEAKER_R) continue;
					if (d > SPEAKER_R - 1) {
						v.set(x, y, 3, shade(chrome, 0.85f + hash(x, y, 3, 3) * 0.2f));
						v.set(x, y, 2, shade(chrome, 0.7f));
					} else {
						float edge = (float) (d / (SPEAKER_R - 1));
						v.set(x, y, 2, shade(0xFFF6F4EE, 1.02f - edge * edge * 0.16f + hash(x, y, 2, 8) * 0.03f));
						v.set(x, y, 1, dark);
					}
				}
		}
		// The cassette deck between them: a dark bay, a smoked window over the tape with two white reels, and the transport keys under it.
		v.box(-4, 2, 2, 3, 10, 2, panel);
		v.box(-4, 4, 3, 3, 9, 3, (x, y, z) -> x == -4 || x == 3 || y == 4 || y == 9 ? shade(chrome, 0.95f) : 0);
		v.box(-3, 5, 1, 2, 8, 1, (x, y, z) -> 0xFF6B4A2E); // the tape
		for (int rx : new int[] {-3, 1}) v.box(rx, 6, 2, rx + 1, 7, 2, (x, y, z) -> (x + y) % 2 == 0 ? 0xFFF2F2F2 : 0xFFB8BCC8);
		v.box(-3, 5, 3, 2, 8, 3, (x, y, z) -> glass(0xFF3A4060, 0x70));
		int[] keys = {0xFFE0283A, 0xFFC9CED8, 0xFFC9CED8, 0xFFC9CED8};
		for (int i = 0; i < 4; i++) v.box(-4 + i * 2, 2, 3, -3 + i * 2, 2, 3, keys[i]);
		// A tuning strip over the left speaker, glowing orange, with a red needle.
		for (int x = -13; x <= -5; x++) v.set(x, 12, 3, glow(x == -8 ? 0xFFFF3030 : mix(0xFFFFB040, 0xFFFFD890, hash(x, 12, 3, 4) * 0.6f)));
		v.set(-8, 11, 3, glow(0xFFFF3030));
		// Two knobs over the right speaker.
		for (int kx : new int[] {6, 10}) {
			v.box(kx - 1, 11, 3, kx, 12, 4, (x, y, z) -> z == 4 && x == kx && y == 12 ? 0xFF15161C : shade(chrome, 0.9f + hash(x, y, z, 5) * 0.15f));
		}
		// A stripe of colour along the bottom: the boombox's one bit of flash.
		for (int x = -13; x <= 12; x++) v.set(x, 1, 3, x < 0 ? pink : cyan);
		// Piano-style buttons along the top, a dark gap between each.
		for (int x = -12; x <= -1; x++) if (x % 2 == 0) v.box(x, 14, -1, x, 14, 1, (xx, y, z) -> xx == -6 ? 0xFFE0283A : shade(0xFFF1EFE8, 0.92f + hash(xx, y, z, 6) * 0.1f));
		// The carry handle: chrome posts and a black grip.
		v.tube(-11, 14, -1, -11, 18, -1, 0.6, 0.6, (x, y, z) -> shade(chrome, 0.95f));
		v.tube(10, 14, -1, 10, 18, -1, 0.6, 0.6, (x, y, z) -> shade(chrome, 0.95f));
		v.tube(-11, 18.5, -1, 10, 18.5, -1, 1.0, 1.0, (x, y, z) -> shade(0xFF1A1B22, 0.9f + hash(x, y, z, 7) * 0.2f));
		// Feet.
		for (int fx : new int[] {-12, 10}) v.box(fx, -1, -3, fx + 1, -1, 1, 0xFF15161C);
		// The aerial: thinner as it goes up, a ball on the end.
		v.tube(12, 14, -3, 17, 30, -3, 0.55, 0.35, (x, y, z) -> shade(chrome, 0.85f + (y % 3) * 0.08f));
		v.sphere(17, 30.5, -3, 0.9, (x, y, z) -> shade(chrome, 1.05f));
		place.place(v, null);

		// The pupils: a ringed iris round a black pupil with a glint, looking about together, widening on the beat.
		for (int i = 0; i < SPEAKERS.length; i++) {
			double[] s = SPEAKERS[i];
			int cx = (int) s[0], cy = (int) s[1];
			Voxels eye = new Voxels();
			for (int x = cx - 3; x <= cx + 3; x++)
				for (int y = cy - 3; y <= cy + 3; y++) {
					double d = Math.hypot(x - s[0], y - s[1]);
					if (d > 2.5) continue;
					int c = d < 1.6 ? 0xFF0B0C12 : d > 2.2 ? shade(i == 0 ? pink : cyan, 0.7f) : shade(i == 0 ? pink : cyan, 0.95f + hash(x, y, 3, 10) * 0.12f);
					eye.set(x, y, 3, c);
				}
			eye.set(cx - 1, cy + 1, 3, glow(0xFFFFFFFF)); // the glint
			int side = i;
			place.place(eye, (m, t, move) -> {
				float[] g = gaze(t);
				m.translate(g[0], g[1], 0);
				float k = kick(t - side * 0.5f) + kick(t - BEAT / 2) * 0.35f;
				squash(m, s[0], s[1], 3, 1 + 0.1f * k, 1 + 0.1f * k, 1);
			});
			// The eyelid, the colour of the case, comes down over the eye when it blinks.
			Voxels lidV = new Voxels();
			for (int x = -14; x <= 13; x++)
				for (int y = 0; y <= 13; y++) if (Math.hypot(x - s[0], y - s[1]) <= SPEAKER_R - 0.6) lidV.set(x, y, 4, shade(body, 0.95f + hash(x, y, 4, 11) * 0.08f));
			double top = s[1] + 3;
			place.place(lidV, (m, t, move) -> PetKit.lid(m, PetKit.blink(t, 40, 150, 162), s[0], top, 3));
		}
		// The equaliser: four bars over the deck that jump with the music.
		for (int i = 0; i < 4; i++) {
			int bx = -4 + i * 2, bar = i;
			Voxels eq = new Voxels();
			for (int y = 10; y <= 12; y++) eq.box(bx, y, 3, bx + 1, y, 3, glow(mix(cyan, pink, (y - 10) / 2f)));
			place.place(eq, (m, t, move) -> {
				float h = 0.3f + 0.7f * Math.min(1, kick(t - bar) * 0.8f + 0.35f * Math.abs(wave(t, 13 + bar * 5, bar * 1.7f)));
				squash(m, bx + 0.5, 9.5, 3, 1, h, 1);
			});
		}
		// Music notes floating up out of the speakers, swaying and fading.
		int[] colours = {pink, cyan, 0xFFFFD84A, 0xFFB98CFF};
		for (int i = 0; i < 4; i++) {
			Voxels note = new Voxels();
			boolean beamed = i % 2 == 1;
			int c = glow(colours[i]);
			note.ellipsoid(0, 0, 0, 1.3, 0.9, 0.6, (x, y, z) -> c);
			note.box(1, 0, 0, 1, 5, 0, c);
			if (beamed) {
				note.ellipsoid(4, 1, 0, 1.3, 0.9, 0.6, (x, y, z) -> c);
				note.box(5, 1, 0, 5, 6, 0, c);
				note.box(1, 5, 0, 5, 6, 0, c);
			} else {
				note.set(2, 5, 0, c);
				note.set(3, 4, 0, c);
				note.set(3, 3, 0, c);
			}
			double sx = SPEAKERS[i % 2][0] + (i < 2 ? -1 : 1), sy = 14;
			int n = i;
			place.place(note, (m, t, move) -> {
				float period = 44;
				float u = ((t + n * period / 4) % period + period) % period / period;
				float rise = u * 14, sway = wave(t, 30, n * 2) * 1.6f;
				float size = (float) Math.sin(Math.PI * Math.min(1, u * 1.15)) * 0.9f + 0.1f;
				m.translate(px(sx) + sway * 0.5f, px(sy) + rise * 0.5f, px(1));
				m.rotateZ((float) Math.toRadians(wave(t, 22, n) * 14));
				m.scale(Math.max(0.001f, size));
			});
		}
	}

	/** The boombox pet: it hovers beside you, bobbing to its own beat. */
	public static Model boomboxPet() {
		final float scale = 0.72f;
		Model m = new Model();
		Model.Motion hover = (mm, t, move) -> {
			mm.translate(0, wave(t, 70, 0) * 0.5f + kick(t) * 0.18f, 0);
			// facing the way you face, its eyes looking out ahead
			PetKit.pivot(mm, -0.5, 6, 0, wave(t, 96, 1) * 4, 0, wave(t, 40, 0) * 2.5);
		};
		boombox((v, own) -> Floaters.part(m, v, scale).motion(own == null ? hover : Model.both(hover, own)));
		m.floating(Floaters.HX, Floaters.HY, Floaters.HZ);
		return m.icon(154, 16).iconTime(3);
	}

	/** The boombox worn on the back on a strap across the chest, speakers facing out behind you. */
	public static Model boomboxBack() {
		Model m = new Model();
		Model.Motion bump = (mm, t, move) -> mm.translate(0, kick(t) * 0.12f, 0);
		boombox((v, own) -> m.part(v, Anchor.BODY).at(0.25f, -7.4f, -4.6f).rotate(0, 180, 0).scale(0.62f).motion(own == null ? bump : Model.both(bump, own)));
		// The strap: over the right shoulder, across the chest to the left hip, two-tone webbing with a buckle.
		Voxels strap = new Voxels();
		for (int y = -22; y <= 0; y++) {
			int x = (int) Math.round(-7 + (0 - y) * 15.0 / 22);
			for (int i = -1; i <= 1; i++) if (x + i >= -9 && x + i <= 8) strap.set(x + i, y, 5, i == 0 ? 0xFFFF4FA8 : shade(0xFF1E2028, 0.9f + hash(x + i, y, 5, 9) * 0.15f));
		}
		strap.box(-8, 0, -6, -6, 0, 5, (x, y, z) -> shade(0xFF1E2028, 0.9f + hash(x, y, z, 9) * 0.15f));
		strap.box(7, -23, -6, 9, -22, 5, (x, y, z) -> shade(0xFF1E2028, 0.9f + hash(x, y, z, 9) * 0.15f));
		strap.box(-2, -8, 6, 0, -6, 6, (x, y, z) -> (x == -1 && y == -7) ? 0xFF15161C : 0xFFD5DAE4);
		m.part(strap, Anchor.BODY);
		return m.icon(160, 10).iconTime(3);
	}

	// ---- the sheet music halo ----

	/** Music symbols as little pictures, top row first ('#' is ink); each sits with its bottom row on a staff row. */
	static final String[] TREBLE = {
		"..#..", ".#.#.", ".#.#.", "..##.", "..#..", ".##..", "#.#..", "#.##.", "#.#.#", "#.#.#", ".###.", "..#..", "..#..", "#.#..", ".#...",
	};
	static final String[] QUARTER = {"...#", "...#", "...#", "...#", "...#", ".###", "###."};
	static final String[] EIGHTH = {"...##.", "...#.#", "...#..", "...#..", "...#..", ".###..", "###..."};
	static final String[] PAIR = {"...######", "...#....#", "...#....#", "...#....#", ".###..###", "###..###."};
	static final String[] HALF = {"...#", "...#", "...#", "...#", "...#", ".###", "#..#", "###."};
	static final String[] REST = {"#.", ".#", "#.", ".#", "##", "#."};
	static final String[] WHOLE = {".##.", "#..#", ".##."};
	static final String[] BAR = {"#", "#", "#", "#", "#", "#", "#", "#", "#"};

	/** A halo of sheet music: a ring of paper with the five staff lines, a clef, notes and rests, edged in gold, turning slowly above the head. */
	public static Model sheetMusicHalo() {
		// Quarter-pixel voxels, so the staff lines and notes are fine enough to read.
		Voxels v = new Voxels(0.25f);
		final int R = 19, cols = (int) Math.round(2 * Math.PI * R), rows = 15;
		// The music, unrolled: rows 0..14 (0 at the bottom), staff lines on rows 3, 5, 7, 9, 11.
		boolean[][] ink = new boolean[cols][rows + 10];
		Object[][] score = {
			{TREBLE, 1}, {QUARTER, 5}, {EIGHTH, 7}, {QUARTER, 4}, {BAR, 3}, {PAIR, 6}, {HALF, 3}, {REST, 5}, {BAR, 3},
			{WHOLE, 6}, {QUARTER, 8}, {EIGHTH, 6}, {PAIR, 4}, {BAR, 3}, {HALF, 7}, {QUARTER, 5}, {REST, 5}, {BAR, 3},
		};
		int col = 3;
		for (Object[] s : score) {
			String[] g = (String[]) s[0];
			int base = (Integer) s[1];
			int w = g[0].length();
			for (int r = 0; r < g.length; r++)
				for (int c = 0; c < w; c++)
					if (g[r].charAt(c) == '#' && col + c < cols) ink[col + c][base + g.length - 1 - r] = true;
			col += w + 3;
		}
		int paper = 0xFFF7EEDA, inkC = 0xFF241C2E, gold = 0xFFFFC94A;
		for (int x = -R - 2; x <= R + 1; x++)
			for (int z = -R - 2; z <= R + 1; z++) {
				double d = Math.hypot(x + 0.5, z + 0.5);
				if (d < R - 0.5 || d >= R + 0.6) continue;
				double ang = Math.atan2(z + 0.5, x + 0.5);
				int c = (int) Math.floor((ang / (2 * Math.PI) + 0.5) * cols) % cols;
				for (int y = -1; y <= rows; y++) {
					int colour;
					if (y == -1 || y == rows) colour = glow(gold); // gilt edges
					else if (ink[c][y]) colour = inkC;
					else if (y >= 3 && y <= 11 && (y - 3) % 2 == 0) colour = 0xFF5A4E62; // staff lines
					else colour = shade(paper, 0.94f + hash(x, y, z, 1) * 0.08f);
					v.set(x, y, z, colour);
					// ink stands proud of the paper on the outside, so the notes catch the light
					if (y >= 0 && y < rows && ink[c][y]) {
						int ox = (int) Math.round((x + 0.5) * (R + 1.2) / d - 0.5), oz = (int) Math.round((z + 0.5) * (R + 1.2) / d - 0.5);
						if (!v.has(ox, y, oz)) v.set(ox, y, oz, inkC);
					}
				}
				// symbols taller than the paper (the clef) stick out above and below it
				for (int y = rows + 1; y < rows + 10; y++) if (ink[c][y]) v.set(x, y, z, inkC);
			}
		// A soft glow inside the ring, like light through paper.
		v.ring(-0.5, -0.5, 7, 7, R - 2.2, R - 1.5, (x, y, z) -> glow(0xFFFFE6A8));
		Model m = new Model();
		m.part(v, Anchor.HEAD).at(0, 9.4f, 0).rotate(-8, 0, 0).motion(Model.both(Model.bob(0.4f, 0.07f, 0), Model.spin(0.9f)));
		return m.icon(-20, 26);
	}

	// ---- the piano key wings ----

	/**
	 * One wing of piano keys for the +x side (side -1 mirrors it): a lacquered black arm with a gold edge, and
	 * hanging from it a fan of ivory keys, longest at the tip, with the black keys laid over the gaps in the
	 * piano's own pattern of twos and threes.
	 */
	static Voxels pianoWing(int side, double w) {
		Voxels v = new Voxels();
		double[] shoulder = {1, 2}, wrist = {w * 0.36, 15}, tip = {w * 0.98, 19};
		int n = 14;
		double[][] keyLine = new double[n][];
		for (int i = n - 1; i >= 0; i--) {
			double f = i / (double) (n - 1);
			double u = w * (0.03 + 0.95 * f);
			double v0 = u < wrist[0] ? shoulder[1] + (wrist[1] - shoulder[1]) * (u - shoulder[0]) / (wrist[0] - shoulder[0])
				: wrist[1] + (tip[1] - wrist[1]) * (u - wrist[0]) / (tip[0] - wrist[0]);
			v0 -= 1;
			double len = 15 + 15 * Math.pow(f, 0.8);
			double ang = Math.toRadians(-92 + 34 * f);
			double ex = u + Math.cos(ang) * len, ey = v0 + Math.sin(ang) * len;
			keyLine[i] = new double[] {u, v0, ex, ey, len, ang};
			for (int x = (int) Math.floor(Math.min(u, ex) - 3); x <= (int) Math.ceil(Math.max(u, ex) + 3); x++)
				for (int y = (int) Math.floor(Math.min(v0, ey) - 3); y <= (int) Math.ceil(Math.max(v0, ey) + 3); y++) {
					double[] d = Back.seg(x, y, u, v0, ex, ey);
					// square-ended keys with a rounded front edge
					if (d[0] > 1.5 || d[1] >= 1 && Math.hypot(x - ex, y - ey) > 1.5) continue;
					boolean edge = d[0] > 1.15;
					float t = (float) d[1];
					int c = mix(0xFFFFFDF7, 0xFFF4EEDD, t);
					c = shade(c, (edge ? 0.8f : 1.02f) * (0.98f + hash(x, y, i, 3) * 0.03f));
					if (t > 0.93) c = shade(c, 0.9f); // the worn key front
					v.set(side > 0 ? x : -1 - x, y, 0, c);
				}
		}
		// A thin dark line between each pair of keys, so every key reads on its own.
		for (int i = 0; i < n - 1; i++) {
			double[] a = keyLine[i], b = keyLine[i + 1];
			double u = (a[0] + b[0]) / 2, v0 = (a[1] + b[1]) / 2, len = Math.min(a[4], b[4]) - 0.5, ang = (a[5] + b[5]) / 2;
			for (double k = 0; k <= len; k += 0.4) {
				int x = (int) Math.floor(u + Math.cos(ang) * k + 0.5), y = (int) Math.floor(v0 + Math.sin(ang) * k + 0.5);
				int xx = side > 0 ? x : -1 - x;
				if (v.has(xx, y, 0)) v.set(xx, y, 0, 0xFF4A443C);
			}
		}
		// Black keys over the gaps: two, a gap, three, a gap (the gaps fall after E and B).
		for (int i = 0; i < n - 1; i++) {
			if (i % 7 == 2 || i % 7 == 6) continue;
			double[] a = keyLine[i], b = keyLine[i + 1];
			double u = (a[0] + b[0]) / 2, v0 = (a[1] + b[1]) / 2, len = Math.min(a[4], b[4]) * 0.42, ang = (a[5] + b[5]) / 2;
			double ex = u + Math.cos(ang) * len, ey = v0 + Math.sin(ang) * len;
			for (int x = (int) Math.floor(Math.min(u, ex) - 2); x <= (int) Math.ceil(Math.max(u, ex) + 2); x++)
				for (int y = (int) Math.floor(Math.min(v0, ey) - 2); y <= (int) Math.ceil(Math.max(v0, ey) + 2); y++) {
					double[] d = Back.seg(x, y, u, v0, ex, ey);
					if (d[0] > 0.85) continue;
					// glossy: a light streak down one side of each key
					int c = d[0] < 0.45 && d[1] < 0.9 ? 0xFF3A3846 : 0xFF121118;
					v.set(side > 0 ? x : -1 - x, y, -1, c);
				}
		}
		// The arm: black lacquer like the piano's lid, edged in gold, with a glowing gold note at the wrist.
		Voxels.Paint lacquer = (x, y, z) -> shade(0xFF16151C, 0.9f + hash(x, y, z, 8) * 0.25f);
		double s = side;
		v.tube(s * shoulder[0], shoulder[1] + 0.5, -1, s * wrist[0], wrist[1] + 0.5, -1.5, 1.8, 1.6, lacquer);
		v.tube(s * wrist[0], wrist[1] + 0.5, -1.5, s * tip[0], tip[1] + 0.5, -1, 1.6, 0.8, lacquer);
		Voxels.Paint goldP = (x, y, z) -> shade(0xFFE8B84A, 0.9f + hash(x, y, z, 9) * 0.2f);
		v.tube(s * shoulder[0], shoulder[1] + 2.4, -2.2, s * wrist[0], wrist[1] + 2.2, -2.6, 0.55, 0.55, goldP);
		v.tube(s * wrist[0], wrist[1] + 2.2, -2.6, s * tip[0], tip[1] + 1.4, -2, 0.55, 0.4, goldP);
		v.sphere(s * wrist[0], wrist[1] + 0.5, -3, 1.3, (x, y, z) -> glow(0xFFFFD86A));
		return v;
	}

	public static Model pianoWings() {
		Model m = new Model();
		for (int side = -1; side <= 1; side += 2) {
			m.part(pianoWing(side, 33), Anchor.BODY).at(side * 1.2f, -3.5f, -2.8f).overCape(side * 1.8f).motion(Model.flap(28, 9, 0.1f, side));
		}
		return m.icon(150, 12);
	}

}
