package com.stellarclient.gui;

import com.stellarclient.StellarClient;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Stellar's interface sounds (assets/stellar/sounds/ui, CC0 recordings listed in licenses.md there).
 * They play only on this client, so they don't need registering. Turned off, or made quieter, in Stellar
 * Settings; they also follow Minecraft's own "Interface" volume. New code should use com.stellarclient.ui.Sfx.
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
	// Added with the Feather-style toolkit (see com.stellarclient.ui.Sfx for the named events).
	public static final SoundEvent BACK = event("ui.back");
	public static final SoundEvent SLIDER_TICK = event("ui.slider_tick");
	public static final SoundEvent TAB = event("ui.tab");
	public static final SoundEvent TYPE = event("ui.type");
	public static final SoundEvent SUCCESS = event("ui.success");
	public static final SoundEvent ERROR = event("ui.error");
	public static final SoundEvent TRANSITION = event("ui.transition");
	public static final SoundEvent LAUNCH = event("ui.launch");

	private static long lastHover;
	private static final java.util.Map<String, SoundEvent> PACKED = new java.util.HashMap<>();

	/**
	 * The same interface sound in the pack chosen on the Sounds page ("ui.click" becomes "ui.soft.click").
	 * The Stellar pack is the recorded set, unchanged.
	 */
	public static SoundEvent inPack(SoundEvent sound) {
		String pack = Modules.SOUNDS.uiPack.get();
		if (pack.equals("Stellar")) return sound;
		return inPack(sound, pack);
	}

	/** An interface sound in a named pack (for previews). */
	public static SoundEvent inPack(SoundEvent sound, String pack) {
		String path = sound.location().getPath();
		if (pack.equals("Stellar") || !path.startsWith("ui.")) return sound;
		return PACKED.computeIfAbsent(pack + "/" + path, k -> event("ui." + pack.toLowerCase(java.util.Locale.ROOT) + path.substring(2)));
	}

	private StellarSounds() {
	}

	private static SoundEvent event(String path) {
		return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, path));
	}

	public static boolean enabled() {
		return Modules.SETTINGS.uiSounds.get();
	}

	public static void play(SoundEvent sound, float pitch, float volume) {
		float v = volume * com.stellarclient.ui.Tokens.uiVolume();
		if (v <= 0.001f) return;
		//? if >=26.4 {
		/*Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(inPack(sound)), pitch, v));
		*///?} else
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(inPack(sound), pitch, v));
	}

	public static void play(SoundEvent sound) {
		play(sound, 1.0f, 0.8f);
	}

	/** Button press: the Stellar click, or vanilla's when Stellar sounds are off. */
	public static void click() {
		if (enabled()) play(CLICK, 0.95f + (float) Math.random() * 0.1f, 0.8f);
		//? if >=26.4 {
		/*else Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f, 0.25f));
		*///?} else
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
