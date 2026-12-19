package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.voxel.Voxels.glow;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Chain;
import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Model.Anchor;
import com.stellarclient.cosmetics.voxel.Voxels;

/**
 * Scarves and bandanas. Half-pixel voxels on the body (x -8..7, y -24..-1, z -4..3; the jacket layer one
 * voxel more): the wrap sits on the shoulders round the neck, and the loose ends are {@link Chain}s that hang
 * down the back and fly out behind like the cloth capes do.
 */
public final class Neck {
	static final double C = -0.5;

	private Neck() {
	}

	/** Cloth colour by position along the scarf (rows from the neck) and across it. */
	@FunctionalInterface
	interface Weave {
		int at(int along, int across, int x, int y, int z);
	}

	/** The wrap: a soft roll round the neck, thicker at the back, resting on the shoulders. */
	static Voxels wrap(Weave weave, double bulk) {
		Voxels v = new Voxels();
		for (int x = -12; x <= 11; x++)
			for (int z = -8; z <= 7; z++)
				for (int y = -6; y <= -1; y++) {
					double d = Voxels.squircle((x - C) / (9.6 + bulk), (z - C) / (5.7 + bulk), 3.2);
					if (d > 1) continue;
					// rounded top and bottom edges
					double edge = Math.abs(y + 3.5) / 2.5;
					if (d > 1 - 0.16 * edge * edge) continue;
					if (Math.abs(x - C) < 8.6 && Math.abs(z - C) < 4.6) continue; // the body and its jacket layer
					if (Math.abs(x - C) > 8.2) continue; // the arms start here
					int around = (int) Math.round(Math.atan2(z - C, x - C) * 7);
					v.set(x, y, z, weave.at(around, y + 6, x, y, z));
				}
		return v;
	}

	/** How a scarf end moves: hangs, lifts and trails as you run, ripples, swings out on turns. */
	static Chain.Bend flutter(int joints, float lightness, float phase) {
		return (pose, u, i, out) -> {
			float run = 1 - pose.prone;
			// like the cloth cape: the top follows at once, the rest lags and trails
			float top = (5 + pose.lean * 0.42f + pose.lift * 0.5f) * run;
			float lag = (5 + pose.drag * 0.42f) * run;
			float follow = i == 0 ? top + (pose.cape ? 5 : 0) : (lag - top) * 0.7f / joints + (7 + 9 * pose.move) * 2 * u / joints * lightness;
			float wave = (float) Math.sin(pose.phase * 1.0f - u * 4.4f + phase) * (2.2f + 6.5f * pose.move) * lightness * (0.4f + u);
			out[0] = follow + wave;
			out[1] = (float) Math.sin(pose.phase * 0.57f + phase * 2 - u * 2.2f) * (1.2f + 3.2f * pose.move) * (0.3f + u) - pose.dragSide * 1.1f / joints;
			out[2] = (float) Math.sin(pose.phase * 0.43f + phase - u * 3f) * (2 + 5 * pose.move) * u;
		};
	}

	/**
	 * A scarf end hanging down the back from the wrap: {@code x0} its left edge (voxels), {@code width} and
	 * {@code length} in voxels, {@code fringe} whether it ends in tassels.
	 */
	static void tail(Model m, Weave weave, int x0, int width, int length, boolean fringe, float lightness, float phase) {
		Voxels v = new Voxels();
		int top = -4;
		for (int k = 0; k < length; k++) {
			int y = top - k;
			for (int i = 0; i < width; i++) {
				boolean tassel = fringe && k >= length - 3;
				if (tassel && Math.floorMod(i, 2) == 1) continue;
				// a soft fold down the middle: the edges sit a voxel proud
				int z = -7 - ((i == 0 || i == width - 1) && !tassel && width > 3 ? 1 : 0);
				int c = weave.at(k, i, x0 + i, y, z);
				v.set(x0 + i, y, -7, c);
				if (z != -7) v.set(x0 + i, y, z, shade(c, 1.06f));
			}
		}
		double cx = x0 + (width - 1) / 2.0;
		int joints = Math.max(3, length / 3);
		Chain.add(m, v, Anchor.BODY, t -> new double[] {cx, top - t * (length - 1), -7}, joints, 0, flutter(joints, lightness, phase));
	}

