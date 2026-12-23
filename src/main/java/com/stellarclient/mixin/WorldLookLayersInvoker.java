package com.stellarclient.mixin;

import org.spongepowered.asm.mixin.Mixin;

/** Time and Weather on 1.21.11 to 26.2, where the biome layers can only be added together with the time and weather ones. Empty elsewhere. */
//? if >=1.21.11 && <26.3 {
/*@Mixin(net.minecraft.world.attribute.EnvironmentAttributeSystem.class)
public interface WorldLookLayersInvoker {
	@org.spongepowered.asm.mixin.gen.Invoker("addBiomeLayer")
	static void stellar$addBiomeLayer(net.minecraft.world.attribute.EnvironmentAttributeSystem.Builder builder,
		net.minecraft.core.HolderLookup<net.minecraft.world.level.biome.Biome> biomes, net.minecraft.world.level.biome.BiomeManager manager) {
		throw new AssertionError();
	}
}
*///?} else {
@Mixin(net.minecraft.client.multiplayer.ClientLevel.class)
public abstract class WorldLookLayersInvoker {
}
//?}
