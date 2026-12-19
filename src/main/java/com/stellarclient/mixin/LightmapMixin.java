package com.stellarclient.mixin;

import com.stellarclient.module.Modules;
//? if >=1.21.2 {
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if <1.21.2 {
/*@Mixin(net.minecraft.client.renderer.LightTexture.class)
public abstract class LightmapMixin {
	// Fullbright: light the world as night vision does.
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/player/LocalPlayer;hasEffect(Lnet/minecraft/core/Holder;)Z", ordinal = 0))
	private boolean stellar$fullbrightOn(boolean nightVision) {
		return nightVision || Modules.FULLBRIGHT.enabled;
	}

	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/GameRenderer;getNightVisionScale(Lnet/minecraft/world/entity/LivingEntity;F)F"))
	private float stellar$fullbright(net.minecraft.world.entity.LivingEntity entity, float partialTicks,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<Float> original) {
		float vision = entity.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION) ? original.call(entity, partialTicks) : 0f;
		if (!Modules.FULLBRIGHT.enabled) return vision;
		return Math.max(vision, Modules.FULLBRIGHT.strength.get().floatValue() / 100f);
	}
}
*///?} else {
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
