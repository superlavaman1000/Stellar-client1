package com.stellarclient.gui.title;

import com.stellarclient.hud.Theme;

/** Easing curves and timing helpers for the title screen. Everything works on wall-clock milliseconds. */
public final class Motion {
	private Motion() {
	}

	public static float clamp01(float t) {
		return t < 0 ? 0 : t > 1 ? 1 : t;
	}

	public static float outCubic(float t) {
		t = clamp01(t);
		float u = 1 - t;
		return 1 - u * u * u;
	}

	public static float inCubic(float t) {
		t = clamp01(t);
		return t * t * t;
	}

	public static float inOutCubic(float t) {
		t = clamp01(t);
		return t < 0.5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
	}

	/** Ease-out that overshoots a little and settles back: gives entrances a soft landing. */
	public static float outBack(float t) {
		t = clamp01(t);
		float c1 = 1.35f;
		float c3 = c1 + 1;
		float u = t - 1;
		return 1 + c3 * u * u * u + c1 * u * u;
	}

	/** Progress 0..1 of something that starts delay ms after start and takes duration ms. */
	public static float progress(long now, long start, int delay, int duration) {
		return clamp01((now - start - delay) / (float) Math.max(1, duration));
	}

	/** Moves value toward target with a time constant of about ms/4, independent of frame rate. */
	public static float follow(float value, float target, float dtMs, float ms) {
		if (ms <= 0) return target;
		return value + (target - value) * (1f - (float) Math.exp(-dtMs / (ms / 4f)));
	}

	public static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	/** Multiplies a colour's alpha by f (0..1). */
	public static int fade(int argb, float f) {
		return Theme.withAlpha(argb, Math.round(((argb >>> 24) & 0xFF) * clamp01(f)));
	}
}
