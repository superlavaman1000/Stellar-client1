package com.stellarclient.mixin;

import com.stellarclient.module.Modules;
//? if >=26.1 {
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=26.1 {
@Mixin(LightmapRenderStateExtractor.class)
//?} else
/*@Mixin(net.minecraft.client.renderer.LightTexture.class)*/
public abstract class LightmapMixin {
	//? if >=26.1 {
	/** Fullbright: light the world as night vision does. */
	@Inject(method = "extract", at = @At("RETURN"))
	private void stellar$fullbright(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
		if (Modules.FULLBRIGHT.enabled) {
			float strength = Modules.FULLBRIGHT.strength.get().floatValue() / 100f;
			state.nightVisionEffectIntensity = Math.max(state.nightVisionEffectIntensity, strength);
		}
	}
	//?} else {
	/*// 1.21.11 builds the lightmap uniform in updateLightTexture; the fourth float is the night vision scale.
	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE",
		target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 3))
	private float stellar$fullbright(float nightVision) {
		if (!Modules.FULLBRIGHT.enabled) return nightVision;
		return Math.max(nightVision, Modules.FULLBRIGHT.strength.get().floatValue() / 100f);
	}
	*///?}
}
