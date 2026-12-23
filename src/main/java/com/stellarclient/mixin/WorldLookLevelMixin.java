package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Time and Weather, the parts the client's world works out for drawing: rain splashes and their sound (26.2 and newer),
 * and the colours of the sky, clouds, stars and daylight (before 1.21.11). The world's own time and weather stay as they are.
 */
@Mixin(ClientLevel.class)
//? if >=1.21.11 {
public abstract class WorldLookLevelMixin implements com.stellarclient.visual.WorldLookModule.SkyFlash {
	@Shadow
	private int getSkyFlashTime() {
		throw new AssertionError();
	}

	@Override
	public int stellar$skyFlash() {
		return getSkyFlashTime();
	}

	//? if >=26.2 {
	@ModifyExpressionValue(method = "tickWeatherEffects", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
	private float stellar$splashes(float rain) {
		return Modules.WORLD_LOOK.rain(rain);
	}

	// Only asked by the splashes and the falling rain; the game's logic has Level.precipitationAt.
	@ModifyExpressionValue(method = "getPrecipitationAt", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private net.minecraft.world.level.biome.Biome.Precipitation stellar$precipitation(net.minecraft.world.level.biome.Biome.Precipitation biome) {
		return Modules.WORLD_LOOK.precipitation(biome);
	}
	//?}
}
//?} else {
/*public abstract class WorldLookLevelMixin {
	@ModifyExpressionValue(method = {"getSkyDarken(F)F", "getSkyColor", "getCloudColor", "getStarBrightness"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getTimeOfDay(F)F"))
	private float stellar$time(float time) {
		return Modules.WORLD_LOOK.timeOfDay(time);
	}

	@ModifyExpressionValue(method = {"getSkyDarken(F)F", "getSkyColor", "getCloudColor"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
	private float stellar$rain(float rain) {
		return Modules.WORLD_LOOK.rain(rain);
	}

	@ModifyExpressionValue(method = {"getSkyDarken(F)F", "getSkyColor", "getCloudColor"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getThunderLevel(F)F"))
	private float stellar$thunder(float thunder) {
		return Modules.WORLD_LOOK.thunder(thunder);
	}
}
*///?}
