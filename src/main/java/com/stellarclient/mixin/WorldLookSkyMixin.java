package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stellarclient.module.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Time and Weather: the sun, moon and stars, which rain hides, and (before 1.21.11) where the sun stands. */
//? if >=1.21.9 {
@Mixin(net.minecraft.client.renderer.SkyRenderer.class)
public abstract class WorldLookSkyMixin {
	// (the name split in two so the build's pre-26.1 rename of the GUI's methods leaves it alone)
	@ModifyExpressionValue(method = "extract" + "RenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
	private float stellar$rain(float rain) {
		return Modules.WORLD_LOOK.rain(rain);
	}

	//? if <1.21.11 {
	/*@ModifyExpressionValue(method = "extract" + "RenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getTimeOfDay(F)F"))
	private float stellar$time(float time) {
		return Modules.WORLD_LOOK.timeOfDay(time);
	}

	@ModifyExpressionValue(method = "extract" + "RenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getSunAngle(F)F"))
	private float stellar$angle(float angle) {
		return Modules.WORLD_LOOK.sunAngle(angle);
	}
	*///?}
}
//?} elif >=1.21.2 {
/*// The sky is drawn in a lambda there, which keeps its intermediary name.
@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
public abstract class WorldLookSkyMixin {
	@ModifyExpressionValue(method = "method_62215", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getTimeOfDay(F)F"))
	private float stellar$time(float time) {
		return Modules.WORLD_LOOK.timeOfDay(time);
	}

	@ModifyExpressionValue(method = "method_62215", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getSunAngle(F)F"))
	private float stellar$angle(float angle) {
		return Modules.WORLD_LOOK.sunAngle(angle);
	}

	@ModifyExpressionValue(method = "method_62215", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
	private float stellar$rain(float rain) {
		return Modules.WORLD_LOOK.rain(rain);
	}
}
*///?} else {
/*@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
public abstract class WorldLookSkyMixin {
	@ModifyExpressionValue(method = "renderSky", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getTimeOfDay(F)F"))
	private float stellar$time(float time) {
		return Modules.WORLD_LOOK.timeOfDay(time);
	}

	@ModifyExpressionValue(method = "renderSky", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getSunAngle(F)F"))
	private float stellar$angle(float angle) {
		return Modules.WORLD_LOOK.sunAngle(angle);
	}

	@ModifyExpressionValue(method = "renderSky", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
	private float stellar$rain(float rain) {
		return Modules.WORLD_LOOK.rain(rain);
	}
}
*///?}
