package com.stellarclient.mixin.dojo;

import com.stellarclient.practice.hub.HubTerrain;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While the Combat Hub is being built (HubBuilder), its chunks get the hub's blocks at the terrain step instead
 * of the flat world's layers. Every other world, and every other chunk, generates as usual.
 * The method is ChunkStatusTasks.buildTerrain from 26.3 and generateNoise before (26.1, 26.2 and 1.21.x; same parameters).
 */
@Mixin(ChunkStatusTasks.class)
abstract class HubTerrainHook {
	//? if <26.3 {
	/*@Inject(method = "generateNoise", at = @At("HEAD"), cancellable = true)
	*///?} else {
	@Inject(method = "buildTerrain", at = @At("HEAD"), cancellable = true)
	//?}
	private static void stellar$hubTerrain(WorldGenContext context, ChunkStep step, StaticCache2D<GenerationChunkHolder> chunks, ChunkAccess chunk,
		CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cir) {
		if (HubTerrain.fill(context.level(), chunk)) cir.setReturnValue(CompletableFuture.completedFuture(chunk));
	}
}
