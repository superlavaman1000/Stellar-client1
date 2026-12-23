package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stellarclient.module.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Time and Weather before 1.21.11: the fog's colour follows the time of day and the weather shown. Empty from 1.21.11 on: see WorldLookFogMixin. */
//? if >=1.21.11 {
@Mixin(net.minecraft.client.multiplayer.ClientLevel.class)
public abstract class WorldLookFogColorMixin {
}
//?} elif >=1.21.9 {
/*@Mixin(net.minecraft.client.renderer.fog.environment.AirBasedFogEnvironment.class)
public abstract class WorldLookFogColorMixin {
	@ModifyExpressionValue(method = "getBaseColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getTimeOfDay(F)F"))
	private float stellar$time(float time) {
		return Modules.WORLD_LOOK.timeOfDay(time);
	}

	@ModifyExpressionValue(method = "getBaseColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getSunAngle(F)F"))
	private float stellar$angle(float angle) {
		return Modules.WORLD_LOOK.sunAngle(angle);
	}

	@ModifyExpressionValue(method = "getBaseColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
	private float stellar$rain(float rain) {
		return Modules.WORLD_LOOK.rain(rain);
	}

	@ModifyExpressionValue(method = "getBaseColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getThunderLevel(F)F"))
	private float stellar$thunder(float thunder) {
		return Modules.WORLD_LOOK.thunder(thunder);
	}
}
*///?} elif >=1.21.2 {
/*@Mixin(net.minecraft.client.renderer.FogRenderer.class)
public abstract class WorldLookFogColorMixin {
	@ModifyExpressionValue(method = "computeFogColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getTimeOfDay(F)F"))
	private static float stellar$time(float time) {
		return Modules.WORLD_LOOK.timeOfDay(time);
	}

	@ModifyExpressionValue(method = "computeFogColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getSunAngle(F)F"))
	private static float stellar$angle(float angle) {
		return Modules.WORLD_LOOK.sunAngle(angle);
	}

	@ModifyExpressionValue(method = "computeFogColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
	private static float stellar$rain(float rain) {
		return Modules.WORLD_LOOK.rain(rain);
	}

	@ModifyExpressionValue(method = "computeFogColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getThunderLevel(F)F"))
	private static float stellar$thunder(float thunder) {
		return Modules.WORLD_LOOK.thunder(thunder);
	}
}
*///?} else {
/*@Mixin(net.minecraft.client.renderer.FogRenderer.class)
public abstract class WorldLookFogColorMixin {
	@ModifyExpressionValue(method = "setupColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getTimeOfDay(F)F"))
	private static float stellar$time(float time) {
		return Modules.WORLD_LOOK.timeOfDay(time);
	}

	@ModifyExpressionValue(method = "setupColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getSunAngle(F)F"))
	private static float stellar$angle(float angle) {
		return Modules.WORLD_LOOK.sunAngle(angle);
	}

	@ModifyExpressionValue(method = "setupColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
	private static float stellar$rain(float rain) {
		return Modules.WORLD_LOOK.rain(rain);
	}

	@ModifyExpressionValue(method = "setupColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getThunderLevel(F)F"))
	private static float stellar$thunder(float thunder) {
		return Modules.WORLD_LOOK.thunder(thunder);
	}
}
*///?}
