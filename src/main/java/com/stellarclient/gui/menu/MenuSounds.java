package com.stellarclient.gui.menu;

import com.stellarclient.gui.StellarSounds;

/**
 * The Right Shift menu's sound palette, built from Stellar's existing UI sounds with pitch and volume
 * changes. Everything goes through StellarSounds.play, so the "Stellar interface sounds" switch mutes it.
 */
public final class MenuSounds {
	private static long lastTick;

	private MenuSounds() {
	}

	private static float jitter(float spread) {
		return (float) (Math.random() * 2 - 1) * spread;
	}

	/** Switching to another sidebar section: a short, high swish. */
	public static void section() {
		StellarSounds.play(StellarSounds.WHOOSH, 1.45f + jitter(0.05f), 0.22f);
	}

	/** Going one page deeper (a group or a module's settings) or back out. */
	public static void page(boolean deeper) {
		StellarSounds.play(StellarSounds.WHOOSH, deeper ? 1.2f : 0.95f, 0.28f);
	}

	/** A module or option switched on or off: the toggle tones, slightly varied so repeats don't drone. */
	public static void toggle(boolean on) {
		StellarSounds.play(on ? StellarSounds.TOGGLE_ON : StellarSounds.TOGGLE_OFF, 1.0f + jitter(0.03f), 0.7f);
	}

	/** A slider moved to a new step: a soft tick whose pitch follows the value. Rate-limited. */
	public static void sliderTick(double fraction) {
		long now = System.currentTimeMillis();
		if (now - lastTick < 35) return;
		lastTick = now;
		StellarSounds.play(StellarSounds.HOVER, 0.7f + (float) fraction * 0.9f, 0.28f);
	}

	/** A colour swatch picked: the click, pitched by its place in the palette. */
	public static void swatch(int index, int count) {
		StellarSounds.play(StellarSounds.CLICK, 0.85f + 0.35f * index / Math.max(1, count - 1), 0.7f);
	}

	/** Keyboard focus moved to another card. */
	public static void focus() {
		StellarSounds.play(StellarSounds.HOVER, 1.15f, 0.2f);
	}
}
