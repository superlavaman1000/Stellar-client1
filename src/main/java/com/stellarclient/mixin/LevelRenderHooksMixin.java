package com.stellarclient.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 1.21.9 and 1.21.10: fires Stellar's stand-in world render events (compat/levelhooks), as Fabric API has none
 * there. Empty on every other version.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRenderHooksMixin {
	//? if >=1.21.9 && <1.21.11 {
	/*@org.spongepowered.asm.mixin.injection.Inject(method = "submitBlockEntities", at = @org.spongepowered.asm.mixin.injection.At("TAIL"))
	private void stellar$submits(com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.renderer.state.level.LevelRenderState state,
		net.minecraft.client.renderer.SubmitNodeStorage storage, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		com.stellarclient.compat.levelhooks.LevelHooks.submits(poseStack, storage);
	}

	@org.spongepowered.asm.mixin.injection.Inject(method = "renderBlockOutline", at = @org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable = true)
	private void stellar$outline(net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers, com.mojang.blaze3d.vertex.PoseStack poseStack,
		boolean translucent, net.minecraft.client.renderer.state.level.LevelRenderState state, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		var outline = state.blockOutlineRenderState;
		if (outline == null || outline.isTranslucent() != translucent) return;
		if (!com.stellarclient.compat.levelhooks.LevelHooks.outline(poseStack, buffers, outline)) {
			buffers.endLastBatch();
			ci.cancel();
		}
	}
	*///?}
}
