package com.stellarclient.cosmetics.voxel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A bendy strip of parts: a tail, the loose ends of a scarf. The shape is sculpted once along a curve, cut
 * across the curve into segments, and each segment turns a little at its joint, carrying the rest of the chain
 * with it, so a sway runs down it like a wave.
 */
public final class Chain {
	private Chain() {
	}

	/** The turn at one joint of a chain. */
	@FunctionalInterface
	public interface Bend {
		/**
		 * @param u how far along the chain the joint is: 0 the root, 1 the tip
		 * @param i the joint's index
		 * @param out degrees: [0] lift (up and back, in the wearer's front-to-back plane), [1] wag (sideways),
		 *            [2] twist (around the chain's own direction)
		 */
		void at(Model.Pose pose, float u, int i, float[] out);
	}

	/**
	 * Cuts {@code whole} into {@code segments} pieces along {@code curve} (voxel coordinates, t from 0 at the
	 * root to 1 at the tip: the curve the shape was swept along) and adds them to the model as a chain.
	 * Each piece reaches {@code overlap} voxels back into the one before it, so no gap opens on the outside of
	 * a bend.
	 */
	public static List<Model.Part> add(Model model, Voxels whole, Model.Anchor anchor, Voxels.Curve curve, int segments, double overlap, Bend bend) {
		int samples = segments * 24;
		double[][] pts = new double[samples + 1][];
		double[] arc = new double[samples + 1];
		for (int i = 0; i <= samples; i++) {
			pts[i] = curve.at(i / (double) samples);
			if (i > 0) arc[i] = arc[i - 1] + Math.sqrt(sq(pts[i][0] - pts[i - 1][0]) + sq(pts[i][1] - pts[i - 1][1]) + sq(pts[i][2] - pts[i - 1][2]));
		}
		double length = Math.max(1e-6, arc[samples]);
		Voxels[] cut = new Voxels[segments];
		for (int k = 0; k < segments; k++) cut[k] = new Voxels(whole.res);
		for (Map.Entry<Long, Integer> e : whole.cells.entrySet()) {
			long key = e.getKey();
			int x = (int) ((key >>> 42) & 0x1FFFFF) - 4096, y = (int) ((key >>> 21) & 0x1FFFFF) - 4096, z = (int) (key & 0x1FFFFF) - 4096;
			int best = 0;
			double bestD = Double.MAX_VALUE;
			for (int i = 0; i <= samples; i++) {
				double d = sq(x - pts[i][0]) + sq(y - pts[i][1]) + sq(z - pts[i][2]);
				if (d < bestD) {
					bestD = d;
					best = i;
				}
			}
			double s = arc[best];
			for (int k = 0; k < segments; k++) {
				double from = length * k / segments - (k == 0 ? 1e9 : overlap), to = length * (k + 1) / segments;
				if (s >= from && (s < to || k == segments - 1)) cut[k].set(x, y, z, e.getValue());
			}
		}
		// Each joint: where it is (pixels), which way the chain runs there, and the axis a sideways wag turns about.
		float res = whole.res;
		float[][] joint = new float[segments][9];
		float[] us = new float[segments];
		for (int k = 0; k < segments; k++) {
			int i = k * 24;
			double[] p = pts[i], a = pts[Math.max(0, i - 2)], b = pts[Math.min(samples, i + 2)];
			double tx = b[0] - a[0], ty = b[1] - a[1], tz = b[2] - a[2];
			double tl = Math.max(1e-6, Math.sqrt(tx * tx + ty * ty + tz * tz));
			tx /= tl;
			ty /= tl;
			tz /= tl;
			// tangent x (1, 0, 0): up-and-down for a chain that runs back, front-to-back for one that hangs
			double nx = 0, ny = tz, nz = -ty;
			double nl = Math.sqrt(ny * ny + nz * nz);
			if (nl < 1e-3) {
				ny = 1;
				nz = 0;
				nl = 1;
			}
			joint[k] = new float[] {(float) (p[0] + 0.5) * res, (float) (p[1] + 0.5) * res, (float) (p[2] + 0.5) * res,
				(float) tx, (float) ty, (float) tz, (float) nx, (float) (ny / nl), (float) (nz / nl)};
			us[k] = segments == 1 ? 0 : k / (float) (segments - 1);
		}
		float[] turn = new float[3];
		List<Model.Part> parts = new ArrayList<>();
		for (int k = 0; k < segments; k++) {
			if (cut[k].size() == 0) continue;
			int upTo = k;
			parts.add(model.part(cut[k], anchor).sway((m, pose) -> {
				for (int j = 0; j <= upTo; j++) {
					turn[0] = turn[1] = turn[2] = 0;
					bend.at(pose, us[j], j, turn);
					float[] q = joint[j];
					m.translate(q[0], q[1], q[2]);
					if (turn[1] != 0) m.rotate((float) Math.toRadians(turn[1]), q[6], q[7], q[8]);
					if (turn[0] != 0) m.rotateX((float) Math.toRadians(turn[0]));
					if (turn[2] != 0) m.rotate((float) Math.toRadians(turn[2]), q[3], q[4], q[5]);
					m.translate(-q[0], -q[1], -q[2]);
				}
			}));
		}
		return parts;
	}

	private static double sq(double d) {
		return d * d;
	}
}
