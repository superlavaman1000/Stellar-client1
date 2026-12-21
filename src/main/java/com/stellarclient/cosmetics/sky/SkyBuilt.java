package com.stellarclient.cosmetics.sky;

import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** A sky ready to draw: its atlas texture and its mesh sections (uploaded on versions that keep buffers). */
final class SkyBuilt {
	final SkyArt art;
	final SkyMesh mesh;
	final Identifier id;
	final DynamicTexture texture;

	SkyBuilt(SkyArt art, SkyMesh mesh, Identifier id, DynamicTexture texture) {
		this.art = art;
		this.mesh = mesh;
		this.id = id;
		this.texture = texture;
	}
}
