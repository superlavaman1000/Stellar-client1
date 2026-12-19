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
 * Tails. Half-pixel voxels on the body (x -8..7, y -24..-1, z -4..3): a tail grows out of the lower back
 * (around y -21, z -4) and is a {@link Chain}, so it sways as it idles, wags wider as you walk, streams out
 * behind when you run and swings out on turns.
 */
public final class Tails {
	static final double C = -0.5;

	private Tails() {
	}

	/**
	 * The usual tail motion. {@code wag} is the idle sway in degrees per joint, {@code stream} how readily
	 * running lifts it (a heavy tail less), {@code curl} how much the tip keeps flicking.
	 */
	static Chain.Bend bend(int joints, float wag, float stream, float curl) {
		return (pose, u, i, out) -> {
			float live = 1 + 1.6f * pose.move;
			// a wave that runs from the root to the tip
			out[1] = (float) Math.sin(pose.phase * 0.5f - u * 2.6f) * wag * live * (0.45f + u)
				+ (float) Math.sin(pose.phase * 0.23f + 1.3f) * wag * 0.5f
				- pose.dragSide * 1.5f / joints;
			float lift = pose.drag * stream / joints * (1 - pose.prone) + pose.lift * 0.22f / joints;
			if (pose.sneak) lift -= 14f / joints;
			// gliding or swimming, it trails straight out behind
			lift += (i == 0 ? pose.prone * -62f : 0);
			out[0] = lift + (float) Math.sin(pose.phase * 0.31f - u * 1.9f) * curl * (0.3f + u) * live;
		};
	}

	private static Model finish(Model m, Voxels v, Voxels.Curve curve, int joints, Chain.Bend bend, float yaw) {
		for (Model.Part p : Chain.add(m, v, Anchor.BODY, curve, joints, 1.6, bend)) p.fit(Model.Fit.NONE);
		return m.icon(yaw, 10).iconTime(20);
	}

	/** A big brush of a fox tail: russet fur, darker along the top, cream underneath, a white tip. */
	public static Model foxTail() {
		Voxels v = new Voxels();
		Voxels.Curve curve = t -> new double[] {C, -21 - 14 * t + 27 * t * t, -2 - 34 * t + 6 * t * t};
		v.sweep(curve, t -> 2.2 + 6.4 * Math.pow(Math.sin(Math.PI * Math.pow(t, 0.62)), 1.2), 200, (t, x, y, z) -> {
			double[] c = curve.at(t);
			// tufts: the outline is ragged
			double r = Math.hypot(Math.hypot(x - c[0], y - c[1]), z - c[2]);
			double edge = 2.2 + 6.4 * Math.pow(Math.sin(Math.PI * Math.pow(t, 0.62)), 1.2);
			if (r > edge - 1.2 && hash(x, y, z, 3) > 0.62) return 0;
			float n = hash(x, y, z, 1);
			double tip = t + (hash(x / 2, y / 2, z / 2, 2) - 0.5) * 0.12;
			if (tip > 0.68) return shade(0xFFFBF6EC, 0.9f + n * 0.12f);
			boolean under = y < c[1] - edge * 0.45;
			boolean top = y > c[1] + edge * 0.5;
			int fur = under ? 0xFFF0D2A4 : top ? 0xFFB9501C : 0xFFE0762A;
			return shade(fur, 0.86f + n * 0.24f);
		});
		return finish(new Model(), v, curve, 7, bend(7, 3.2f, 0.26f, 1.6f), 125);
	}

	/** A slim grey tabby tail that curls up into a question mark, ringed with darker stripes. */
	public static Model catTail() {
		Voxels v = new Voxels();
		Voxels.Curve curve = t -> {
			double hook = Math.max(0, t - 0.68) / 0.32;
			return new double[] {C, -21 - 7 * t + 36 * t * t - 7 * hook * hook, -3 - 16 * Math.sin(t * 1.9) + 4 * hook * hook};
		};
		v.sweep(curve, t -> 2.1 - 0.4 * t, 200, (t, x, y, z) -> {
			double band = t * 13;
			boolean stripe = band - Math.floor(band) < 0.36 && t > 0.08;
			double[] c = curve.at(t);
			int fur = t > 0.93 ? 0xFF3A3A44 : stripe ? 0xFF4C4C58 : z > c[2] + 0.6 ? 0xFFB9B9C4 : 0xFF8E8E9C;
			return shade(fur, 0.88f + hash(x, y, z, 1) * 0.2f);
		});
		return finish(new Model(), v, curve, 8, bend(8, 4.2f, 0.16f, 2.4f), 120);
	}

