package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;
import org.joml.Matrix4f;

/**
 * One custom sky: its painted panorama layers (layer 0 by day, layer 1 by night, more for skies that need them),
 * its strips and sprites, the extra geometry it adds (stars, curtains, bands, petals, bolts) and what it draws each
 * frame. Shop pictures are drawn from the same texture and geometry (see {@link SkyPicture}), so they look like
 * the sky in the game.
 */
public abstract class SkyArt {
	/** Panorama layers in the atlas. */
	public int layers() {
		return 2;
	}

	/** A layer's colour (ARGB, alpha is how opaque) looking along the unit direction x, y, z (y up). */
	public abstract int paint(int layer, float x, float y, float z);

	/** Whether a layer fades out just below the horizon, so terrain fog meets it without a line. */
	public boolean fades(int layer) {
		return true;
	}

	/** A strip's colour at u (0 to 1, must tile), v (0 top to 1 bottom). */
	public int strip(int k, float u, float v) {
		return 0;
	}

	/** A sprite's colour at u, v (0 to 1). */
	public int sprite(int k, float u, float v) {
		return Sprites.generic(k, u, v);
	}

	/** Adds the sky's own geometry after the panorama cubes (one per layer, sections 0 and up). */
	public void mesh(SkyMesh m) {
	}

	/** What to draw this frame. By default the night panorama, then the day one fading in over it. */
	public void frame(SkyFrame f) {
		f.layer(1, 0, f.under());
		f.layer(0, 0, f.day);
	}

	/** True when the sky moves (curtains, drifting clouds, shooting stars...). */
	public abstract boolean animated();

	/** Whether vanilla's stars are hidden under this sky (it brings its own). */
	public boolean ownStars() {
		return true;
	}

	// ------------------------------------------------------------------ pictures (shop cards, the stage)

	/** The time of day its picture shows: 0 day, 1 night. */
	public float pictureNight() {
		return 1;
	}

	/** Which way its picture looks: azimuth 0 to 1 (0 north, 0.25 east). */
	public float pictureAzimuth() {
		return 0;
	}

	/** How far up its picture looks (radians). */
	public float picturePitch() {
		return 0.42f;
	}

	/** The moment (seconds) its picture catches, for moving skies. */
	public float pictureTime() {
		return 20;
	}

	/** The fog colour behind the sky's horizon in its picture: vanilla's, pulled towards the sky's as in the game. */
	public int pictureFog(float night) {
		return mix(mix(0xFFC4D8F0, 0xFF0B0E16, night), fog(night), fogPull(night) * (1 - 0.45f * (1 - Math.abs(night * 2 - 1))));
	}

	/**
	 * The colour the world's fog leans to under this sky (so distant terrain meets its horizon): by default the
	 * average colour of the day and night layers just above the horizon.
	 */
	public int fog(float night) {
		int[] h = horizon;
		if (h == null) horizon = h = new int[] {average(0), average(1)};
		return mix(h[0], h[1], night);
	}

	/** How far vanilla's fog colour is pulled to the sky's (0 none, 1 all the way) in clear weather. */
	public static float fogPull(float night) {
		return 0.8f - 0.3f * night;
	}

	private int[] horizon;

	private int average(int layer) {
		float r = 0, g = 0, b = 0;
		int n = 0;
		for (int i = 0; i < 96; i++) {
			for (float y : new float[] {0.02f, 0.05f, 0.09f}) {
				float[] d = dir((i + 0.5f) / 96, y);
				int c = paint(layer, d[0], d[1], d[2]);
				r += c >> 16 & 255;
				g += c >> 8 & 255;
				b += c & 255;
				n++;
			}
		}
		return rgb(Math.round(r / n), Math.round(g / n), Math.round(b / n));
	}

	/** The far hills under the picture's sky. */
	public int pictureGround(float night) {
		return mix(0xFF2E4636, 0xFF070A10, night);
	}

	// ------------------------------------------------------------------ helpers for skies

	/** A point on the sphere (unit) at azimuth (0 to 1) and height y (-1 to 1). */
	static float[] dir(float azimuth, float y) {
		double a = azimuth * Math.PI * 2;
		float h = (float) Math.sqrt(Math.max(0, 1 - y * y));
		return new float[] {(float) Math.sin(a) * h, y, (float) -Math.cos(a) * h};
	}

	/**
	 * Scatters count stars as sprites into the section being built, evenly over the sky above height minY: mostly
	 * small and faint, a few large and bright, in the given tints.
	 */
	static void scatterStars(SkyMesh m, Random rnd, int count, float minY, float small, float large, int... tints) {
		for (int i = 0; i < count; i++) {
			float y = minY + (1 - minY) * rnd.nextFloat();
			float[] d = dir(rnd.nextFloat(), y);
			float k = (float) Math.pow(rnd.nextFloat(), 3.2);
			float size = small + (large - small) * k;
			float bright = 0.45f + 0.55f * (float) Math.pow(rnd.nextFloat(), 0.7) * (0.6f + 0.4f * k);
			// fainter towards the horizon, as through more air
			bright *= 0.45f + 0.55f * smooth(-0.02f, 0.35f, y);
			int tint = tints[rnd.nextInt(tints.length)];
			m.sprite(SkyAtlas.STAR, d[0], d[1], d[2], 90, size, rnd.nextFloat() * 6.28f, argb(Math.round(bright * 255), tint));
		}
	}

	/** Twinkling: 1 on average, wavering by depth at its own pace. */
	static float twinkle(float time, float pace, float phase, float depth) {
		return 1 - depth * 0.5f * (1 + (float) Math.sin(time * pace + phase));
	}

	/** A turn round the vertical axis, degrees. */
	static Matrix4f yaw(float degrees) {
		return new Matrix4f().rotationY((float) Math.toRadians(degrees));
	}

	/** A soft round glow (a moon's halo, a galaxy's core) around a direction: 0 to 1. */
	static float glow(float x, float y, float z, float[] at, float radius) {
		float d = angle(x, y, z, at[0], at[1], at[2]);
		return (float) Math.exp(-(d * d) / (radius * radius));
	}

	/** Cloud cover at a direction: soft-edged fractal clouds, 0 (clear) to 1, coverage 0 to 1. */
	static float clouds(float x, float y, float z, float scale, float coverage, float softness, int salt) {
		// clouds sit on a flattened dome, so they stretch out towards the horizon as real ones do
		float k = 1 / Math.max(0.12f, y + 0.12f);
		float n = fbm(x * k * scale, y * 0.5f, z * k * scale, 6, salt) * 0.5f + 0.5f;
		return smooth(1 - coverage, 1 - coverage + softness, n);
	}
}
