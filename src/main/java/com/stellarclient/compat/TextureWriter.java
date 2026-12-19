package com.stellarclient.compat;

//? if =1.21.2 {
/*import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.AbstractTexture;

// The GPU command encoder's writeToTexture of newer versions: copies an image into part of a texture.
public final class TextureWriter {
	public static final TextureWriter INSTANCE = new TextureWriter();

	private TextureWriter() {
	}

	public void writeToTexture(AbstractTexture texture, NativeImage image, int mipLevel, int depth, int x, int y) {
		texture.bind();
		image.upload(mipLevel, x, y, false);
	}
}
*///?}
