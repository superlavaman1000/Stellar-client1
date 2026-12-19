package com.stellarclient.performance;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

/** The video options a preset changes, saved so Stellar Boost can undo. */
public record OptionsSnapshot(GraphicsPreset graphics, int renderDistance, int simulationDistance, double entityDistance,
	ParticleStatus particles, CloudStatus clouds, int biomeBlend, int mipmaps, boolean entityShadows, boolean smoothLighting,
	int fpsLimit, boolean vsync, double chunkFade) {

	public static OptionsSnapshot take(Minecraft mc) {
		Options o = mc.options;
		return new OptionsSnapshot(o.graphicsPreset().get(), o.renderDistance().get(), o.simulationDistance().get(),
			o.entityDistanceScaling().get(), o.particles().get(), o.cloudStatus().get(), o.biomeBlendRadius().get(),
			o.mipmapLevels().get(), o.entityShadows().get(), o.ambientOcclusion().get(), o.framerateLimit().get(),
			o.enableVsync().get(), /*? if >=1.21.11 || <=1.21.2 {*/o.chunkSectionFadeInTime().get()/*?} else {*//*0.0*//*?}*/);
	}

	public void restore(Minecraft mc) {
		Options o = mc.options;
		o.graphicsPreset().set(graphics);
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
		//? if >=1.21.11 || <=1.21.2
		o.chunkSectionFadeInTime().set(chunkFade);
		o.save();
	}
}
