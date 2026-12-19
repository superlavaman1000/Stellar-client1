package com.stellarclient.mixin;

import com.mojang.blaze3d.platform.IconSet;
import com.mojang.blaze3d.platform.Window;
import com.stellarclient.StellarClient;
import com.stellarclient.gui.loading.StellarLoading;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
//? if <1.21.2 {
/*import net.minecraft.server.packs.PackResources;
*///?} else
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
	@Shadow
	private void setIcon(List<IoSupplier<InputStream>> icons) throws IOException {
	}

	//? if <1.21.2 {
	/*@Inject(method = "setIcon(Lnet/minecraft/server/packs/PackResources;Lcom/mojang/blaze3d/platform/IconSet;)V", at = @At("HEAD"), cancellable = true)
	private void stellar$icon(PackResources resources, IconSet icons, CallbackInfo ci) {
	*///?} else {
	@Inject(method = "setIcon(Lnet/minecraft/server/packs/PackMetadataResources;Lcom/mojang/blaze3d/platform/IconSet;)V", at = @At("HEAD"), cancellable = true)
	private void stellar$icon(PackMetadataResources resources, IconSet icons, CallbackInfo ci) {
	//?}
		try {
			setIcon(StellarLoading.icons());
			ci.cancel();
		} catch (IOException | RuntimeException e) {
			// Keep Minecraft's own icon if ours can't be set.
			StellarClient.LOGGER.warn("Couldn't set the Stellar window icon: {}", e.toString());
		}
	}
}
