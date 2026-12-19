package com.stellarclient.compat;

//? if =1.21.2 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

// Newer versions draw a texture straight from its GPU view. On 1.21.2 a texture is drawn by its id, so the
// "view" registers the texture under a fresh id with the texture manager (and releases it again).
public final class GpuTextureView {
	private static int next;
	public final Identifier id;

	private GpuTextureView(Identifier id) {
		this.id = id;
	}

	public static GpuTextureView of(DynamicTexture texture) {
		Identifier id = Identifier.fromNamespaceAndPath("stellar", "dynamic/" + next++);
		Minecraft.getInstance().getTextureManager().register(id, texture);
		return new GpuTextureView(id);
	}

	public void release() {
		Minecraft.getInstance().getTextureManager().release(id);
	}
}
*///?}
