package com.stellarclient.mixin;

//? if >=1.21.9 || <=1.21.2 || =1.21.4 {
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
	//? if <1.21.2 {
	/*@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V",
		at = @At("HEAD"), cancellable = true)
	private void stellar$clothCape(PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light,
		net.minecraft.client.player.AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTick, float age, float yRot, float xRot,
		CallbackInfo ci) {
		if (ClothCape.handles(AvatarRenderState.of(player, partialTick))) ci.cancel();
	}

	// The Stellar cape (set on the player's render state) instead of the account's.
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;getSkin()Lnet/minecraft/client/resources/PlayerSkin;"))
	private net.minecraft.client.resources.PlayerSkin stellar$stellarCape(net.minecraft.client.player.AbstractClientPlayer player,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<net.minecraft.client.resources.PlayerSkin> original) {
		AvatarRenderState state = AvatarRenderState.current(player);
		return state != null && state.skin != null ? state.skin : original.call(player);
	}
	*///?} else {
	//? if =1.21.2 {
	/*@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V",
		at = @At("HEAD"), cancellable = true)
	private void stellar$clothCape(PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light, AvatarRenderState state,
		float yRot, float xRot, CallbackInfo ci) {
	*///?} else {
	//? if !=1.21.4 && !=1.21.6 {
	@Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V",
	//?} else {
	/*@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/PlayerRenderState;FF)V",
	*///?}
		at = @At("HEAD"), cancellable = true)
	//? if !=1.21.4 && !=1.21.6 {
	private void stellar$clothCape(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot,
		CallbackInfo ci) {
	//?} else {
	/*private void stellar$clothCape(PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light, AvatarRenderState state, float yRot,
		float xRot, CallbackInfo ci) {
	*///?}
	//?}
		if (ClothCape.handles(state)) ci.cancel();
	}
	//?}
}
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.cosmetics.ClothCape;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Before 1.21.9 the cape layer draws straight into the buffers (render instead of submit).
@Mixin(CapeLayer.class)
public class CapeLayerMixin {
	@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/PlayerRenderState;FF)V",
		at = @At("HEAD"), cancellable = true)
	private void stellar$clothCape(PoseStack poseStack, MultiBufferSource buffers, int light, PlayerRenderState state, float yRot, float xRot,
		CallbackInfo ci) {
		if (ClothCape.handles(state)) ci.cancel();
	}
}
*///?}
