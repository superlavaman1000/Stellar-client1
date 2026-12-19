package com.stellarclient.compat;

//? if =1.21.2 {
/*import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.mixin.compat.NativeImageCompatAccessor;
import java.nio.IntBuffer;
import org.lwjgl.system.MemoryUtil;

// NativeImage.getPixelBytes() of newer versions: the image's memory as ints (one per pixel, same layout).
public final class Pixels {
	private Pixels() {
	}

	public static IntBuffer ints(NativeImage image) {
		return MemoryUtil.memIntBuffer(((NativeImageCompatAccessor) (Object) image).stellar$pixels(), image.getWidth() * image.getHeight());
	}

	// NativeImage.getPointer() of newer versions.
	public static long address(NativeImage image) {
		return ((NativeImageCompatAccessor) (Object) image).stellar$pixels();
	}
}
*///?}
