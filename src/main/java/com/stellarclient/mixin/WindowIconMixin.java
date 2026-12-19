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
//? if =1.21.2 {
/*@Mixin(Window.class)
public abstract class WindowIconMixin {
	@org.spongepowered.asm.mixin.injection.Redirect(method = "setIcon", at = @At(value = "INVOKE",
		target = "Lcom/mojang/blaze3d/platform/IconSet;getStandardIcons(Lnet/minecraft/server/packs/PackResources;)Ljava/util/List;"))
	private List<IoSupplier<InputStream>> stellar$icon(IconSet icons, net.minecraft.server.packs.PackResources resources) throws IOException {
		return StellarLoading.icons();
	}
}
*///?} else {
@Mixin(Window.class)
public abstract class WindowIconMixin {
	//? if !=1.21.4 {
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
	//?} else {
	/*@org.spongepowered.asm.mixin.injection.Redirect(method = "setIcon", at = @At(value = "INVOKE",
		target = "Lcom/mojang/blaze3d/platform/IconSet;getStandardIcons(Lnet/minecraft/server/packs/PackResources;)Ljava/util/List;"))
	private List<IoSupplier<InputStream>> stellar$icon(IconSet icons, net.minecraft.server.packs.PackResources resources) throws IOException {
		return StellarLoading.icons();
	}
	*///?}
}
//?}
