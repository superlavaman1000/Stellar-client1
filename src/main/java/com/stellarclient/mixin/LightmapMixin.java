package com.stellarclient.mixin;

import com.stellarclient.module.Modules;
//? if >=26.1 {
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
//?} else {
/*import net.minecraft.client.renderer.LightTexture;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=26.1
@Mixin(LightmapRenderStateExtractor.class)
//? else
//@Mixin(LightTexture.class)
public abstract class LightmapMixin {
	/** Fullbright: light the world as night vision does. */
	//? if >=26.1 {
	@Inject(method = "extract", at = @At("RETURN"))
	private void stellar$fullbright(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
		if (Modules.FULLBRIGHT.enabled) {
			float strength = Modules.FULLBRIGHT.strength.get().floatValue() / 100f;
			state.nightVisionEffectIntensity = Math.max(state.nightVisionEffectIntensity, strength);
		}
	}
	//?} else {
	/*// The night vision factor is the fourth float written to the lightmap uniforms (after ambient, sky, block flicker).
	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE",
		target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 3))
	private float stellar$fullbright(float nightVision) {
		if (!Modules.FULLBRIGHT.enabled) return nightVision;
		return Math.max(nightVision, Modules.FULLBRIGHT.strength.get().floatValue() / 100f);
	}
	*///?}
}
