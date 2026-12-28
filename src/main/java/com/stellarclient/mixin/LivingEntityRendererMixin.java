package com.stellarclient.mixin;

//? if !=1.21.5 {
import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.cosmetics.CosmeticsLayer;
//? if =1.21.4 || =1.21.6 {
/*import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
*///?}
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
//? if !=1.21.4 && !=1.21.6 {
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
//?}
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
//? if >1.21.2 {
//? if !=1.21.4 && !=1.21.6 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
//?} else {
/*import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.world.entity.LivingEntity;
*///?}
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cosmetics: remembers where a player is being drawn before the model is turned and posed, so pets that
 * follow on their own (see PetFollowers) can be drawn at their own place in the world.
 */
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
	//? if =1.21.2 {
	/*@Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At("HEAD"))
	private void stellar$petOrigin(LivingEntityRenderState state, PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (state instanceof AvatarRenderState) CosmeticsLayer.origin(state, poseStack);
	}

	// Badges: your own nametag in third person (AvatarRendererMixin on newer versions, where the player renderer has its own).
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("RETURN"))
	private boolean stellar$ownName(boolean shown, net.minecraft.world.entity.LivingEntity entity, double distanceSq) {
		if (shown) return true;
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		return entity == mc.player && com.stellarclient.module.Modules.BADGES.enabled && com.stellarclient.module.Modules.BADGES.ownNametag.get()
			&& !mc.options.getCameraType().isFirstPerson() && !mc.gui.hud.isHidden() && !entity.isInvisible() && !entity.isVehicle();
	}
	*///?} elif <1.21.2 {
	/*@Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At("HEAD"))
	private void stellar$petOrigin(net.minecraft.world.entity.LivingEntity entity, float yaw, float partialTick, PoseStack poseStack,
		net.minecraft.client.renderer.MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (entity instanceof net.minecraft.client.player.AbstractClientPlayer player) CosmeticsLayer.origin(AvatarRenderState.of(player, partialTick), poseStack);
	}

	// Badges: your own nametag in third person, so you can see your badge (vanilla never shows it).
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("RETURN"))
	private boolean stellar$ownName(boolean shown, net.minecraft.world.entity.LivingEntity entity) {
		if (shown) return true;
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		return entity == mc.player && com.stellarclient.module.Modules.BADGES.enabled && com.stellarclient.module.Modules.BADGES.ownNametag.get()
			&& !mc.options.getCameraType().isFirstPerson() && !mc.options.hideGui && !entity.isInvisible() && !entity.isVehicle()
			&& net.minecraft.client.Minecraft.renderNames();
	}
	*///?} else {
	//? if !=1.21.4 && !=1.21.6 {
	@Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
	//?} else {
	/*@Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
	*///?}
		at = @At("HEAD"))
	//? if !=1.21.4 && !=1.21.6 {
	private void stellar$petOrigin(LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
		if (state instanceof AvatarRenderState) CosmeticsLayer.origin(state, poseStack);
	//?} else {
	/*private void stellar$petOrigin(LivingEntityRenderState state, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (state instanceof PlayerRenderState) CosmeticsLayer.origin(state, poseStack);
	}
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("RETURN"))
	private boolean stellar$ownName(boolean shown, LivingEntity entity, double distanceSq) {
		if (shown) return true;
		Minecraft mc = Minecraft.getInstance();
		return entity == mc.player && Modules.BADGES.enabled && Modules.BADGES.ownNametag.get()
			&& !mc.options.getCameraType().isFirstPerson() && !mc.options.hideGui && !entity.isInvisible() && !entity.isVehicle();
	*///?}
	}
	//?}
	//? if =1.21.4 || =1.21.6 {

	/*// The armor layer needs to know whose armor it draws (cosmetic trims, EquipmentLayerRendererMixin).
	@Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At("HEAD"))
	private void stellar$wearer(LivingEntityRenderState state, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		com.stellarclient.compat.ArmorWearer.id = state instanceof PlayerRenderState p ? p.id : com.stellarclient.compat.ArmorWearer.NOBODY;
	}

	@Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At("TAIL"))
	private void stellar$wearerDone(LivingEntityRenderState state, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		com.stellarclient.compat.ArmorWearer.id = com.stellarclient.compat.ArmorWearer.NOBODY;
	}
	*///?}
}
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.cosmetics.CosmeticsLayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.5: LivingEntityRenderer.render draws straight into the buffers.
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
	@Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At("HEAD"))
	private void stellar$petOrigin(LivingEntityRenderState state, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (state instanceof PlayerRenderState) CosmeticsLayer.origin(state, poseStack);
		// the armor layer below needs to know whose armor it draws (cosmetic trims)
		com.stellarclient.compat.ArmorWearer.id = state instanceof PlayerRenderState p ? p.id : com.stellarclient.compat.ArmorWearer.NOBODY;
	}

	@Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At("TAIL"))
	private void stellar$wearerDone(LivingEntityRenderState state, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		com.stellarclient.compat.ArmorWearer.id = com.stellarclient.compat.ArmorWearer.NOBODY;
	}

	// Badges: your own nametag in third person, so you can see your badge (vanilla never shows it). Said here, so vanilla
	// also works out where the tag goes (without that nothing is drawn).
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("RETURN"))
	private boolean stellar$ownName(boolean shown, net.minecraft.world.entity.LivingEntity entity, double distanceSq) {
		if (shown) return true;
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		return entity == mc.player && com.stellarclient.module.Modules.BADGES.enabled && com.stellarclient.module.Modules.BADGES.ownNametag.get()
			&& !mc.options.getCameraType().isFirstPerson() && !mc.options.hideGui && !entity.isInvisible() && !entity.isVehicle();
	}
}
*///?}
