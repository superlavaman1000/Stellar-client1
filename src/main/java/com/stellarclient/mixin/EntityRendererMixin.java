package com.stellarclient.mixin;

import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Streamer Mode: replaces player names on nametags. Performance Tweaks: entity render distance. */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {
	//? if <1.21.2 {
	/*@org.spongepowered.asm.mixin.injection.ModifyVariable(method = "renderNameTag", at = @At("HEAD"), argsOnly = true)
	private net.minecraft.network.chat.Component stellar$streamerNames(net.minecraft.network.chat.Component name) {
		return name != null && Modules.STREAMER.rewrites() ? Modules.STREAMER.clean(name) : name;
	}
	*///?} else {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V", at = @At("TAIL"))
	private void stellar$streamerNames(Entity entity, EntityRenderState state, float partialTicks, CallbackInfo ci) {
		if (state.nameTag != null && Modules.STREAMER.rewrites()) state.nameTag = Modules.STREAMER.clean(state.nameTag);
	}
	//?}

	/** Performance Tweaks: entities past the chosen distance aren't drawn. */
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	//? if <1.21.2 {
	/*private void stellar$entityDistance(Entity entity, net.minecraft.client.renderer.culling.Frustum culler, double camX, double camY, double camZ,
		org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
	*///?} else {
	private void stellar$entityDistance(Entity entity, net.minecraft.client.renderer.culling.Frustum culler, double camX, double camY, double camZ,
		float partialTicks, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
	//?}
		if (Modules.TWEAKS.hides(entity, camX, camY, camZ) || Modules.PVP_ENGINE.hidesItem(entity, camX, camY, camZ)) cir.setReturnValue(false);
	}
}
