package com.stellarclient.mixin;

//? if >=1.21.11 {
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.util.debug.DebugValueAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hitboxes: vanilla's F3+B boxes step aside while Stellar draws its own, so there's never two sets. */
@Mixin(EntityHitboxDebugRenderer.class)
public class EntityHitboxDebugRendererMixin {
	@Inject(method = "emitGizmos", at = @At("HEAD"), cancellable = true)
	private void stellar$ownHitboxes(double camX, double camY, double camZ, DebugValueAccess debugValues, Frustum frustum, float partialTicks, CallbackInfo ci) {
		if (Modules.HITBOXES.enabled) ci.cancel();
	}
}
//?} else {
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

// Hitboxes: vanilla's F3+B boxes step aside while Stellar draws its own. 1.21.5 draws them in EntityRenderDispatcher.
@Mixin(EntityRenderDispatcher.class)
public class EntityHitboxDebugRendererMixin {
	@Inject(method = "renderHitboxes", at = @At("HEAD"), cancellable = true)
	private void stellar$ownHitboxes(PoseStack poseStack, EntityRenderState state, HitboxesRenderState hitboxes, MultiBufferSource buffers, CallbackInfo ci) {
		if (Modules.HITBOXES.enabled) ci.cancel();
	}
}
*///?}
