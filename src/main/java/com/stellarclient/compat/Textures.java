//? if <1.21.5 && !=1.21.2 {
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

	// Fills the image from ABGR ints in memory order (NativeImage.getPixelBytes().asIntBuffer().put on 1.21.5+).
	public static void putAbgr(NativeImage image, int[] abgr) {
		putAbgr(image, abgr, 0, abgr.length);
	}

	public static void putAbgr(NativeImage image, int[] abgr, int offset, int count) {
		int w = image.getWidth();
		for (int i = 0; i < count; i++) image.setPixel(i % w, i / w, net.minecraft.util.ARGB.fromABGR(abgr[offset + i]));
	}

	// Replaces the part of the texture at (x, y) with the image (CommandEncoder.writeToTexture on 1.21.5+).
	public static void write(DynamicTexture texture, NativeImage image, int x, int y) {
		texture.bind();
		image.upload(0, x, y, false);
	}
}
*///?}
