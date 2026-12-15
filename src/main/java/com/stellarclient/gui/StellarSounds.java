package com.stellarclient.gui;

import com.stellarclient.StellarClient;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Stellar's interface sounds: short synth tones that match the launcher's (assets/stellar/sounds/ui).
 * They play only on this client, so they don't need registering. Turned off in Stellar Settings.
 */
public final class StellarSounds {
	public static final SoundEvent CLICK = event("ui.click");
	public static final SoundEvent HOVER = event("ui.hover");
	public static final SoundEvent TOGGLE_ON = event("ui.toggle_on");
	public static final SoundEvent TOGGLE_OFF = event("ui.toggle_off");
	public static final SoundEvent OPEN = event("ui.open");
	public static final SoundEvent CLOSE = event("ui.close");
	public static final SoundEvent NOTIFY = event("ui.notify");
	public static final SoundEvent FRIEND = event("ui.friend");
	public static final SoundEvent STARTUP = event("ui.startup");
	public static final SoundEvent WHOOSH = event("ui.whoosh");

	private static long lastHover;

	private StellarSounds() {
	}

	private static SoundEvent event(String path) {
		return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, path));
	}

	public static boolean enabled() {
		return Modules.SETTINGS.uiSounds.get();
	}

	public static void play(SoundEvent sound, float pitch, float volume) {
		if (!enabled()) return;
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
	}

	public static void play(SoundEvent sound) {
		play(sound, 1.0f, 0.8f);
	}

	/** Button press: the Stellar click, or vanilla's when Stellar sounds are off. */
	public static void click() {
		if (enabled()) play(CLICK, 0.95f + (float) Math.random() * 0.1f, 0.8f);
		else Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
	}

	/** A quiet tick when the pointer moves onto something clickable. Rate-limited so sweeping is not noisy. */
	public static void hover() {
		long now = System.currentTimeMillis();
		if (now - lastHover < 45) return;
		lastHover = now;
		play(HOVER, 1.0f, 0.18f);
	}

	public static void toggle(boolean on) {
		play(on ? TOGGLE_ON : TOGGLE_OFF, 1.0f, 0.7f);
	}
}