	/** A long red wanderer's scarf, knitted in ribs, with two ends that stream out behind you. */
	public static Model wandererScarf() {
		Weave knit = (along, across, x, y, z) -> {
			boolean rib = Math.floorMod(across + along / 2, 2) == 0;
			boolean band = along >= 27 && along <= 29;
			return shade(band ? 0xFFF3E3B4 : 0xFFC3272B, (rib ? 0.86f : 1.0f) + hash(x, y, z, 1) * 0.12f);
		};
		Model m = new Model();
		m.part(wrap((a, h, x, y, z) -> shade(0xFFC3272B, (Math.floorMod(a + h, 2) == 0 ? 0.84f : 1.0f) + hash(x, y, z, 1) * 0.12f), 0.6), Anchor.BODY).fit(Model.Fit.WRAP);
		tail(m, knit, -7, 6, 34, true, 1.0f, 0);
		tail(m, knit, 1, 6, 26, true, 1.15f, 1.9f);
		return m.icon(150, 12).iconTime(30);
	}

	/** A red paisley bandana tied round the neck: a point down the chest, a knot behind with two short ends. */
	public static Model bandana() {
		Model m = new Model();
		Voxels v = new Voxels();
		Weave paisley = (along, across, x, y, z) -> {
			int k = Math.floorMod(x * 3 + y * 5, 11);
			if (k == 0) return 0xFFF7F2E8;
			if (k == 4 && Math.floorMod(x + y, 3) == 0) return 0xFF16161C;
			return shade(0xFFC62828, 0.9f + hash(x, y, z, 1) * 0.12f);
		};
		// the folded band round the neck
		for (int x = -10; x <= 9; x++)
			for (int z = -6; z <= 5; z++)
				for (int y = -4; y <= -1; y++) {
					double d = Voxels.squircle((x - C) / 9.7, (z - C) / 5.7, 3.4);
					if (d > 1 || Math.abs(x - C) < 8.6 && Math.abs(z - C) < 4.6 || Math.abs(x - C) > 8.2) continue;
					v.set(x, y, z, paisley.at(0, 0, x, y, z));
				}
		// the triangle down the chest, with a white border and a fold line
		for (int y = -15; y <= -3; y++) {
			double half = 8.2 * (y + 15.5) / 12.5;
			for (int x = -9; x <= 8; x++) {
				double px = Math.abs(x - C);
				if (px > half) continue;
				boolean border = px > half - 1.3;
				int c = border ? 0xFFF7F2E8 : paisley.at(0, 0, x, y, 5);
				v.set(x, y, 5, shade(c, y > -6 ? 0.92f : 1f));
				if (y > -6 && px < half - 1) v.set(x, y, 6, shade(c, 1.05f));
			}
		}
		// the knot at the nape
		v.ellipsoid(C, -3, -7.2, 2.2, 1.7, 1.5, (x, y, z) -> shade(0xFFC62828, 0.84f + hash(x, y, z, 2) * 0.16f));
		m.part(v, Anchor.BODY).fit(Model.Fit.WRAP);
		Weave end = (along, across, x, y, z) -> along >= 7 ? 0xFFF7F2E8 : paisley.at(0, 0, x, y, z);
		for (int s = -1; s <= 1; s += 2) {
			Voxels e = new Voxels();
			for (int k = 0; k < 9; k++) for (int i = 0; i < 3; i++) {
				int x = (s > 0 ? 1 : -4) + i + s * (k / 3);
				e.set(x, -5 - k, -8, end.at(k, i, x, -5 - k, -8));
			}
			double cx = s > 0 ? 2 : -3;
			int sd = s;
			Chain.add(m, e, Anchor.BODY, t -> new double[] {cx + sd * 2.6 * t, -5 - 8 * t, -8}, 3, 0, flutter(3, 1.3f, s));
		}
		return m.icon(-24, 10);
	}

