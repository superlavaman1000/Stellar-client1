package com.stellarclient.compat;

// Before 1.21.9 NativeImage has no getPixelBytes(): the same bytes, read from its pointer.
// build.gradle turns image.getPixelBytes() into Images.pixelBytes(image) for those families.
//? if <1.21.9 {
/*import com.mojang.blaze3d.platform.NativeImage;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;

public final class Images {
	private Images() {
	}

	public static ByteBuffer pixelBytes(NativeImage image) {
		return MemoryUtil.memByteBuffer(image.getPointer(), image.getWidth() * image.getHeight() * 4);
	}
}
*///?}
