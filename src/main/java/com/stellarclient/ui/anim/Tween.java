package com.stellarclient.ui.anim;

import com.stellarclient.ui.Tokens;

/**
 * A value that moves from one number to another over a fixed time with an easing curve: entrances,
 * fades, crossfades, page swaps. With "Reduce motion" it jumps to the end at once.
 *
 * <pre>{@code
 * Tween open = new Tween(0);           // field
 * open.to(1, Tokens.OPEN_MS, Ease.OUT_CUBIC);
 * float a = open.update(clock.dt);     // every frame
 * }</pre>
 */
public final class Tween {
	private float from;
	private float to;
	private float value;
	private float durMs = 1;
	private float elapsedMs;
	private float delayMs;
	private Ease ease = Ease.OUT_CUBIC;

	public Tween(float value) {
		this.value = this.from = this.to = value;
		this.elapsedMs = 1;
	}

	/** Starts moving from the current value to {@code target}. */
	public Tween to(float target, float ms, Ease ease) {
		return from(value, target, ms, ease);
	}

	/** Starts moving from {@code start} to {@code target}. */
	public Tween from(float start, float target, float ms, Ease ease) {
		this.from = start;
		this.to = target;
		this.value = start;
		this.durMs = Math.max(1, ms);
		this.elapsedMs = 0;
		this.delayMs = 0;
		this.ease = ease;
		return this;
	}

	/** Waits this long before starting (for staggered entrances). */
	public Tween delay(float ms) {
		this.delayMs = ms;
		return this;
	}

	/** Jumps straight to a value. */
	public void set(float v) {
		value = from = to = v;
		elapsedMs = durMs;
		delayMs = 0;
	}

	/** Advances by dt seconds and returns the current value. */
	public float update(float dt) {
		if (!Tokens.motion()) {
			value = to;
			elapsedMs = durMs + delayMs;
			return value;
		}
		elapsedMs += dt * 1000f * Tokens.speed();
		float t = Math.max(0f, Math.min(1f, (elapsedMs - delayMs) / durMs));
		value = from + (to - from) * ease.apply(t);
		return value;
	}

	public float value() {
		return value;
	}

	public float target() {
		return to;
	}

	public boolean done() {
		return elapsedMs >= durMs + delayMs;
	}
}
