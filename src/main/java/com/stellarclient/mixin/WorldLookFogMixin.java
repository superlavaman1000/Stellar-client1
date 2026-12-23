package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stellarclient.module.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Time and Weather: rain and thunder in the fog (its thickness, and from 1.21.11 its colour). Empty before 1.21.9: see WorldLookFogColorMixin. */
//? if >=1.21.9 {
@Mixin(net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment.class)
public abstract class WorldLookFogMixin {
	//? if >=1.21.11 {
	@ModifyExpressionValue(method = {"getBaseColor", "updateRainFogState"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
	//?} else
	/*@ModifyExpressionValue(method = "setupFog", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))*/
	private float stellar$rain(float rain) {
		return Modules.WORLD_LOOK.rain(rain);
	}

	//? if >=1.21.11 {
	@ModifyExpressionValue(method = "getBaseColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getThunderLevel(F)F"))
	private float stellar$thunder(float thunder) {
		return Modules.WORLD_LOOK.thunder(thunder);
	}
	//?}
}
//?} else {
/*@Mixin(net.minecraft.client.multiplayer.ClientLevel.class)
public abstract class WorldLookFogMixin {
}
*///?}
