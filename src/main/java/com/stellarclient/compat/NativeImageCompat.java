package com.stellarclient.compat;

//? if =1.21.5 {
/*import com.mojang.blaze3d.platform.NativeImage;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;

public interface NativeImageCompat {
	// the image's pixel memory (RGBA, 4 bytes a pixel), like 26.3's NativeImage.getPixelBytes()
	default ByteBuffer getPixelBytes() {
		NativeImage self = (NativeImage) (Object) this;
		return MemoryUtil.memByteBuffer(self.getPointer(), self.getWidth() * self.getHeight() * 4);
	}
}
*///?}
