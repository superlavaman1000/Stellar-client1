package com.stellarclient.sound;

import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

/**
 * Where every Stellar sound gets its loudness: Stellar volume x the volume of its kind (0 when that kind is
 * switched off). Modules play through {@link #play} (or scale their own volume by {@link #gain}) instead of
 * calling the sound manager, so the Sounds page controls all of them.
 */
public final class StellarAudio {
	public enum Kind {
		/** Menu clicks, hovers, toggles (Stellar Settings: "Stellar interface sounds" and its volume). */
		INTERFACE,
		/** Hit and kill sounds. */
		COMBAT,
		/** Potion, low health and totem alerts. */
		ALERTS,
		/** Chat mentions, private messages, friend and party toasts. */
		NOTIFICATIONS
	}

	private StellarAudio() {
	}

	/** Stellar volume, 0..1. */
	public static float master() {
		return (float) (Modules.SOUNDS.master.get() / 100.0);
	}

	/** Whether this kind of sound is switched on. */
	public static boolean on(Kind kind) {
		SoundsModule s = Modules.SOUNDS;
		return switch (kind) {
			case INTERFACE -> Modules.SETTINGS.uiSounds.get();
			case COMBAT -> s.combat.get();
			case ALERTS -> s.alerts.get();
			case NOTIFICATIONS -> s.notifications.get();
		};
	}

	/** Loudness multiplier for a kind of sound, 0..1: 0 when it is off, else its volume x Stellar volume. */
	public static float gain(Kind kind) {
		if (!on(kind)) return 0f;
		SoundsModule s = Modules.SOUNDS;
		double v = switch (kind) {
			case INTERFACE -> Modules.SETTINGS.uiVolume.get();
			case COMBAT -> s.combatVolume.get();
			case ALERTS -> s.alertsVolume.get();
			case NOTIFICATIONS -> s.notificationsVolume.get();
		};
		return (float) (v / 100.0) * master();
	}

	/** Plays a sound that isn't in the world (same in both ears), scaled by its kind. */
	public static void play(Kind kind, SoundEvent sound, float pitch, float volume) {
		float v = volume * gain(kind);
		if (v <= 0.001f || sound == null) return;
		//? if >=26.4 {
		/*Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(sound), pitch, Math.min(1f, v)));
		*///?} else
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, Math.min(1f, v)));
	}
}