	/** A scarf striped in the Stellar colours with glowing stars along it, one long end flying behind. */
	public static Model stellarScarf() {
		Weave stripes = (along, across, x, y, z) -> {
			int band = Math.floorMod(along, 12);
			int c = band < 5 ? 0xFF7C4DE8 : band < 6 ? 0xFFF1ECFF : band < 11 ? 0xFF1FB6D6 : 0xFFF1ECFF;
			// a little four-point star on every other purple band
			if (Math.floorMod(along, 24) < 5 && band >= 1 && band <= 3) {
				int ax = across - 3, ay = band - 2;
				if (ax == 0 || ay == 0 && Math.abs(ax) <= 1) return glow(0xFFFFF3B0);
			}
			return shade(c, 0.9f + hash(x, y, z, 1) * 0.12f);
		};
		Model m = new Model();
		m.part(wrap((a, h, x, y, z) -> shade(Math.floorMod(a, 6) < 3 ? 0xFF7C4DE8 : 0xFF1FB6D6, (h % 2 == 0 ? 0.88f : 1.0f) + hash(x, y, z, 1) * 0.1f), 0.8), Anchor.BODY)
			.fit(Model.Fit.WRAP);
		tail(m, stripes, -3, 7, 40, true, 1.1f, 0.6f);
		return m.icon(150, 12).iconTime(30);
	}

	/** A chunky candy-striped winter scarf with a snowflake on each end and fat pompoms. */
	public static Model winterScarf() {
		int red = 0xFFD42A2A, white = 0xFFF6F6F8, green = 0xFF1F8A3E;
		Weave candy = (along, across, x, y, z) -> {
			if (along >= 14 && along <= 20) {
				// a snowflake panel
				int ax = across - 3, ay = along - 17;
				boolean flake = ax == 0 && Math.abs(ay) <= 3 || ay == 0 && Math.abs(ax) <= 3 || Math.abs(ax) == Math.abs(ay) && Math.abs(ax) <= 2;
				return flake ? white : shade(green, 0.9f + hash(x, y, z, 2) * 0.12f);
			}
			boolean stripe = Math.floorMod(along + across, 6) < 3;
			return shade(stripe ? red : white, (Math.floorMod(across, 2) == 0 ? 0.9f : 1.0f) + hash(x, y, z, 1) * 0.08f);
		};
		Model m = new Model();
		m.part(wrap((a, h, x, y, z) -> shade(Math.floorMod(a + h, 6) < 3 ? red : white, 0.9f + hash(x, y, z, 1) * 0.1f), 1.0), Anchor.BODY).fit(Model.Fit.WRAP);
		for (int s = -1; s <= 1; s += 2) {
			int x0 = s > 0 ? 1 : -8, len = s > 0 ? 22 : 26;
			Voxels v = new Voxels();
			for (int k = 0; k < len; k++) for (int i = 0; i < 7; i++) {
				int c = candy.at(k, i, x0 + i, -4 - k, -7);
				v.set(x0 + i, -4 - k, -7, c);
				if (i == 0 || i == 6) v.set(x0 + i, -4 - k, -8, shade(c, 1.05f));
			}
			// a pompom on the end
			v.sphere(x0 + 3, -4 - len - 1.5, -7.5, 2.6, (x, y, z) -> shade(hash(x, y, z, 5) > 0.5 ? white : 0xFFE4E6EE, 0.94f + hash(x, y, z, 6) * 0.08f));
			double cx = x0 + 3;
			int joints = len / 3;
			Chain.add(m, v, Anchor.BODY, t -> new double[] {cx, -4 - t * (len + 2), -7}, joints, 0, flutter(joints, 0.8f, s * 1.3f));
		}
		return m.icon(150, 12).iconTime(30);
	}
}
