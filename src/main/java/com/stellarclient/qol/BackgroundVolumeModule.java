package com.stellarclient.qol;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.openal.AL10;

/**
 * Background Volume: turns the game down while another window is in front, with a short fade, and back up when you
 * return. It works on the sound system's own listener, so your volume sliders are never touched (or saved lower).
 */
public class BackgroundVolumeModule extends Module {
	public final NumberSetting volume = add(new NumberSetting("volume", "Volume in the background", 20, 0, 100, 5, "%"));

	/** How loud the game is now next to normal, 0 to 1. */
	private float level = 1;

	public BackgroundVolumeModule() {
		super("background_volume", "Background Volume", "Turns the game's sound down while you're tabbed out.", Category.ACCESSIBILITY, false);
	}

	public float level() {
		return level;
	}

	@Override
	public void tick(Minecraft mc) {
		step(mc, enabled && !mc.isWindowActive() ? (float) (volume.get() / 100) : 1);
	}

	/** One tick closer to the wanted level (a fade takes about half a second). Public for the tests. */
	public void step(Minecraft mc, float wanted) {
		if (level == wanted) return;
		level = wanted > level ? Math.min(wanted, level + 0.1f) : Math.max(wanted, level - 0.1f);
		// up to 1.21.10 the listener also carries the master volume; newer versions mix that in elsewhere
		//? if >=1.21.11 {
		float normal = 1;
		//?} else
		/*float normal = mc.options.getSoundSourceVolume(SoundSource.MASTER);*/
		if (org.lwjgl.openal.ALC10.alcGetCurrentContext() == 0) return; // no sound device
		AL10.alListenerf(AL10.AL_GAIN, normal * level);
	}
}
