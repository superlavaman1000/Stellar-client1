package com.stellarclient.hud;

import com.stellarclient.module.Modules;

/**
 * A whole number on the HUD that counts quickly toward a new value instead of jumping (CPS 4 to 9
 * ticks through 5..8 in about a tenth of a second). It always shows a whole number, settles fast,
 * costs a few float operations per frame, and jumps straight there with menu animations off.
 */
public final class HudCounter {
	private float shown = Float.NaN;
	private long at;

	/** The number to draw this frame for a value that is now target; ms is roughly how long a change takes. */
	public int next(int target, float ms) {
		long now = System.nanoTime();
		if (Float.isNaN(shown) || ms <= 0 || !Modules.SETTINGS.animations.get()) {
			shown = target;
			at = now;
			return target;
		}
		float dt = Math.min(100f, (now - at) / 1_000_000f);
		at = now;
		shown += (target - shown) * (1f - (float) Math.exp(-dt / (ms / 4f)));
		if (Math.abs(target - shown) < 0.5f) shown = target;
		return Math.round(shown);
	}
}
