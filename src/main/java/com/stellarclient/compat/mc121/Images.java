package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;

// NativeImage pixels as 26.3 reads and writes them (ARGB ints); 1.21 stores them as ABGR (getPixelRGBA).
// Also the 26.3 GPU texture upload (CommandEncoder.writeToTexture) for dynamic textures.
public final class Images {
	public static final Encoder ENCODER = new Encoder();

	private Images() {
	}

	private static int swap(int c) {
		return c & 0xFF00FF00 | (c & 0xFF) << 16 | c >> 16 & 0xFF;
	}

	public static int get(NativeImage img, int x, int y) {
		return swap(img.getPixelRGBA(x, y));
	}

	public static void set(NativeImage img, int x, int y, int argb) {
		img.setPixelRGBA(x, y, swap(argb));
	}

	// Writes raw (ABGR) pixels from the top left, row by row.
	public static void putAll(NativeImage img, int[] src) {
		putAll(img, src, 0, src.length);
	}

	public static void putAll(NativeImage img, int[] src, int off, int len) {
		int w = img.getWidth();
		int n = Math.min(len, w * img.getHeight());
		for (int i = 0; i < n; i++) img.setPixelRGBA(i % w, i / w, src[off + i]);
	}

	public static View view(NativeImage img) {
		return new View(img);
	}

	// Writes raw (ABGR) pixels by index, like an IntBuffer over the image's memory.
	public static final class View {
		private final NativeImage img;

		View(NativeImage img) {
			this.img = img;
		}

		public View put(int i, int v) {
			img.setPixelRGBA(i % img.getWidth(), i / img.getWidth(), v);
			return this;
		}

		public View put(int at, int[] src, int off, int len) {
			for (int k = 0; k < len; k++) put(at + k, src[off + k]);
			return this;
		}
	}

	public static final class Encoder {
		// Sends the whole image into the texture with its top left corner at (x, y).
		public void writeToTexture(DynamicTexture texture, NativeImage image, int mip, int depth, int x, int y) {
			texture.bind();
			image.upload(0, x, y, 0, 0, image.getWidth(), image.getHeight(), false, false, false, false);
		}
	}
}
*///?}
