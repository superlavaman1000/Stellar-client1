package com.stellarclient.cosmetics.sky;

import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;

/**
 * One frame of a sky: the time and weather, and the list of sections to draw, in order, each with its placement
 * (round the camera) and tint. Rain and thunder dim and grey everything here, so every sky handles them the same.
 */
public final class SkyFrame {
	public static final class Draw {
		public final int section;
		public final Matrix4f placement;
		public float r, g, b, a;

		Draw(int section, Matrix4f placement, float r, float g, float b, float a) {
			this.section = section;
			this.placement = placement;
			this.r = r;
			this.g = g;
			this.b = b;
			this.a = a;
		}
	}

	/** Seconds since the sky started (0 with animation off). */
	public float time;
	/** 0 by day, 1 by night, in between at dawn and dusk. */
	public float night;
	public float day;
	/** 0 to 1. */
	public float rain, thunder;
	/** Whether moving parts move (Animated skies). */
	public boolean animate;
	final List<Draw> draws = new ArrayList<>();

	void reset(float time, float night, float rain, float thunder, boolean animate) {
		this.time = time;
		this.night = night;
		this.day = 1 - night;
		this.rain = rain;
		this.thunder = thunder;
		this.animate = animate;
		draws.clear();
		haze = -1;
	}

	/**
	 * The alpha for the night base layer drawn under the day one. Both fade out at the horizon, so a night layer at
	 * full strength under a full day one would show through the fade as a dark band; it is gone by full day.
	 */
	public float under() {
		return Math.min(1, night * 4);
	}

	/** Draws a panorama layer turned yaw degrees round the vertical (so its horizon fade stays put), at alpha. */
	public void layer(int layer, float yaw, float alpha) {
		if (alpha <= 0.002f) return;
		add(layer, new Matrix4f().rotationY((float) Math.toRadians(yaw)), 1, 1, 1, alpha);
	}

	/** Draws a section placed by m (null: as built), tinted r, g, b and alpha. */
	public void add(int section, Matrix4f m, float r, float g, float b, float a) {
		if (a <= 0.002f) return;
		// weather: rain greys and dims the sky towards the fog colour behind it, thunder more so
		float dim = 1 - 0.28f * rain - 0.22f * thunder;
		float clear = 1 - 0.42f * rain - 0.2f * thunder;
		draws.add(new Draw(section, m == null ? new Matrix4f() : m, r * dim, g * dim, b * dim, Math.min(1, a) * clear));
	}

	/** The same, without the weather (lightning lights the storm itself). */
	public void addLit(int section, Matrix4f m, float r, float g, float b, float a) {
		if (a <= 0.002f) return;
		draws.add(new Draw(section, m == null ? new Matrix4f() : m, r, g, b, Math.min(1, a)));
	}

	/** Where in the draws the haze below the horizon goes, or -1: over everything. */
	private int haze = -1;

	/** Hides what was drawn so far where it lies below the horizon. What comes after (petals, bubbles, near things) shows there too. */
	public void horizon() {
		haze = draws.size();
	}

	/** Puts the haze in its place, in the fog's colour. */
	void addHaze(int section, float r, float g, float b) {
		if (section >= 0) draws.add(haze < 0 ? draws.size() : haze, new Draw(section, new Matrix4f(), r, g, b, 1));
	}

	public List<Draw> draws() {
		return draws;
	}
}
