package com.stellarclient.mixin;

import com.stellarclient.module.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//? if =1.21.2 {
/*import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(net.minecraft.util.LightCoordsUtil.class) // LightTexture on 1.21.2
public abstract class LightmapMixin {
	// Fullbright: the lightmap shader's night vision factor (the 4th float uniform updateLightTexture sets).
	@ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/shaders/AbstractUniform;set(F)V", ordinal = 3))
	private float stellar$fullbright(float nightVision) {
		if (!Modules.FULLBRIGHT.enabled) return nightVision;
		return Math.max(nightVision, Modules.FULLBRIGHT.strength.get().floatValue() / 100f);
	}
}
*///?} else if <26.1 {
/*import net.minecraft.client.renderer.LightTexture;

@Mixin(LightTexture.class)
public abstract class LightmapMixin {
	// Fullbright: the night vision factor is the fourth float written to the lightmap uniforms (after ambient, sky, block flicker).
	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE",
		target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 3))
	private float stellar$fullbright(float nightVision) {
		if (!Modules.FULLBRIGHT.enabled) return nightVision;
		return Math.max(nightVision, Modules.FULLBRIGHT.strength.get().floatValue() / 100f);
	}
}
*///?} else {
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapMixin {
	/** Fullbright: light the world as night vision does. */
	@Inject(method = "extract", at = @At("RETURN"))
	private void stellar$fullbright(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
		if (Modules.FULLBRIGHT.enabled) {
			float strength = Modules.FULLBRIGHT.strength.get().floatValue() / 100f;
			state.nightVisionEffectIntensity = Math.max(state.nightVisionEffectIntensity, strength);
		}
	}
}
//?}
