package com.stellarclient.mixin;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.stellarclient.module.Modules;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/^* No Fog, Clear Water and Clear Lava: push the environmental fog back after vanilla works it out. ^/
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	/^* Far enough that fog never shows; the render distance fade at the edge of the world stays. ^/
	private static final float FAR = 100_000f;

	// Before 1.21.9 (1.21.6 to 1.21.8): the FogData is a local, filled in before the GPU buffer is written.
	@Inject(method = "setupFog", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;getDevice()Lcom/mojang/blaze3d/systems/GpuDevice;"))
	private void stellar$clearFog(Camera camera, int renderDistanceInChunks, boolean bossFog, DeltaTracker deltaTracker, float darkenWorldAmount, ClientLevel level,
		CallbackInfoReturnable<org.joml.Vector4f> cir, @com.llamalad7.mixinextras.sugar.Local FogData fog) {
		stellar$apply(camera, fog);
	}

	private static void stellar$apply(Camera camera, FogData fog) {
		// Blindness and Darkness keep their fog: seeing through them would be an unfair advantage.
		if (camera.entity() instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return;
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
*///?} else {
//? if =1.21.4 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
*///?}

//? if =1.21.5 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.shaders.FogShape;
import com.stellarclient.module.Modules;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FogParameters;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// No Fog, Clear Water and Clear Lava on 1.21.5: FogRenderer.setupFog returns one FogParameters per mode (terrain or
// sky); the same rules as 26.3's FogData version, with the sky mode standing in for 26.3's sky and cloud ends.
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	private static final float FAR = 100_000f;

	@ModifyReturnValue(method = "setupFog", at = @At("RETURN"))
	private static FogParameters stellar$clearFog(FogParameters fog, Camera camera, FogRenderer.FogMode mode, Vector4f color, float renderDistance,
		boolean thick, float partialTick) {
		if (fog == FogParameters.NO_FOG) return fog;
		boolean sky = mode == FogRenderer.FogMode.FOG_SKY;
		// Blindness and Darkness keep their fog: seeing through them would be an unfair advantage.
		if (camera.getEntity() instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return fog;
		FogType type = camera.getFluidInCamera();
		if (type == FogType.WATER) {
			if (!Modules.CLEAR_WATER.enabled) return fog;
			float times = Modules.CLEAR_WATER.multiplier();
			if (times == 0) return far(fog);
			float end = fog.end();
			if (Modules.CLEAR_WATER.instant.get() && camera.getEntity() instanceof LocalPlayer player) {
				end /= Math.max(0.25f, player.getWaterVision()); // undo the slow fade-in after diving
			}
			return with(fog, fog.start(), end * times);
		}
		if (type == FogType.LAVA && Modules.CLEAR_LAVA.enabled && !(Modules.NO_FOG.enabled && Modules.NO_FOG.lava.get())) {
			if (Modules.CLEAR_LAVA.noFog()) return far(fog);
			// A thin haze in lava's own orange: clear up close, orange in the distance.
			return with(fog, 0, com.stellarclient.visual.ClearLavaModule.HAZE_END);
		}
		if (!Modules.NO_FOG.enabled) return fog;
		if (type == FogType.LAVA && Modules.NO_FOG.lava.get()) return far(fog);
		if (type == FogType.POWDER_SNOW && Modules.NO_FOG.snow.get()) return far(fog);
		if (type == FogType.NONE && Modules.NO_FOG.world.get() && !sky) return far(fog);
		return fog;
	}

	private static FogParameters far(FogParameters fog) {
		return with(fog, FAR, FAR);
	}

	private static FogParameters with(FogParameters fog, float start, float end) {
		return new FogParameters(start, end, fog.shape(), fog.red(), fog.green(), fog.blue(), fog.alpha());
	}
}
*///?} else {
import com.stellarclient.module.Modules;
import net.minecraft.client.Camera;
//? if !=1.21.4 {
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
//?}
import net.minecraft.client.player.LocalPlayer;
//? if <1.21.2 {
/*import net.minecraft.client.renderer.FogRenderer;
*///?} else {
//? if !=1.21.4 {
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
//?} else {
/*import net.minecraft.client.renderer.FogParameters;
import net.minecraft.client.renderer.FogRenderer;
*///?}
//?}
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
//? if =1.21.4 {
/*import org.joml.Vector4f;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//? if !=1.21.4 {
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No Fog, Clear Water and Clear Lava: push the environmental fog back after vanilla works it out. */
//?}
//? if <1.21.2 {
/*@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	// Far enough that fog never shows.
	private static final float FAR = 100_000f;

	// 1.21 keeps the fog numbers in a private FogData, so the values are changed as they go to the shader.
	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "setupFog", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderFogStart(F)V"))
	private static float stellar$fogStart(float start, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Camera camera,
		@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) FogRenderer.FogMode mode) {
		return stellar$fog(camera, mode, start, false);
	}

	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "setupFog", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderFogEnd(F)V"))
	private static float stellar$fogEnd(float end, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Camera camera,
		@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) FogRenderer.FogMode mode) {
		return stellar$fog(camera, mode, end, true);
	}

	private static float stellar$fog(Camera camera, FogRenderer.FogMode mode, float value, boolean end) {
		// Blindness and Darkness keep their fog: seeing through them would be an unfair advantage.
		if (camera.getEntity() instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return value;
		FogType type = camera.getFluidInCamera();
		if (type == FogType.WATER) {
			if (!Modules.CLEAR_WATER.enabled) return value;
			float times = Modules.CLEAR_WATER.multiplier();
			if (times == 0) return FAR;
			if (!end) return value;
			if (Modules.CLEAR_WATER.instant.get() && camera.getEntity() instanceof LocalPlayer player) {
				value /= Math.max(0.25f, player.getWaterVision()); // undo the slow fade-in after diving
			}
			return value * times;
		}
		if (type == FogType.LAVA && Modules.CLEAR_LAVA.enabled && !(Modules.NO_FOG.enabled && Modules.NO_FOG.lava.get())) {
			if (Modules.CLEAR_LAVA.noFog()) return FAR;
			return end ? com.stellarclient.visual.ClearLavaModule.HAZE_END : 0;
		}
		if (!Modules.NO_FOG.enabled) return value;
		if (type == FogType.LAVA && Modules.NO_FOG.lava.get()) return FAR;
		if (type == FogType.POWDER_SNOW && Modules.NO_FOG.snow.get()) return FAR;
		if (type == FogType.NONE && Modules.NO_FOG.world.get() && mode != FogRenderer.FogMode.FOG_SKY) return FAR;
		return value;
	}
}
*///?} else {
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	/** Far enough that fog never shows; the render distance fade at the edge of the world stays. */
	private static final float FAR = 100_000f;

	//? if !=1.21.4 {
	//? if =1.21.2 {
	/*// 1.21.2 works fog out once for the sky and once for the terrain, as an immutable FogParameters.
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "setupFog", at = @At("RETURN"))
	private static net.minecraft.client.renderer.FogParameters stellar$clearFog(net.minecraft.client.renderer.FogParameters params,
		@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Camera camera,
		@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) FogRenderer.FogMode mode) {
		if (params == net.minecraft.client.renderer.FogParameters.NO_FOG) return params;
		FogData fog = new FogData(params.start(), params.end());
		stellar$apply(camera, fog);
		boolean sky = mode == FogRenderer.FogMode.FOG_SKY;
		return new net.minecraft.client.renderer.FogParameters(sky ? params.start() : fog.environmentalStart, sky ? fog.skyEnd : fog.environmentalEnd,
			params.shape(), params.red(), params.green(), params.blue(), params.alpha());
	}
	*///?} else if >=26.1 {
	@Inject(method = "setupFog", at = @At("RETURN"))
	private void stellar$clearFog(Camera camera, int renderDistanceInChunks, DeltaTracker deltaTracker, float darkenWorldAmount, ClientLevel level,
		//? if >=26.4
		/*boolean bossFog,*/
		CallbackInfoReturnable<FogData> cir) {
		stellar$apply(camera, cir.getReturnValue());
	}
	//?} else if >=1.21.11 {
	/*// Before 26.1 (checked on 1.21.11): setupFog returns the fog colour and writes its local FogData straight into the fog buffer:
	// change the FogData just before that (the buffer is mapped right after the only RenderSystem.getDevice() call).
	@Inject(method = "setupFog", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;getDevice()Lcom/mojang/blaze3d/systems/GpuDevice;"))
	private void stellar$clearFog(Camera camera, int renderDistanceInChunks, DeltaTracker deltaTracker, float darkenWorldAmount, ClientLevel level,
		CallbackInfoReturnable<org.joml.Vector4f> cir, @com.llamalad7.mixinextras.sugar.Local FogData fog) {
		stellar$apply(camera, fog);
	}
	*///?} else {
	/*// 1.21.9-1.21.10: as 1.21.11, with a boolean foggy parameter.
	@Inject(method = "setupFog", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;getDevice()Lcom/mojang/blaze3d/systems/GpuDevice;"))
	private void stellar$clearFog(Camera camera, int renderDistanceInChunks, boolean foggy, DeltaTracker deltaTracker, float darkenWorldAmount, ClientLevel level,
		CallbackInfoReturnable<org.joml.Vector4f> cir, @com.llamalad7.mixinextras.sugar.Local FogData fog) {
		stellar$apply(camera, fog);
	}
	*///?}

	private static void stellar$apply(Camera camera, FogData fog) {
		// Blindness and Darkness keep their fog: seeing through them would be an unfair advantage.
		if (camera.entity() instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return;
	//?} else {
	/*@ModifyReturnValue(method = "setupFog", at = @At("RETURN"))
	private static FogParameters stellar$clearFog(FogParameters fog, Camera camera, FogRenderer.FogMode mode, Vector4f color, float renderDistance,
		boolean thick, float partialTick) {
		if (fog == FogParameters.NO_FOG) return fog;
		if (camera.getEntity() instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return fog;
	*///?}
		//? if >=26.4 {
		/*FogType type = camera.getFogType();
		*///?} else
		FogType type = camera.getFluidInCamera();
		if (type == FogType.WATER) {
			//? if !=1.21.4 {
			if (!Modules.CLEAR_WATER.enabled) return;
			//?} else {
			/*if (!Modules.CLEAR_WATER.enabled) return fog;
			*///?}
			float times = Modules.CLEAR_WATER.multiplier();
			//? if !=1.21.4 {
			if (times == 0) {
				clear(fog, true);
				return;
			}
			float end = fog.environmentalEnd;
			if (Modules.CLEAR_WATER.instant.get() && camera.entity() instanceof LocalPlayer player) {
				end /= Math.max(0.25f, player.getWaterVision()); // undo the slow fade-in after diving
			//?} else {
			/*if (times == 0) return stellar$with(fog, FAR, FAR);
			float end = fog.end();
			if (Modules.CLEAR_WATER.instant.get() && camera.getEntity() instanceof LocalPlayer player) {
				end /= Math.max(0.25f, player.getWaterVision());
			*///?}
			}
			//? if !=1.21.4 {
			fog.environmentalEnd = end * times;
			fog.skyEnd = fog.environmentalEnd;
			fog.cloudEnd = fog.environmentalEnd;
			return;
			//?} else {
			/*return stellar$with(fog, fog.start(), end * times);
			*///?}
		}
		if (type == FogType.LAVA && Modules.CLEAR_LAVA.enabled && !(Modules.NO_FOG.enabled && Modules.NO_FOG.lava.get())) {
			//? if !=1.21.4 {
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
			//?} else {
			/*if (Modules.CLEAR_LAVA.noFog()) return stellar$with(fog, FAR, FAR);
			return stellar$with(fog, 0, com.stellarclient.visual.ClearLavaModule.HAZE_END);
			*///?}
		}
		//? if !=1.21.4 {
		if (!Modules.NO_FOG.enabled) return;
		if (type == FogType.LAVA && Modules.NO_FOG.lava.get()) clear(fog, true);
		else if (type == FogType.POWDER_SNOW && Modules.NO_FOG.snow.get()) clear(fog, true);
		else if (type == FogType.NONE && Modules.NO_FOG.world.get()) clear(fog, false);
		//?} else {
		/*if (!Modules.NO_FOG.enabled) return fog;
		if (type == FogType.LAVA && Modules.NO_FOG.lava.get()) return stellar$with(fog, FAR, FAR);
		if (type == FogType.POWDER_SNOW && Modules.NO_FOG.snow.get()) return stellar$with(fog, FAR, FAR);
		if (type == FogType.NONE && thick && Modules.NO_FOG.world.get() && mode == FogRenderer.FogMode.FOG_TERRAIN) {
			return stellar$with(fog, FAR, FAR);
		*///?}
	}

	//? if !=1.21.4 {
	private static void clear(FogData fog, boolean skyToo) {
		fog.environmentalStart = FAR;
		fog.environmentalEnd = FAR;
		if (skyToo) {
			fog.skyEnd = FAR;
			fog.cloudEnd = FAR;
	//?} else {
		/*return fog;
	*///?}
		}
	//? if =1.21.4 {
	/*private static FogParameters stellar$with(FogParameters fog, float start, float end) {
		return new FogParameters(start, end, fog.shape(), fog.red(), fog.green(), fog.blue(), fog.alpha());
	*///?}
	}
}
//?}
//?}
//?}
