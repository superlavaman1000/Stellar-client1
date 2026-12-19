//? if <1.21.5 {
/*package com.stellarclient.compat;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.function.Supplier;
import net.minecraft.client.renderer.texture.DynamicTexture;

// Textures on older Minecraft: DynamicTexture has no debug label before 1.21.5, and an image is uploaded
// with NativeImage.upload instead of a GPU command encoder.
public final class Textures {
	private Textures() {
	}

	public static DynamicTexture dynamic(Supplier<String> label, NativeImage image) {
		return new net.minecraft.client.renderer.texture.DynamicTexture(image);
	}

	public static DynamicTexture dynamic(Supplier<String> label, int width, int height, boolean clear) {
		return new net.minecraft.client.renderer.texture.DynamicTexture(width, height, clear);
	}

	// Replaces the part of the texture at (x, y) with the image (CommandEncoder.writeToTexture on 1.21.5+).
	public static void write(DynamicTexture texture, NativeImage image, int x, int y) {
		texture.bind();
		image.upload(0, x, y, false);
	}
}
*///?}
