//? if >=1.21.6 && <1.21.9 {
/*package com.stellarclient.compat;

// Before 1.21.9 NativeImage has no getPixelBytes(): the same bytes, read from its pointer.
// build.gradle turns image.getPixelBytes() into Images.pixelBytes(image) for those families.
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;

public final class Images {
	private Images() {
	}

	public static ByteBuffer pixelBytes(NativeImage image) {
		return MemoryUtil.memByteBuffer(image.getPointer(), image.getWidth() * image.getHeight() * 4);
	}
}
*///?} else if >1.21.2 && <26.1 && !=1.21.4 {
/*package com.stellarclient.compat;

import com.mojang.blaze3d.platform.NativeImage;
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
