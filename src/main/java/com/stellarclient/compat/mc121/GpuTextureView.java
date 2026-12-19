package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.minecraft.client.renderer.texture.AbstractTexture;

// The 26.3 GPU texture view: on 1.21 the texture itself (drawn by its GL id).
public record GpuTextureView(AbstractTexture texture) {
	public int id() {
		return texture.getId();
	}
}
*///?}
