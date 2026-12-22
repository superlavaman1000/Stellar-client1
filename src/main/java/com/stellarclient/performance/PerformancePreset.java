package com.stellarclient.performance;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

/** The seven Stellar performance presets. Each sets the video options that matter most for FPS. */
public enum PerformancePreset {
	POTATO("Potato", "Very low-end computers", 4, 5, 0.5, ParticleStatus.MINIMAL, CloudStatus.OFF, GraphicsPreset.FAST, 0, 0, false, false, 260, false, 0),
	PERFORMANCE("Performance", "Maximum FPS", 6, 5, 0.75, ParticleStatus.DECREASED, CloudStatus.OFF, GraphicsPreset.FAST, 0, 0, false, false, 260, false, 0),
	COMPETITIVE("Competitive", "Low latency, steady frame times", 8, 6, 1.0, ParticleStatus.DECREASED, CloudStatus.OFF, GraphicsPreset.FAST, 1, 2, false, true, 260, false, 0),
	BALANCED("Balanced", "Quality and performance", 12, 8, 1.0, ParticleStatus.ALL, CloudStatus.FAST, GraphicsPreset.FANCY, 2, 4, true, true, 260, false, 0.5),
	QUALITY("Quality", "Improved graphics", 16, 10, 1.25, ParticleStatus.ALL, CloudStatus.FANCY, GraphicsPreset.FANCY, 3, 4, true, true, 260, false, 0.75),
	ULTRA("Ultra", "High-end computers", 24, 12, 1.5, ParticleStatus.ALL, CloudStatus.FANCY, GraphicsPreset.FABULOUS, 5, 4, true, true, 260, false, 0.75),
	CINEMATIC("Cinematic", "Recording and screenshots", 32, 12, 2.0, ParticleStatus.ALL, CloudStatus.FANCY, GraphicsPreset.FABULOUS, 7, 4, true, true, 260, true, 1.0);

	public final String displayName;
	public final String description;
	final int renderDistance;
	final int simulationDistance;
	final double entityDistance;
	final ParticleStatus particles;
	final CloudStatus clouds;
	final GraphicsPreset graphics;
	final int biomeBlend;
	final int mipmaps;
	final boolean entityShadows;
	final boolean smoothLighting;
	final int fpsLimit;
	final boolean vsync;
	final double chunkFade;

	PerformancePreset(String displayName, String description, int renderDistance, int simulationDistance, double entityDistance,
		ParticleStatus particles, CloudStatus clouds, GraphicsPreset graphics, int biomeBlend, int mipmaps, boolean entityShadows,
		boolean smoothLighting, int fpsLimit, boolean vsync, double chunkFade) {
		this.displayName = displayName;
		this.description = description;
		this.renderDistance = renderDistance;
		this.simulationDistance = simulationDistance;
		this.entityDistance = entityDistance;
		this.particles = particles;
		this.clouds = clouds;
		this.graphics = graphics;
		this.biomeBlend = biomeBlend;
		this.mipmaps = mipmaps;
		this.entityShadows = entityShadows;
		this.smoothLighting = smoothLighting;
		this.fpsLimit = fpsLimit;
		this.vsync = vsync;
		this.chunkFade = chunkFade;
	}

	/** Render distance the game allows here (32 on 64-bit Java with 1 GB+ heap, otherwise 16). */
	static int maxRenderDistance() {
		boolean large = System.getProperty("sun.arch.data.model", "64").equals("64") && Runtime.getRuntime().maxMemory() >= 1_000_000_000L;
		return large ? 32 : 16;
	}

	public void apply(Minecraft mc) {
		Options o = mc.options;
		o.graphicsPreset().set(graphics); // first: it changes several options at once
		o.renderDistance().set(Math.min(renderDistance, maxRenderDistance()));
		o.simulationDistance().set(Math.min(simulationDistance, 32));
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
		o.chunkSectionFadeInTime().set(chunkFade); // 1.21.10 and older have no chunk fade-in
		if (forSpeed()) speedOptions(o);
		o.save();
	}

	/** The presets that trade looks for FPS. */
	private boolean forSpeed() {
		return ordinal() <= COMPETITIVE.ordinal();
	}

	/** The newer video options with a real cost per frame, off whatever Minecraft's own Fast preset does with them. */
	private void speedOptions(Options o) {
		//? if >=1.21.11 {
		o.improvedTransparency().set(false);
		o.textureFiltering().set(net.minecraft.client.TextureFilteringMethod.NONE);
		o.weatherRadius().set(this == POTATO ? 3 : 5);
		//?}
		//? if >=26.4
		/*o.improvedFog().set(false);*/
	}

	/** The preset whose render distance and graphics match the current options, if any. */
	public static PerformancePreset current(Minecraft mc) {
		Options o = mc.options;
		for (PerformancePreset p : values()) {
			if (o.renderDistance().get() == Math.min(p.renderDistance, maxRenderDistance()) && o.particles().get() == p.particles
				&& o.cloudStatus().get() == p.clouds && o.entityShadows().get() == p.entityShadows && o.biomeBlendRadius().get() == p.biomeBlend) {
				return p;
			}
		}
		return null;
	}

	public PerformancePreset lower() {
		return this == POTATO ? POTATO : values()[ordinal() - 1];
	}
}
