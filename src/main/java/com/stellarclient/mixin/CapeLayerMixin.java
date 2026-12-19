package com.stellarclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.cosmetics.ClothCape;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Flowing capes: the stiff vanilla cape steps aside when {@link ClothCape} draws the cape instead. */
@Mixin(CapeLayer.class)
public class CapeLayerMixin {
	//? if >=1.21.5 {
	@Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V",
		at = @At("HEAD"), cancellable = true)
	private void stellar$clothCape(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot,
		CallbackInfo ci) {
	//?} else {
	/*@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/PlayerRenderState;FF)V",
		at = @At("HEAD"), cancellable = true)
	private void stellar$clothCape(PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light, AvatarRenderState state, float yRot,
		float xRot, CallbackInfo ci) {
	*///?}
		if (ClothCape.handles(state)) ci.cancel();
	}
}
