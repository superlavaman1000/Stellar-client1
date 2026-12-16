package com.stellarclient.ui.anim;

/** Easing curves for {@link Tween}: t in 0..1 → progress. Calm curves only; Stellar UI never bounces. */
@FunctionalInterface
public interface Ease {
	float apply(float t);

	Ease LINEAR = t -> t;
	Ease OUT_CUBIC = t -> {
		float u = 1 - t;
		return 1 - u * u * u;
	};
	Ease OUT_QUART = t -> {
		float u = 1 - t;
		return 1 - u * u * u * u;
	};
	Ease IN_OUT_CUBIC = t -> t < 0.5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
	Ease IN_OUT_SINE = t -> (float) (-(Math.cos(Math.PI * t) - 1) / 2);
	Ease OUT_EXPO = t -> t >= 1 ? 1 : 1 - (float) Math.pow(2, -10 * t);
}
