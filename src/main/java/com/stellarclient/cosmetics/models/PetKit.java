package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Voxels;
import org.joml.Matrix4f;

/**
 * Shared bits for building pets: shapes are sculpted in voxels (half a skin pixel each) around x = {@link #C},
 * and moved in pixels, so a point given in voxels has to be turned into pixels ({@link #px}) to pivot about it.
 */
final class PetKit {
	/** The middle of a pet across x and z: between voxel -1 and voxel 0. */
	static final double C = -0.5;

	private PetKit() {
	}

	/** A voxel coordinate (of voxel centres, like the shape tools take) in pixels. */
	static float px(double voxel) {
		return (float) ((voxel + 0.5) * 0.5);
	}

	static double sq(double d) {
		return d * d;
	}

	/** Fur, feathers, stone: the colour with a little light and dark from voxel to voxel. */
	static Voxels.Paint coat(int c, float amount, int salt) {
		return (x, y, z) -> shade(c, 1 - amount / 2 + hash(x, y, z, salt) * amount);
	}

	/** Smooth 0 to 1. */
	static float ease(float u) {
		u = Math.max(0, Math.min(1, u));
		return u * u * (3 - 2 * u);
	}

	/** How shut the eyes are (0 open, 1 shut) for blinks starting at these ticks of the idle loop. */
	static float blink(float t, float... starts) {
		for (float s : starts) {
			float u = ShoulderPets.window(t, s, 6);
			if (u >= 0) return (float) Math.min(1, Math.sin(Math.PI * u) * 1.6);
		}
		return 0;
	}

	/**
	 * Places an eyelid part: it comes down from its top edge (voxel y) as the eye shuts, and is tucked away
	 * to nothing at the point x, y, z (voxels, somewhere inside the head) while the eye is open.
	 */
	static void lid(Matrix4f m, float shut, double x, double top, double z) {
		if (shut <= 0.03f) {
			m.translate(px(x), px(top) - 0.6f, px(z) - 0.8f).scale(0.001f);
			return;
		}
		float ty = (float) ((top + 1) * 0.5);
		m.translate(0, ty, 0).scale(1, shut, 1).translate(0, -ty, 0);
	}

	/** Turns m about a point given in voxels: yaw around y, then pitch (nose down) around x, then roll around z (degrees). */
	static void pivot(Matrix4f m, double vx, double vy, double vz, double yaw, double pitch, double roll) {
		ShoulderPets.turn(m, px(vx), px(vy), px(vz), (float) yaw, (float) pitch, (float) roll);
	}

	/** Scales m about a point given in voxels. */
	static void squash(Matrix4f m, double vx, double vy, double vz, float sx, float sy, float sz) {
		m.translate(px(vx), px(vy), px(vz)).scale(sx, sy, sz).translate(-px(vx), -px(vy), -px(vz));
	}

	/** Repaints the front-most (highest z) voxel of the column at x, y; does nothing if the column is empty. */
	static void front(Voxels v, int x, int y, int argb) {
		for (int z = 40; z >= -40; z--) {
			if (v.has(x, y, z)) {
				v.set(x, y, z, argb);
				return;
			}
		}
	}

	/** The z of the front-most voxel of the column at x, y, or null. */
	static Integer frontZ(Voxels v, int x, int y) {
		for (int z = 40; z >= -40; z--) if (v.has(x, y, z)) return z;
		return null;
	}

	/** The y of the top-most voxel of the column at x, z, or null. */
	static Integer topY(Voxels v, int x, int z) {
		for (int y = 60; y >= -60; y--) if (v.has(x, y, z)) return y;
		return null;
	}

	/** A sine wave with a period in ticks, -1 to 1. */
	static float wave(float t, float period, float phase) {
		return (float) Math.sin(t * Math.PI * 2 / period + phase);
	}
}
