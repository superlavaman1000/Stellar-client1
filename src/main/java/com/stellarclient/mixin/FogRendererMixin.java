package com.stellarclient.mixin;

import com.stellarclient.module.Modules;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
//? if <1.21.2 {
/*import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?} else {
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
//?}
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No Fog, Clear Water and Clear Lava: push the environmental fog back after vanilla works it out. */
//? if <1.21.2 {
/*@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	// Far enough that fog never shows.
	private static final float FAR = 100_000f;

	@Inject(method = "setupFog", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderFogStart(F)V"))
	private static void stellar$clearFog(Camera camera, FogRenderer.FogMode mode, float renderDistance, boolean thick, float partialTick, CallbackInfo ci,
		@com.llamalad7.mixinextras.sugar.Local FogRenderer.FogData fog) {
		// Blindness and Darkness keep their fog: seeing through them would be an unfair advantage.
		if (camera.getEntity() instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return;
		FogType type = camera.getFluidInCamera();
		if (type == FogType.WATER) {
			if (!Modules.CLEAR_WATER.enabled) return;
			float times = Modules.CLEAR_WATER.multiplier();
			if (times == 0) {
				clear(fog);
				return;
			}
			float end = fog.end;
			if (Modules.CLEAR_WATER.instant.get() && camera.getEntity() instanceof LocalPlayer player) {
				end /= Math.max(0.25f, player.getWaterVision()); // undo the slow fade-in after diving
			}
			fog.end = end * times;
			return;
		}
		if (type == FogType.LAVA && Modules.CLEAR_LAVA.enabled && !(Modules.NO_FOG.enabled && Modules.NO_FOG.lava.get())) {
			if (Modules.CLEAR_LAVA.noFog()) {
				clear(fog);
			} else {
				fog.start = 0;
				fog.end = com.stellarclient.visual.ClearLavaModule.HAZE_END;
			}
			return;
		}
		if (!Modules.NO_FOG.enabled) return;
		if (type == FogType.LAVA && Modules.NO_FOG.lava.get()) clear(fog);
		else if (type == FogType.POWDER_SNOW && Modules.NO_FOG.snow.get()) clear(fog);
		else if (type == FogType.NONE && Modules.NO_FOG.world.get() && mode != FogRenderer.FogMode.FOG_SKY) clear(fog);
	}

	private static void clear(FogRenderer.FogData fog) {
		fog.start = FAR;
		fog.end = FAR;
	}
}
*///?} else {
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	/** Far enough that fog never shows; the render distance fade at the edge of the world stays. */
	private static final float FAR = 100_000f;

	@Inject(method = "setupFog", at = @At("RETURN"))
	private void stellar$clearFog(Camera camera, int renderDistanceInChunks, DeltaTracker deltaTracker, float darkenWorldAmount, ClientLevel level,
		//? if >=26.4
		/*boolean bossFog,*/
		CallbackInfoReturnable<FogData> cir) {
		FogData fog = cir.getReturnValue();
		// Blindness and Darkness keep their fog: seeing through them would be an unfair advantage.
		if (camera.entity() instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return;
		//? if >=26.4 {
		/*FogType type = camera.getFogType();
		*///?} else
		FogType type = camera.getFluidInCamera();
		if (type == FogType.WATER) {
			if (!Modules.CLEAR_WATER.enabled) return;
			float times = Modules.CLEAR_WATER.multiplier();
			if (times == 0) {
				clear(fog, true);
				return;
			}
			float end = fog.environmentalEnd;
			if (Modules.CLEAR_WATER.instant.get() && camera.entity() instanceof LocalPlayer player) {
				end /= Math.max(0.25f, player.getWaterVision()); // undo the slow fade-in after diving
			}
			fog.environmentalEnd = end * times;
			fog.skyEnd = fog.environmentalEnd;
			fog.cloudEnd = fog.environmentalEnd;
			return;
		}
		if (type == FogType.LAVA && Modules.CLEAR_LAVA.enabled && !(Modules.NO_FOG.enabled && Modules.NO_FOG.lava.get())) {
			if (Modules.CLEAR_LAVA.noFog()) {
				clear(fog, true);
			} else {
				// A thin haze in lava's own orange: clear up close, orange in the distance.
				fog.environmentalStart = 0;
				fog.environmentalEnd = com.stellarclient.visual.ClearLavaModule.HAZE_END;
				fog.skyEnd = fog.environmentalEnd;
				fog.cloudEnd = fog.environmentalEnd;
			}
			return;
		}
		if (!Modules.NO_FOG.enabled) return;
		if (type == FogType.LAVA && Modules.NO_FOG.lava.get()) clear(fog, true);
		else if (type == FogType.POWDER_SNOW && Modules.NO_FOG.snow.get()) clear(fog, true);
		else if (type == FogType.NONE && Modules.NO_FOG.world.get()) clear(fog, false);
	}

	private static void clear(FogData fog, boolean skyToo) {
		fog.environmentalStart = FAR;
		fog.environmentalEnd = FAR;
		if (skyToo) {
			fog.skyEnd = FAR;
			fog.cloudEnd = FAR;
		}
	}
}
//?}
