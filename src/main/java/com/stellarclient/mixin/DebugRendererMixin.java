package com.stellarclient.mixin;
//? if =1.21.4 || =1.21.6 {
/*import com.mojang.blaze3d.vertex.PoseStack;
*///?}

// Not on 1.21.2 (its Minecraft classes are newer): see docs/port/1.21.2.md.
//? if =1.21.5 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Before gizmos (1.21.11) the debug renderer draws straight into the level's buffers.
@Mixin(DebugRenderer.class)
public class DebugRendererMixin {
	@Inject(method = "render", at = @At("TAIL"))
	private void stellar$hitboxes(PoseStack poseStack, Frustum frustum, MultiBufferSource.BufferSource buffers, double camX, double camY, double camZ,
		CallbackInfo ci) {
		if (Modules.HITBOXES.enabled) Modules.HITBOXES.emit(Minecraft.getInstance(), frustum, poseStack, buffers, camX, camY, camZ);
	}
}
*///?} else if !=1.21.2 {
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
//? if =1.21.4 || =1.21.6 {
/*import net.minecraft.client.renderer.MultiBufferSource;
*///?}
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hitboxes: Stellar's boxes are drawn with the debug gizmos, whether or not F3+B is on. */
@Mixin(DebugRenderer.class)
public class DebugRendererMixin {
	//? if <1.21.2 {
	/*@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;DDD)V", at = @At("TAIL"))
	private void stellar$hitboxes(com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers,
		double camX, double camY, double camZ, CallbackInfo ci) {
		if (!Modules.HITBOXES.enabled) return;
		net.minecraft.gizmos.Gizmos.begin(poseStack, buffers, camX, camY, camZ);
		Modules.HITBOXES.emit(Minecraft.getInstance(), null, camX, camY, camZ);
		net.minecraft.gizmos.Gizmos.end();
	}
	*///?} else {
	//? if !=1.21.4 && !=1.21.6 {
	@Inject(method = "emitGizmos", at = @At("TAIL"))
	private void stellar$hitboxes(Frustum frustum, double camX, double camY, double camZ, float partialTicks, CallbackInfo ci) {
		if (Modules.HITBOXES.enabled) Modules.HITBOXES.emit(Minecraft.getInstance(), frustum, camX, camY, camZ);
	//?} else {
	/*@Inject(method = "render", at = @At("TAIL"))
	private void stellar$hitboxes(PoseStack poseStack, Frustum frustum, MultiBufferSource.BufferSource buffers, double camX, double camY, double camZ, CallbackInfo ci) {
		if (Modules.HITBOXES.enabled) Modules.HITBOXES.render(Minecraft.getInstance(), poseStack, buffers, frustum, camX, camY, camZ);
	*///?}
	}
	//?}
}
//?}
