package com.stellarclient.ui;

import com.stellarclient.gui.StellarSounds;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

/**
 * Named UI sound events. Every Stellar widget plays its feedback through here, never through vanilla's
 * button click. Each event has its own minimum interval (so sweeping across a grid or dragging a slider
 * doesn't machine-gun), a little pitch variation so repeats don't drone, and follows the
 * "Interface sound volume" setting plus Minecraft's own Interface volume slider (SoundSource.UI).
 *
 * <p>The files' loudness is baked in (click peaks at -6 dBFS, the rest relative to it, see
 * assets/stellar/sounds/ui/licenses.md), so every event plays at the same base volume.
 */
public final class Sfx {
	/** Base volume for every event; the files themselves carry the relative levels. */
	private static final float BASE = 0.5f;

	public enum Event {
		HOVER(StellarSounds.HOVER, 45, 0.03f, true),
		CLICK(StellarSounds.CLICK, 30, 0.03f, false),
		BACK(StellarSounds.BACK, 60, 0.02f, false),
		OPEN(StellarSounds.OPEN, 120, 0f, false),
		CLOSE(StellarSounds.CLOSE, 120, 0f, false),
		TOGGLE_ON(StellarSounds.TOGGLE_ON, 40, 0.02f, false),
		TOGGLE_OFF(StellarSounds.TOGGLE_OFF, 40, 0.02f, false),
		SLIDER_TICK(StellarSounds.SLIDER_TICK, 35, 0f, false),
		TAB(StellarSounds.TAB, 40, 0.03f, false),
		TYPE(StellarSounds.TYPE, 25, 0.08f, true),
		NOTIFY(StellarSounds.NOTIFY, 300, 0f, false),
		SUCCESS(StellarSounds.SUCCESS, 300, 0f, false),
		ERROR(StellarSounds.ERROR, 250, 0f, false),
		TRANSITION(StellarSounds.TRANSITION, 200, 0f, false),
		LAUNCH(StellarSounds.LAUNCH, 500, 0f, false);

		final SoundEvent sound;
		final int minIntervalMs;
		final float jitter;
		/** Hover and typing obey the "Hover and typing sounds" switch. */
		final boolean ambient;
		long last;

		Event(SoundEvent sound, int minIntervalMs, float jitter, boolean ambient) {
			this.sound = sound;
			this.minIntervalMs = minIntervalMs;
			this.jitter = jitter;
			this.ambient = ambient;
		}
	}

	private Sfx() {
	}

	/** Plays an event at its normal pitch (with its small random variation). */
	public static void play(Event e) {
		play(e, 1f);
	}

	/** Plays an event at a pitch (1 = normal). Skipped if the same event played too recently. */
	public static void play(Event e, float pitch) {
		float volume = Tokens.uiVolume();
		if (volume <= 0.001f) return;
		if (e.ambient && !Modules.SETTINGS.hoverSounds.get()) return;
		long now = System.currentTimeMillis();
		if (now - e.last < e.minIntervalMs) return;
		e.last = now;
		float p = pitch + (e.jitter == 0 ? 0 : (float) (Math.random() * 2 - 1) * e.jitter);
		//? if >=26.4 {
		/*Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(StellarSounds.inPack(e.sound)), p, BASE * volume));
		*///?} else
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(StellarSounds.inPack(e.sound), p, BASE * volume));
	}

	/** Plays an event from a named pack once, ignoring its rate limit (the Sounds page's preview buttons). */
	public static void preview(Event e, String pack) {
		float volume = Tokens.uiVolume();
		if (volume <= 0.001f) return;
		//? if >=26.4 {
		/*Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(StellarSounds.inPack(e.sound, pack)), 1f, BASE * volume));
		*///?} else
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(StellarSounds.inPack(e.sound, pack), 1f, BASE * volume));
	}

	public static void hover() {
		play(Event.HOVER);
	}

	public static void click() {
		play(Event.CLICK);
	}

	public static void back() {
		play(Event.BACK);
	}

	public static void open() {
		play(Event.OPEN);
	}

	public static void close() {
		play(Event.CLOSE);
	}

	public static void toggle(boolean on) {
		play(on ? Event.TOGGLE_ON : Event.TOGGLE_OFF);
	}

	/** A slider moved to a new step; the pitch rises with the value (fraction 0..1). */
	public static void sliderTick(double fraction) {
		play(Event.SLIDER_TICK, 0.85f + (float) Math.max(0, Math.min(1, fraction)) * 0.35f);
	}

	public static void tab() {
		play(Event.TAB);
	}

	public static void type() {
		play(Event.TYPE);
	}

	public static void notifySound() {
		play(Event.NOTIFY);
	}

	public static void success() {
		play(Event.SUCCESS);
	}

	public static void error() {
		play(Event.ERROR);
	}

	public static void transition() {
		play(Event.TRANSITION);
	}

	public static void launch() {
		play(Event.LAUNCH);
	}
}
