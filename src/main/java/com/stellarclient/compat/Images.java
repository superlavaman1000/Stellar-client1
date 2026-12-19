package com.stellarclient.compat;

// Not on 1.21 (compat/mc121/Images there).
//? if >=1.21.2 <26.1 {
/*import com.mojang.blaze3d.platform.NativeImage;
import java.nio.ByteBuffer;

/^* NativeImage helpers: 26.1 added getPixelBytes(); before, the pixels are reached through the image's pointer. ^/
public final class Images {
	private Images() {}

	/^* The image's pixels in memory (4 bytes each, in the image's own order), like 26.1's getPixelBytes(). ^/
	public static ByteBuffer bytes(NativeImage image) {
		return org.lwjgl.system.MemoryUtil.memByteBuffer(image.getPointer(), image.getWidth() * image.getHeight() * 4);
	}
}
*///?}
