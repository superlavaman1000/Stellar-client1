package com.stellarclient.mixin;

import com.stellarclient.pvp.HitColorModule;
//? if >=26.4 {
/*import com.mojang.renderpearl.api.textures.GpuTexture;
import org.spongepowered.asm.mixin.injection.Redirect;
*///?} else
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hands the hurt-tint texture to Hit Color so it can repaint the red. */
@Mixin(OverlayTexture.class)
public abstract class OverlayTextureMixin {
	//? if >=26.4 {
	/*// 26.4 closes the texture once its pixels are written; Hit Color keeps it open to repaint it.
	@Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/textures/GpuTexture;close()V"))
	private void stellar$capture(GpuTexture texture) {
		HitColorModule.attach(texture);
	}
	*///?} else {
	@Shadow
	@Final
	private DynamicTexture texture;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void stellar$capture(CallbackInfo ci) {
		HitColorModule.attach(texture);
	}
	//?}
}
