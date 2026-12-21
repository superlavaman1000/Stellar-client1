package com.stellarclient.mixin;

import com.stellarclient.cosmetics.sky.SkyRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Custom skies (Wardrobe, Skies): the overworld's sky colour gives way to the sky you wear, drawn where vanilla
 * draws its sky disc, so the sunrise glow, sun, moon and dark lower half still go on top. Its own stars stand in
 * for vanilla's. The Nether has no sky and the End draws its own, so neither is touched.
 */
//? if <1.21.2 {
/*@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
public abstract class CustomSkyMixin {
	// 1.21: the sky disc is drawn inline in renderSky; the custom sky goes over it, before the sunrise glow.
	@Inject(method = "renderSky", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;enableBlend()V", ordinal = 0))
	private void stellar$customSky(org.joml.Matrix4f frustum, org.joml.Matrix4f projection, float partialTick, net.minecraft.client.Camera camera,
		boolean foggy, Runnable fogSetup, CallbackInfo ci) {
		SkyRender.draw(null, frustum);
	}

	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "renderSky",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getStarBrightness(F)F"))
	private float stellar$customSkyStars(float brightness) {
		return SkyRender.hidesStars() ? 0 : brightness;
	}
}
*///?} else {
@Mixin(net.minecraft.client.renderer.SkyRenderer.class)
public abstract class CustomSkyMixin {
	//? if >=26.3 {
	@Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
	private void stellar$customSky(com.mojang.renderpearl.api.commands.RenderPass pass, org.joml.Vector3fc color, CallbackInfo ci) {
		if (SkyRender.draw(pass, null)) ci.cancel();
	}
	//?} else {
	/*@Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
	private void stellar$customSky(CallbackInfo ci) {
		if (SkyRender.draw(null, null)) ci.cancel();
	}
	*///?}

	@Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
	private void stellar$customSkyStars(CallbackInfo ci) {
		if (SkyRender.hidesStars()) ci.cancel();
	}

	//? if >=1.21.9 {
	// (the name split in two so the build's pre-26.1 rename of the GUI's methods leaves it alone)
	@Inject(method = "extract" + "RenderState*", at = @At("TAIL"))
	private void stellar$customSkyState(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) net.minecraft.client.renderer.state.level.SkyRenderState state) {
		SkyRender.state(state.sunAngle, state.rainBrightness);
	}
	//?}
}
//?}
