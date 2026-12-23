package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Chunk Borders: the game's own border lines show while the module is on, whatever F3+G says. */
@Mixin(DebugRenderer.class)
public abstract class ChunkBordersMixin {
	// The first entry asked about is the chunk borders one, on every version.
	//? if >=26.4 {
	/*@ModifyExpressionValue(method = "refreshRendererList", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/components/debug/DebugScreenEntryList;isCurrentlyEnabled(Lnet/minecraft/resources/ResourceKey;)Z"))
	*///?} elif >=1.21.9 {
	@ModifyExpressionValue(method = "refreshRendererList", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/components/debug/DebugScreenEntryList;isCurrentlyEnabled(Lnet/minecraft/resources/Identifier;)Z"))
	//?} elif >=1.21.2 {
	/*@ModifyExpressionValue(method = "render", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.GETFIELD,
		target = "Lnet/minecraft/client/renderer/debug/DebugRenderer;renderChunkborder:Z"))
	*///?} else {
	/*@ModifyExpressionValue(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;DDD)V",
		at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.GETFIELD, target = "Lnet/minecraft/client/renderer/debug/DebugRenderer;renderChunkborder:Z"))
	*///?}
	private boolean stellar$chunkBorders(boolean vanilla) {
		return vanilla || Modules.CHUNK_BORDERS.active();
	}
}
