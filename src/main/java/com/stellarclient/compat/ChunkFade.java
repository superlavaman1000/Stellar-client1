//? if <1.21.9 && !=1.21.2 {
/*package com.stellarclient.compat;

import net.minecraft.client.Options;

// Options.chunkSectionFadeInTime (1.21.9+) for older Minecraft, which has no chunk fade-in: reads 0 and ignores sets.
public final class ChunkFade {
	private static final ChunkFade NONE = new ChunkFade();

	private ChunkFade() {
	}

	public static ChunkFade option(Options options) {
		return NONE;
	}

	public Double get() {
		return 0.0;
	}

	public void set(Double seconds) {
	}
}
*///?}
