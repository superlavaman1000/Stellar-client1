package com.stellarclient.mixin;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.stellarclient.module.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.client.renderer.LightTexture;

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
import com.stellarclient.module.Modules;
//? if =1.21.4 {
/*import net.minecraft.client.renderer.LightTexture;
*///?}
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
*///?} else {
//? if >=26.1 {
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
//?}
//? if !=1.21.4 {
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
*///?} else if >=26.1 {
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
//?} else if =1.21.5 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderPass;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 1.21.5: the lightmap is drawn straight away by LightTexture.updateLightTexture; Fullbright raises the night
// vision uniform the same way 26.3 raises the render state's night vision intensity.
@Mixin(LightTexture.class)
public abstract class LightmapMixin {
	@WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;setUniform(Ljava/lang/String;[F)V"))
	private void stellar$fullbright(RenderPass pass, String name, float[] values, Operation<Void> original) {
		if (Modules.FULLBRIGHT.enabled && "NightVisionFactor".equals(name) && values.length == 1) {
			float strength = Modules.FULLBRIGHT.strength.get().floatValue() / 100f;
			values = new float[] {Math.max(values[0], strength)};
		}
		original.call(pass, name, values);
	}
}
*///?} else {
/*@Mixin(net.minecraft.client.renderer.LightTexture.class)
public abstract class LightmapMixin {
	// 1.21.11 builds the lightmap uniform in updateLightTexture; the fourth float is the night vision scale.
	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE",
		target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 3))
	private float stellar$fullbright(float nightVision) {
		if (!Modules.FULLBRIGHT.enabled) return nightVision;
		return Math.max(nightVision, Modules.FULLBRIGHT.strength.get().floatValue() / 100f);
	}
}
*///?}
//?} else {
/*import org.spongepowered.asm.mixin.injection.ModifyArg;
@Mixin(LightTexture.class)
public abstract class LightmapMixin {
	@ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE",
		target = "Lcom/mojang/blaze3d/shaders/AbstractUniform;set(F)V", ordinal = 3))
	private float stellar$fullbright(float nightVision) {
		if (Modules.FULLBRIGHT.enabled) {
			float strength = Modules.FULLBRIGHT.strength.get().floatValue() / 100f;
			return Math.max(nightVision, strength);
		}
		return nightVision;
	}
}
*///?}
//?}
//?}
