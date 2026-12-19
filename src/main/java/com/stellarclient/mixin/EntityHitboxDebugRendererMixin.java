package com.stellarclient.mixin;

// Not on 1.21.2 (its Minecraft classes are newer): see docs/port/1.21.2.md.
//? if !=1.21.2 {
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
//?}
