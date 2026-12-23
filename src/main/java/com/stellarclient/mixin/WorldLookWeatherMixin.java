package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stellarclient.module.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Time and Weather: how much rain or snow falls, and (before 26.2) its splashes. */
//? if >=1.21.2 {
@Mixin(net.minecraft.client.renderer.WeatherEffectRenderer.class)
public abstract class WorldLookWeatherMixin {
	//? if >=26.2 {
	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
	//?} elif >=1.21.9 {
	/*// (the name split in two so the build's pre-26.1 rename of the GUI's methods leaves it alone)
	@ModifyExpressionValue(method = "extract" + "RenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getRainLevel(F)F"))
	*///?} elif >=1.21.4 {
	/*@ModifyExpressionValue(method = "render(Lnet/minecraft/world/level/Level;Lnet/minecraft/client/renderer/MultiBufferSource;IFLnet/minecraft/world/phys/Vec3;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getRainLevel(F)F"))
	*///?} else {
	/*@ModifyExpressionValue(method = "render(Lnet/minecraft/world/level/Level;Lnet/minecraft/client/renderer/LightTexture;IFLnet/minecraft/world/phys/Vec3;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getRainLevel(F)F"))
	*///?}
	private float stellar$rain(float rain) {
		return Modules.WORLD_LOOK.rain(rain);
	}

	//? if <26.2 {
	/*@ModifyExpressionValue(method = "tickRainParticles", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
	private float stellar$splashes(float rain) {
		return Modules.WORLD_LOOK.rain(rain);
	}

	@ModifyExpressionValue(method = "getPrecipitationAt", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private net.minecraft.world.level.biome.Biome.Precipitation stellar$precipitation(net.minecraft.world.level.biome.Biome.Precipitation biome) {
		return Modules.WORLD_LOOK.precipitation(biome);
	}
	*///?}
}
//?} else {
/*@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
public abstract class WorldLookWeatherMixin {
	@ModifyExpressionValue(method = {"renderSnowAndRain", "tickRain"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
	private float stellar$rain(float rain) {
		return Modules.WORLD_LOOK.rain(rain);
	}

	@ModifyExpressionValue(method = {"renderSnowAndRain", "tickRain"}, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private net.minecraft.world.level.biome.Biome.Precipitation stellar$precipitation(net.minecraft.world.level.biome.Biome.Precipitation biome) {
		return Modules.WORLD_LOOK.precipitation(biome);
	}

	// Dry biomes are skipped before their precipitation is asked for there.
	@ModifyExpressionValue(method = "renderSnowAndRain", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;hasPrecipitation()Z"))
	private boolean stellar$dryBiomes(boolean wet) {
		return wet || Modules.WORLD_LOOK.precipitation(net.minecraft.world.level.biome.Biome.Precipitation.NONE) != net.minecraft.world.level.biome.Biome.Precipitation.NONE;
	}
}
*///?}
