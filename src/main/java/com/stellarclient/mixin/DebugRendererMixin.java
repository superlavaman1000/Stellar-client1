//? if >=1.21.5 {
package com.stellarclient.mixin;

import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hitboxes: Stellar's boxes are drawn with the debug gizmos, whether or not F3+B is on. */
@Mixin(DebugRenderer.class)
public class DebugRendererMixin {
	@Inject(method = "emitGizmos", at = @At("TAIL"))
	private void stellar$hitboxes(Frustum frustum, double camX, double camY, double camZ, float partialTicks, CallbackInfo ci) {
		if (Modules.HITBOXES.enabled) Modules.HITBOXES.emit(Minecraft.getInstance(), frustum, camX, camY, camZ);
	}
}
//?} else if !=1.21.2 {
/*package com.stellarclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.4: no gizmos; Stellar's boxes are drawn at the end of the debug renderer.
@Mixin(DebugRenderer.class)
public class DebugRendererMixin {
	@Inject(method = "render", at = @At("TAIL"))
	private void stellar$hitboxes(PoseStack poseStack, Frustum frustum, MultiBufferSource.BufferSource buffers, double camX, double camY, double camZ, CallbackInfo ci) {
		if (Modules.HITBOXES.enabled) Modules.HITBOXES.render(Minecraft.getInstance(), poseStack, buffers, frustum, camX, camY, camZ);
	}
}
*///?}
