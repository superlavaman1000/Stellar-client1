package com.stellarclient.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.stellarclient.cosmetics.sky.SkyRender;
import net.minecraft.client.Camera;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Custom skies: vanilla's fog colour leans to the horizon of the sky you wear while it shows, so distant terrain
 * meets that sky instead of a band of vanilla blue (see SkyRender.tintFog).
 */
//? if <1.21.2 {
/*@Mixin(net.minecraft.client.renderer.FogRenderer.class)
public abstract class CustomSkyFogMixin {
	@org.spongepowered.asm.mixin.Shadow
	private static float fogRed;
	@org.spongepowered.asm.mixin.Shadow
	private static float fogGreen;
	@org.spongepowered.asm.mixin.Shadow
	private static float fogBlue;

	// 1.21 keeps the colour in three statics, cleared to and sent to the shader from there.
	@Inject(method = "setupColor", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;clearColor(FFFF)V"))
	private static void stellar$skyFog(CallbackInfo ci, @Local(argsOnly = true) Camera camera) {
		float[] c = {fogRed, fogGreen, fogBlue};
		if (!SkyRender.tintFog(camera, c)) return;
		fogRed = c[0];
		fogGreen = c[1];
		fogBlue = c[2];
	}
}
*///?} else if <1.21.6 {
/*@Mixin(net.minecraft.client.renderer.FogRenderer.class)
public abstract class CustomSkyFogMixin {
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "computeFogColor", at = @At("RETURN"))
	private static Vector4f stellar$skyFog(Vector4f color, @Local(argsOnly = true) Camera camera) {
		Vector4f tinted = new Vector4f(color);
		SkyRender.tintFog(camera, tinted);
		return tinted;
	}
}
*///?} else if <26.1 {
/*@Mixin(net.minecraft.client.renderer.fog.FogRenderer.class)
public abstract class CustomSkyFogMixin {
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "computeFogColor", at = @At("RETURN"))
	private Vector4f stellar$skyFog(Vector4f color, @Local(argsOnly = true) Camera camera) {
		Vector4f tinted = new Vector4f(color);
		SkyRender.tintFog(camera, tinted);
		return tinted;
	}
}
*///?} else {
@Mixin(net.minecraft.client.renderer.fog.FogRenderer.class)
public abstract class CustomSkyFogMixin {
	// 26.1 and newer fill the colour into a vector the caller passes.
	@Inject(method = "computeFogColor", at = @At("TAIL"))
	private void stellar$skyFog(CallbackInfo ci, @Local(argsOnly = true) Camera camera, @Local(argsOnly = true) Vector4f color) {
		SkyRender.tintFog(camera, color);
	}
}
//?}
