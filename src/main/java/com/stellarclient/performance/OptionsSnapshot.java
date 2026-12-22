package com.stellarclient.performance;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

/** The video options a preset changes, saved so Stellar Boost can undo. */
public record OptionsSnapshot(GraphicsPreset graphics, int renderDistance, int simulationDistance, double entityDistance,
	ParticleStatus particles, CloudStatus clouds, int biomeBlend, int mipmaps, boolean entityShadows, boolean smoothLighting,
	int fpsLimit, boolean vsync, double chunkFade, List<Runnable> others) {

	/** What Minecraft's own graphics presets change besides the options above; Undo puts them back too. */
	private static List<Runnable> others(Options o) {
		List<Runnable> back = new ArrayList<>();
		//? if >=1.21.11 {
		keep(back, o.cutoutLeaves());
		keep(back, o.weatherRadius());
		keep(back, o.improvedTransparency());
		keep(back, o.maxAnisotropyBit());
		keep(back, o.textureFiltering());
		keep(back, o.cloudRange());
		keep(back, o.prioritizeChunkUpdates());
		//?}
		//? if >=26.4
		/*keep(back, o.improvedFog());*/
		keep(back, o.menuBackgroundBlurriness());
		return back;
	}

	private static <T> void keep(List<Runnable> back, OptionInstance<T> option) {
		T value = option.get();
		back.add(() -> option.set(value));
	}

	public static OptionsSnapshot take(Minecraft mc) {
		Options o = mc.options;
		return new OptionsSnapshot(o.graphicsPreset().get(), o.renderDistance().get(), o.simulationDistance().get(),
			o.entityDistanceScaling().get(), o.particles().get(), o.cloudStatus().get(), o.biomeBlendRadius().get(),
			o.mipmapLevels().get(), o.entityShadows().get(), o.ambientOcclusion().get(), o.framerateLimit().get(),
			o.enableVsync().get(), /*? if >=1.21.11 || <=1.21.4 {*/o.chunkSectionFadeInTime().get()/*?} else {*//*0.0*//*?}*/, others(o));
	}

	public void restore(Minecraft mc) {
		Options o = mc.options;
		o.graphicsPreset().set(graphics);
		others.forEach(Runnable::run);
		o.renderDistance().set(renderDistance);
		o.simulationDistance().set(simulationDistance);
		o.entityDistanceScaling().set(entityDistance);
		o.particles().set(particles);
		o.cloudStatus().set(clouds);
		o.biomeBlendRadius().set(biomeBlend);
		o.mipmapLevels().set(mipmaps);
		o.entityShadows().set(entityShadows);
		o.ambientOcclusion().set(smoothLighting);
		o.framerateLimit().set(fpsLimit);
		o.enableVsync().set(vsync);
		//? if >=1.21.11 || <=1.21.4
		o.chunkSectionFadeInTime().set(chunkFade);
		o.save();
	}
}