	/** A heavy dragon tail: emerald scales, a pale plated underside, a row of bone spines and a spade at the tip. */
	public static Model dragonTail() {
		Voxels v = new Voxels();
		Voxels.Curve curve = t -> new double[] {C, -20 - 24 * t + 12 * t * t * t, -2 - 35 * t + 5 * t * t};
		Voxels.Radius rad = t -> 4.9 * Math.pow(1 - t, 0.85) + 1.0;
		v.sweep(curve, rad, 220, (t, x, y, z) -> {
			double[] c = curve.at(t);
			double r = rad.at(t);
			boolean belly = y < c[1] - r * 0.35 && z > c[2] - r * 0.6;
			if (belly) return shade(Math.floorMod((int) Math.floor(t * 34), 2) == 0 ? 0xFFE6D79A : 0xFFCDB872, 0.9f + hash(x, y, z, 2) * 0.1f);
			boolean dark = Math.floorMod(x + Math.floorMod(z + y, 2), 2) == 0;
			return shade(mix(0xFF2FA37A, 0xFF176B58, (float) t), (dark ? 0.84f : 1.02f) + hash(x, y, z, 1) * 0.1f);
		});
		// spines along the top, shrinking towards the tip
		for (int i = 0; i < 9; i++) {
			double t = 0.06 + i * 0.095;
			double[] c = curve.at(t), d = curve.at(t + 0.02);
			double ty = d[1] - c[1], tz = d[2] - c[2], tl = Math.hypot(ty, tz);
			// the normal that points up and back from the tail
			double ny = -tz / tl, nz = ty / tl;
			if (ny < 0) {
				ny = -ny;
				nz = -nz;
			}
			double r = rad.at(t), h = 4.2 * (1 - t) + 1.4;
			v.tube(C, c[1] + ny * (r - 0.6), c[2] + nz * (r - 0.6), C, c[1] + ny * (r + h) - 0.8, c[2] + nz * (r + h) - 1.4, 1.25 * (1 - t) + 0.6, 0.3,
				(x, y, z) -> shade(0xFFEDE3C4, 0.88f + hash(x, y, z, 4) * 0.14f));
		}
		// the spade: a flat arrowhead
		double[] end = curve.at(1), before = curve.at(0.96);
		double ty = end[1] - before[1], tz = end[2] - before[2], tl = Math.hypot(ty, tz);
		ty /= tl;
		tz /= tl;
		for (int k = -1; k <= 9; k++) {
			double w = k < 3 ? 1.5 + k * 1.3 : 5.4 * (1 - (k - 3) / 7.0);
			for (int x = (int) Math.floor(C - w); x <= (int) Math.ceil(C + w); x++) {
				if (Math.abs(x - C) > w) continue;
				int y = (int) Math.round(end[1] + ty * k), z = (int) Math.round(end[2] + tz * k);
				for (int dy = 0; dy <= 1; dy++) v.set(x, y + dy, z, shade(Math.abs(x - C) > w - 1.2 ? 0xFF0F4F45 : 0xFF2FA37A, 0.9f + hash(x, y, z, 5) * 0.14f));
			}
		}
		return finish(new Model(), v, curve, 8, bend(8, 2.2f, 0.14f, 0.9f), 125);
	}

	/** A thin crimson devil's tail that whips about, ending in a barbed point with a faint ember glow. */
	public static Model devilTail() {
		Voxels v = new Voxels();
		Voxels.Curve curve = t -> new double[] {C + 6 * Math.sin(t * 5.2) * t, -21 - 16 * t + 32 * t * t, -3 - 22 * Math.sin(t * 2.4)};
		v.sweep(curve, t -> 1.6 - 0.6 * t, 220, (t, x, y, z) -> shade(mix(0xFF8E1022, 0xFFD0232F, (float) t), 0.86f + hash(x, y, z, 1) * 0.22f));
		// the barb: a flat heart-shaped point facing the way the tail ends
		double[] end = curve.at(1), before = curve.at(0.95);
		double dx = end[0] - before[0], dy = end[1] - before[1], dz = end[2] - before[2];
		double dl = Math.sqrt(dx * dx + dy * dy + dz * dz);
		dx /= dl;
		dy /= dl;
		dz /= dl;
		for (int k = -1; k <= 8; k++) {
			double w = k < 2 ? 2.2 + k * 1.4 : 5.0 * (1 - (k - 2) / 7.0);
			for (double s = -w; s <= w; s += 0.5) {
				// spread sideways, perpendicular to the tail in the horizontal plane
				int x = (int) Math.round(end[0] + dx * k + s * dz), y = (int) Math.round(end[1] + dy * k), z = (int) Math.round(end[2] + dz * k - s * dx);
				boolean rim = Math.abs(s) > w - 1.1;
				for (int e = 0; e <= 1; e++) v.set(x, y + e, z, rim ? shade(0xFF5E0A16, 0.95f) : k > 2 && Math.abs(s) < 1 ? glow(0xFFFF7A3D) : shade(0xFFC21D2B, 0.9f + hash(x, y, z, 2) * 0.16f));
			}
		}
		return finish(new Model(), v, curve, 9, bend(9, 5.0f, 0.12f, 3.2f), 120);
	}
}
