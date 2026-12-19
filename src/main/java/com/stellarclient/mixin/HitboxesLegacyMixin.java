package com.stellarclient.mixin;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Hitboxes on 1.21.9 and 1.21.10 (no debug gizmos there): vanilla's F3+B boxes step aside while Stellar draws its own.
 * Empty on every other version (EntityHitboxDebugRendererMixin does this there).
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class HitboxesLegacyMixin {
	//? if >=1.21.9 && <1.21.11 {
	/*@com.llamalad7.mixinextras.injector.v2.WrapWithCondition(method = "submit", at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitHitbox(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lnet/minecraft/client/renderer/entity/state/HitboxesRenderState;)V"))
	private boolean stellar$vanillaHitbox(net.minecraft.client.renderer.SubmitNodeCollector collector, com.mojang.blaze3d.vertex.PoseStack poseStack,
		net.minecraft.client.renderer.entity.state.EntityRenderState state, net.minecraft.client.renderer.entity.state.HitboxesRenderState hitboxes) {
		return !com.stellarclient.module.Modules.HITBOXES.enabled;
	}
	*///?}
}
