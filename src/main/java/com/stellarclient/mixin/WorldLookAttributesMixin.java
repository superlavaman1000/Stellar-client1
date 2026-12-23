package com.stellarclient.mixin;

import org.spongepowered.asm.mixin.Mixin;

/**
 * Time and Weather: the camera's values (sky, light, fog, clouds, stars, moon) come from the module's table while it is
 * on. Only the camera reads through here; clocks and the game's logic ask the world itself. Empty before 1.21.11, where
 * WorldLookLevelMixin, WorldLookSkyMixin and WorldLookFogColorMixin do this.
 */
//? if >=1.21.11 {
@Mixin(targets = "net.minecraft.world.attribute.EnvironmentAttributeProbe$ValueProbe")
public abstract class WorldLookAttributesMixin {
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "getValueFromLevel", at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/Level;environmentAttributes()Lnet/minecraft/world/attribute/EnvironmentAttributeSystem;"))
	private net.minecraft.world.attribute.EnvironmentAttributeSystem stellar$worldLook(net.minecraft.world.level.Level level,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<net.minecraft.world.attribute.EnvironmentAttributeSystem> original,
		@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) net.minecraft.world.attribute.EnvironmentAttribute<?> attribute) {
		return com.stellarclient.module.Modules.WORLD_LOOK.attributes(level, attribute, original.call(level));
	}
}
//?} else {
/*@Mixin(net.minecraft.client.multiplayer.ClientLevel.class)
public abstract class WorldLookAttributesMixin {
}
*///?}
