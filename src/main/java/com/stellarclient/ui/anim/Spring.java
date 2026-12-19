package com.stellarclient.ui.anim;

import com.stellarclient.ui.Tokens;

/**
 * A damped spring that chases a target: hover glow, toggle knobs, sliding tab indicators, scrolling,
 * parallax. Owned by the component that uses it (no global maps). Fixed 1/240 s substeps keep it stable
 * at any frame rate. With "Reduce motion" it snaps to the target.
 *
 * <p>Presets: {@link #hover()} (≈120 ms, no overshoot), {@link #toggle()} (≈150 ms), {@link #smooth()}
 * (scroll, indicators), {@link #slow()} (parallax, avatar look).
 */
public final class Spring {
	public float x;
	public float v;
	private final float k;
	private final float zeta;
	private boolean init;

	/** stiffness k (higher = faster), damping ratio (1 = no overshoot, lower = a little bounce). */
	public Spring(float stiffness, float dampingRatio) {
		this.k = stiffness;
		this.zeta = dampingRatio;
	}

	public static Spring hover() {
		return new Spring(1400, 1f);
	}

	public static Spring toggle() {
		return new Spring(1000, 0.92f);
	}

	public static Spring smooth() {
		return new Spring(360, 1f);
	}

	public static Spring slow() {
		return new Spring(36, 1f);
	}

	/** Moves toward target by dt seconds; returns the new value. The first call snaps. */
	public float update(float target, float dt) {
		if (!init || !Tokens.motion()) {
			snap(target);
			return x;
		}
		float c = 2f * zeta * (float) Math.sqrt(k);
		dt = Math.min(0.25f, dt * Tokens.speed());
		while (dt > 0) {
			float h = Math.min(dt, 1f / 240f);
			v += (k * (target - x) - c * v) * h;
			x += v * h;
			dt -= h;
		}
		if (Math.abs(target - x) < 1e-3f && Math.abs(v) < 1e-2f) {
			x = target;
			v = 0;
		}
		return x;
	}

	public void snap(float value) {
		x = value;
		v = 0;
		init = true;
	}

	public float value() {
		return x;
	}

	/** Speed in units per second (for squash and stretch). */
	public float velocity() {
		return v;
	}

	public boolean settled(float target) {
		return x == target && v == 0;
	}
}
