package com.stellarclient.gui.wardrobe;

import com.stellarclient.gui.Ui;

/**
 * Turns the wardrobe preview: drag to spin, let go and it keeps turning and slows down (inertia),
 * leave it alone and it drifts round on a slow turntable. Glides to a set angle for the Front/Back buttons.
 * Angles are in degrees; 0 faces you, 180 shows your back. With menu animations off it just follows the mouse.
 */
public final class SpinController {
	/** Degrees per pixel dragged. */
	private static final float DRAG = 2.2f;
	/** How long the spin takes to lose most of its speed after you let go, in ms. */
	private static final float FRICTION_MS = 420f;
	/** Turntable speed in degrees per second, and how long the preview must be left alone first. */
	private static final float IDLE_SPEED = 14f;
	private static final long IDLE_AFTER_MS = 2600;
	private static final float MAX_VELOCITY = 1.6f; // degrees per ms

	private float angle;
	private float velocity; // degrees per ms
	private boolean dragging;
	private long lastFrame = System.nanoTime();
	private long lastInput = System.currentTimeMillis();
	private long lastDrag;
	private float idleRamp;
	private Float target;
	private boolean paused;

	public SpinController(float angle) {
		this.angle = angle;
	}

	public void set(float degrees) {
		angle = degrees;
		velocity = 0;
		target = null;
		lastInput = System.currentTimeMillis();
	}

	public float angle() {
		return angle;
	}

	/** Spin speed, for the cape to swing out a little while the avatar turns. */
	public float velocity() {
		return velocity;
	}

	public boolean dragging() {
		return dragging;
	}

	/** True once you've turned it yourself; the hint fades out then. */
	public boolean touched() {
		return touched;
	}

	private boolean touched;

	public void startDrag() {
		dragging = true;
		touched = true;
		target = null;
		velocity = 0;
		idleRamp = 0;
		lastInput = lastDrag = System.currentTimeMillis();
	}

	public void drag(double dx) {
		long now = System.currentTimeMillis();
		float delta = (float) (-dx * DRAG);
		angle = (angle + delta) % 360;
		float dt = Math.max(4, now - lastDrag);
		// Smoothed so one jittery event doesn't fling it.
		velocity = clamp(velocity * 0.45f + (delta / dt) * 0.55f);
		lastDrag = lastInput = now;
	}

	public void release() {
		if (!dragging) return;
		dragging = false;
		long now = System.currentTimeMillis();
		// Holding still before letting go means no fling.
		if (now - lastDrag > 70 || !Ui.animations()) velocity = 0;
		lastInput = now;
	}

	/** Glides round to the angle the short way (used by Front/Back and when a cape is put on). */
	public void glideTo(float degrees) {
		touched = true;
		velocity = 0;
		idleRamp = 0;
		lastInput = System.currentTimeMillis();
		if (!Ui.animations()) {
			angle = degrees;
			target = null;
		} else {
			target = degrees;
		}
	}

	/** Holds the turntable still (the pointer is resting on the preview). */
	public void pause(boolean paused) {
		this.paused = paused;
	}

	/** Advances the motion by the time since the last frame. Call once per frame. */
	public float update() {
		long nowNs = System.nanoTime();
		float dt = Math.min(100f, (nowNs - lastFrame) / 1_000_000f);
		lastFrame = nowNs;
		long now = System.currentTimeMillis();
		if (dragging || !Ui.animations()) {
			if (!dragging) velocity = 0;
			return angle;
		}
		if (target != null) {
			float diff = shortest(angle, target);
			float step = diff * (1f - (float) Math.exp(-dt / 95f));
			angle += step;
			if (Math.abs(diff) < 0.25f) {
				angle = target;
				target = null;
				lastInput = now;
			}
			return angle = angle % 360;
		}
		if (Math.abs(velocity) > 0.004f) {
			angle += velocity * dt;
			velocity *= (float) Math.exp(-dt / FRICTION_MS);
			lastInput = now;
		} else {
			velocity = 0;
			boolean idle = !paused && now - lastInput > IDLE_AFTER_MS;
			// Ease the turntable in and out instead of starting at full speed.
			idleRamp += ((idle ? 1f : 0f) - idleRamp) * (1f - (float) Math.exp(-dt / 600f));
			angle += IDLE_SPEED * idleRamp * dt / 1000f;
		}
		return angle = angle % 360;
	}

	private static float shortest(float from, float to) {
		float d = (to - from) % 360;
		if (d > 180) d -= 360;
		if (d < -180) d += 360;
		return d;
	}

	private static float clamp(float v) {
		return Math.max(-MAX_VELOCITY, Math.min(MAX_VELOCITY, v));
	}
}
