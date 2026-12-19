//? if >=1.21.5 {
package com.stellarclient.mixin;

import com.mojang.blaze3d.platform.IconSet;
import com.mojang.blaze3d.platform.Window;
import com.stellarclient.StellarClient;
import com.stellarclient.gui.loading.StellarLoading;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
//? if >=26.3
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Stellar icon on the game window and taskbar instead of Minecraft's grass block. */
@Mixin(Window.class)
public abstract class WindowIconMixin {
	//? if >=26.3 {
	@Shadow
	private void setIcon(List<IoSupplier<InputStream>> icons) throws IOException {
	}

	@Inject(method = "setIcon(Lnet/minecraft/server/packs/PackMetadataResources;Lcom/mojang/blaze3d/platform/IconSet;)V", at = @At("HEAD"), cancellable = true)
	private void stellar$icon(PackMetadataResources resources, IconSet icons, CallbackInfo ci) {
		try {
			setIcon(StellarLoading.icons());
			ci.cancel();
		} catch (IOException | RuntimeException e) {
			// Keep Minecraft's own icon if ours can't be set.
			StellarClient.LOGGER.warn("Couldn't set the Stellar window icon: {}", e.toString());
		}
	}
	//?} else {
	/*// 26.2 (GLFW): vanilla reads the icon PNGs from the pack and sets them itself; hand it ours instead (not on macOS).
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "setIcon", at = @At(value = "INVOKE",
		target = "Lcom/mojang/blaze3d/platform/IconSet;getStandardIcons(Lnet/minecraft/server/packs/PackResources;)Ljava/util/List;"))
	private List<IoSupplier<InputStream>> stellar$icon(List<IoSupplier<InputStream>> vanilla) {
		return StellarLoading.icons();
	}
	*///?}
}
//?} else {
/*package com.stellarclient.mixin;

import com.mojang.blaze3d.platform.IconSet;
import com.mojang.blaze3d.platform.Window;
import com.stellarclient.StellarClient;
import com.stellarclient.gui.loading.StellarLoading;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.4: setIcon(PackResources, IconSet).
@Mixin(Window.class)
public abstract class WindowIconMixin {
	@Shadow
	@org.spongepowered.asm.mixin.Final
	private long window;

	// 1.21.4 has no setIcon(List): the Windows and Linux path of vanilla setIcon, with our images (macOS keeps its own).
	@org.spongepowered.asm.mixin.Unique
	private void setIcon(List<IoSupplier<InputStream>> icons) throws IOException {
		int platform = org.lwjgl.glfw.GLFW.glfwGetPlatform();
		if (platform != org.lwjgl.glfw.GLFW.GLFW_PLATFORM_WIN32 && platform != org.lwjgl.glfw.GLFW.GLFW_PLATFORM_X11) throw new IOException("platform " + platform);
		List<java.nio.ByteBuffer> buffers = new java.util.ArrayList<>(icons.size());
		try (org.lwjgl.system.MemoryStack stack = org.lwjgl.system.MemoryStack.stackPush()) {
			org.lwjgl.glfw.GLFWImage.Buffer images = org.lwjgl.glfw.GLFWImage.malloc(icons.size(), stack);
			for (int i = 0; i < icons.size(); i++) {
				try (com.mojang.blaze3d.platform.NativeImage image = com.mojang.blaze3d.platform.NativeImage.read(icons.get(i).get())) {
					java.nio.ByteBuffer pixels = org.lwjgl.system.MemoryUtil.memAlloc(image.getWidth() * image.getHeight() * 4);
					buffers.add(pixels);
					pixels.asIntBuffer().put(image.getPixelsABGR());
					images.position(i);
					images.width(image.getWidth());
					images.height(image.getHeight());
					images.pixels(pixels);
				}
			}
			org.lwjgl.glfw.GLFW.glfwSetWindowIcon(window, images.position(0));
		} finally {
			buffers.forEach(org.lwjgl.system.MemoryUtil::memFree);
		}
	}

	@Inject(method = "setIcon(Lnet/minecraft/server/packs/PackResources;Lcom/mojang/blaze3d/platform/IconSet;)V", at = @At("HEAD"), cancellable = true)
	private void stellar$icon(PackResources resources, IconSet icons, CallbackInfo ci) {
		try {
			setIcon(StellarLoading.icons());
			ci.cancel();
		} catch (IOException | RuntimeException e) {
			StellarClient.LOGGER.warn("Couldn't set the Stellar window icon: {}", e.toString());
		}
	}
}
*///?}
