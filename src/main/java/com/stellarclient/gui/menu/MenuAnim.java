package com.stellarclient.gui.menu;

import com.stellarclient.gui.Ui;
import java.util.HashMap;
import java.util.Map;

/**
 * Time-based motion for the Right Shift menu: springs that overshoot a little and settle, plus easing
 * curves. Everything is measured in real time, so it looks the same at 30 or 300 FPS, and it all jumps
 * straight to the end when "Menu animations" is off in Stellar Settings.
 */
public final class MenuAnim {
	private static final class Spring {
		float x;
		float v;
		long at;
	}

	private static final Map<Object, Spring> SPRINGS = new HashMap<>();

	private MenuAnim() {
	}

	/** A springy 0..1 switch value (slightly overshoots): for toggle knobs. */
	public static float spring(Object key, boolean on) {
		return spring(key, on ? 1f : 0f, 320f, 0.5f);
	}

	/**
	 * Moves toward target like a damped spring. stiffness is how hard it pulls (higher = faster), damping
	 * ratio 1 means no overshoot, lower values bounce a little.
	 */
	public static float spring(Object key, float target, float stiffness, float dampingRatio) {
		long now = System.nanoTime();
		Spring s = SPRINGS.get(key);
		if (s == null) {
			s = new Spring();
			s.x = target;
			s.at = now;
			SPRINGS.put(key, s);
			return target;
		}
		float dt = Math.min(0.1f, (now - s.at) / 1_000_000_000f);
		s.at = now;
		if (!Ui.animations()) {
			s.x = target;
			s.v = 0;
			return target;
		}
		float damping = 2f * dampingRatio * (float) Math.sqrt(stiffness);
		// Small fixed steps keep the spring stable on slow frames.
		while (dt > 0) {
			float h = Math.min(dt, 1f / 240f);
			s.v += (stiffness * (target - s.x) - damping * s.v) * h;
			s.x += s.v * h;
			dt -= h;
		}
		if (Math.abs(target - s.x) < 0.001f && Math.abs(s.v) < 0.01f) {
			s.x = target;
			s.v = 0;
		}
		return s.x;
	}

	/** How fast a spring is moving right now (units per second), for squash and stretch. */
	public static float velocity(Object key) {
		Spring s = SPRINGS.get(key);
		return s == null ? 0 : s.v;
	}

	/** 0..1 progress of something that started at startMs and lasts ms; 1 straight away with animations off. */
	public static float progress(long startMs, float ms) {
		if (!Ui.animations()) return 1f;
		return clamp((System.currentTimeMillis() - startMs) / ms);
	}

	public static float clamp(float t) {
		return Math.max(0f, Math.min(1f, t));
	}

	/** Ease-out cubic. */
	public static float out(float t) {
		return Ui.ease(t);
	}

	/** Ease-out with a small overshoot past 1 before settling ("back" easing). */
	public static float outBack(float t) {
		t = clamp(t);
		float c1 = 1.3f;
		float c3 = c1 + 1f;
		float u = t - 1f;
		return 1f + c3 * u * u * u + c1 * u * u;
	}

	/** Exponential glide factor for one frame of dtMs toward a target, settling in roughly ms. */
	public static float glide(float dtMs, float ms) {
		if (!Ui.animations() || ms <= 0) return 1f;
		return 1f - (float) Math.exp(-dtMs / (ms / 4f));
	}
}
