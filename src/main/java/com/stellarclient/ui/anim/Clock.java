package com.stellarclient.ui.anim;

/**
 * Frame time for one screen: call {@link #tick()} once at the start of each frame, then pass {@link #dt}
 * (seconds, capped at 0.1) to springs and tweens. Motion is frame-time based, never tick based.
 */
public final class Clock {
	private long last = System.nanoTime();
	/** Seconds since the previous frame. */
	public float dt;
	/** Seconds since this clock was made (for slow ambient motion). */
	public float time;

	public float tick() {
		long now = System.nanoTime();
		dt = Math.min(0.1f, Math.max(0f, (now - last) / 1e9f));
		last = now;
		time += dt;
		return dt;
	}
}
