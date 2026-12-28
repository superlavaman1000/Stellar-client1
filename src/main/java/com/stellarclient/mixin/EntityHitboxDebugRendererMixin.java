package com.stellarclient.mixin;

// Not on 1.21.2 (its Minecraft classes are newer): see docs/port/1.21.2.md. Not on 1.21.9 and 1.21.10 either
// (no debug gizmos there; HitboxesLegacyMixin does this). Both leave it out (stellar.mixins.exclude).
//? if =1.21.5 || =1.21.6 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HitboxesRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Hitboxes: vanilla's F3+B boxes step aside while Stellar draws its own. 1.21.5 to 1.21.8 draw them in EntityRenderDispatcher.
@Mixin(EntityRenderDispatcher.class)
public class EntityHitboxDebugRendererMixin {
	@Inject(method = "renderHitboxes", at = @At("HEAD"), cancellable = true)
	private void stellar$ownHitboxes(PoseStack poseStack, EntityRenderState state, HitboxesRenderState hitboxes, MultiBufferSource buffers, CallbackInfo ci) {
		if (Modules.HITBOXES.enabled) ci.cancel();
	}
}
*///?} else if !=1.21.2 && !=1.21.9 {
import com.stellarclient.module.Modules;
//? if !=1.21.4 {
import net.minecraft.client.renderer.culling.Frustum;
//? if >=1.21.2 {
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.util.debug.DebugValueAccess;
//?}
//?} else {
/*import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//? if !=1.21.4 {
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hitboxes: vanilla's F3+B boxes step aside while Stellar draws its own, so there's never two sets. */
//? if <1.21.2 {
/*@Mixin(net.minecraft.client.renderer.entity.EntityRenderDispatcher.class)
*///?} else
@Mixin(EntityHitboxDebugRenderer.class)
//?} else {
/*import org.spongepowered.asm.mixin.injection.Redirect;
@Mixin(EntityRenderDispatcher.class)
*///?}
public class EntityHitboxDebugRendererMixin {
	//? if <1.21.2 {
	/*@Inject(method = "renderHitbox", at = @At("HEAD"), cancellable = true)
	private static void stellar$ownHitboxes(com.mojang.blaze3d.vertex.PoseStack poseStack, com.mojang.blaze3d.vertex.VertexConsumer buffer,
		net.minecraft.world.entity.Entity entity, float partialTick, float r, float g, float b, CallbackInfo ci) {
		if (Modules.HITBOXES.enabled) ci.cancel();
	}
	*///?} else {
	//? if !=1.21.4 {
	@Inject(method = "emitGizmos", at = @At("HEAD"), cancellable = true)
	private void stellar$ownHitboxes(double camX, double camY, double camZ, DebugValueAccess debugValues, Frustum frustum, float partialTicks, CallbackInfo ci) {
		if (Modules.HITBOXES.enabled) ci.cancel();
	//?} else {
	/*@Redirect(method = "render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;renderHitBoxes:Z"))
	private boolean stellar$ownHitboxes(EntityRenderDispatcher dispatcher) {
		return dispatcher.shouldRenderHitBoxes() && !Modules.HITBOXES.enabled;
	*///?}
	}
	//?}
}
//?}
