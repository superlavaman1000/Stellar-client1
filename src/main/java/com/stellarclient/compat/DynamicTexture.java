package com.stellarclient.compat;

//? if >=26.4 {
/*import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.Supplier;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

/^*
 * Minecraft 26.3's DynamicTexture (a texture Stellar paints itself) for 26.4, where the texture classes were
 * rewritten. Same methods, so the code using it stays the same; the build points its imports here (see the
 * replacements in build.gradle). It is also its own TextureProvider: registerProvider(id, texture) puts it in
 * the TextureManager, and release(id) closes it, as register/release did. A resource reload keeps it as it is.
 ^/
public class DynamicTexture implements TextureHandle, TextureProvider<DynamicTexture.Kept, DynamicTexture>, AutoCloseable {
	private NativeImage pixels;
	private GpuTexture texture;
	private GpuTextureView textureView;
	private GpuSampler sampler;
	/^* Set while the TextureManager reloads: it hands the same texture back, so it must not be closed. ^/
	private boolean reloading;

	public DynamicTexture(Supplier<String> label, NativeImage image) {
		this.pixels = image;
		create(label);
		upload();
	}

	public DynamicTexture(String label, int width, int height, boolean zero) {
		this(() -> label, width, height, zero);
	}

	public DynamicTexture(Supplier<String> label, int width, int height, boolean zero) {
		this.pixels = new NativeImage(width, height, zero);
		create(label);
	}

	private void create(Supplier<String> label) {
		GpuDevice device = RenderSystem.getDevice();
		texture = device.createTexture(label, 5, GpuFormat.RGBA8_UNORM, pixels.getWidth(), pixels.getHeight(), 1, 1);
		sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST);
		textureView = device.createTextureView(texture);
	}

	public void upload() {
		if (texture != null && !texture.isClosed()) pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture);
	}

	public NativeImage getPixels() {
		return pixels;
	}

	public void setPixels(NativeImage pixels) {
		this.pixels.close();
		this.pixels = pixels;
	}

	public GpuTexture getTexture() {
		return texture;
	}

	public GpuTextureView getTextureView() {
		return textureView;
	}

	public GpuSampler getSampler() {
		return sampler;
	}

	public void setSampler(GpuSampler sampler) {
		this.sampler = sampler;
	}

	@Override
	public GpuTextureView textureView() {
		return textureView;
	}

	@Override
	public GpuSampler sampler() {
		return sampler;
	}

	@Override
	public void close() {
		pixels.close();
		if (textureView != null) textureView.close();
		if (texture != null) texture.close();
		textureView = null;
		texture = null;
	}

	// ---- TextureProvider: the TextureManager asks for "the texture" and always gets this one

	@Override
	public Kept prepareState(ResourceManager resources, Identifier id) throws IOException {
		reloading = true;
		return new Kept();
	}

	@Override
	public Kept missingState() {
		reloading = true;
		return new Kept();
	}

	@Override
	public DynamicTexture createTexture(Kept state, Identifier id) {
		reloading = false;
		return this;
	}

	@Override
	public void dumpContents(Identifier id, Path dir, DynamicTexture handle) {
		if (pixels.isClosed()) return;
		try {
			pixels.writeToFile(dir.resolve(id.toDebugFileName() + ".png"));
		} catch (IOException ignored) {
			// a debug dump only
		}
	}

	@Override
	public void releaseTexture(DynamicTexture handle) {
		if (!reloading) close();
	}

	/^* Nothing to load: the pixels are Stellar's. ^/
	public record Kept() implements TextureProvider.IntermediaryResources {
		@Override
		public void close() {
		}
	}
}
*///?}
