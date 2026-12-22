package com.stellarclient.mixin;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/^* PvP Optimizer: the flame on a burning arrow is drawn at a fraction of its size, so you can see the arrow. ^/
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
	@WrapOperation(method = "render(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;renderFlame(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lorg/joml/Quaternionf;)V"))
	private void stellar$smallArrowFlame(EntityRenderDispatcher self, PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, EntityRenderState state,
		Quaternionf rotation, Operation<Void> original) {
		float s = state instanceof ArrowRenderState ? Modules.PVP_OPTIMIZER.arrowFlameScale() : 1;
		if (s >= 0.999f) {
			original.call(self, poseStack, buffers, state, rotation);
			return;
		}
		poseStack.pushPose();
		poseStack.scale(s, s, s);
		original.call(self, poseStack, buffers, state, rotation);
		poseStack.popPose();
	}
}
*///?} else {
//? if >1.21.2 <1.21.9 && !=1.21.4 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Before 1.21.9 the flame is drawn straight away by the dispatcher's own renderFlame.
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
	@WrapOperation(method = "render(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;renderFlame(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lorg/joml/Quaternionf;)V"))
	private void stellar$smallArrowFlame(EntityRenderDispatcher dispatcher, PoseStack poseStack, MultiBufferSource buffers, EntityRenderState state,
		Quaternionf rotation, Operation<Void> original) {
		float s = state instanceof ArrowRenderState ? Modules.PVP_OPTIMIZER.arrowFlameScale() : 1;
		if (s >= 0.999f) {
			original.call(dispatcher, poseStack, buffers, state, rotation);
			return;
		}
		poseStack.pushPose();
		poseStack.scale(s, s, s);
		original.call(dispatcher, poseStack, buffers, state, rotation);
		poseStack.popPose();
	}
}
*///?} else if >=1.21.2 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.module.Modules;
//? if !=1.21.4 {
import net.minecraft.client.renderer.SubmitNodeCollector;
//?} else {
/*import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
*///?}
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
//? if =1.21.4 {
/*import net.minecraft.client.renderer.entity.EntityRenderer;
*///?}
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
//? if =1.21.4 {
/*import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.Player;
*///?}
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
//? if =1.21.4 {
/*import org.spongepowered.asm.mixin.Shadow;
*///?}
import org.spongepowered.asm.mixin.injection.At;

/** PvP Optimizer: the flame on a burning arrow is drawn at a fraction of its size, so you can see the arrow. */
@Mixin(EntityRenderDispatcher.class)
//? if !=1.21.4 {
public class EntityRenderDispatcherMixin {
	//? if =1.21.2 {
	/*@WrapOperation(method = "render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;renderFlame(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lorg/joml/Quaternionf;)V"))
	private void stellar$smallArrowFlame(EntityRenderDispatcher self, PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, EntityRenderState state,
		Quaternionf rotation, Operation<Void> original) {
		float s = state instanceof ArrowRenderState ? Modules.PVP_OPTIMIZER.arrowFlameScale() : 1;
		if (s >= 0.999f) {
			original.call(self, poseStack, buffers, state, rotation);
			return;
		}
		poseStack.pushPose();
		poseStack.scale(s, s, s);
		original.call(self, poseStack, buffers, state, rotation);
		poseStack.popPose();
	}
	*///?} else {
	@WrapOperation(method = "submit", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitFlame(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lorg/joml/Quaternionf;)V"))
	private void stellar$smallArrowFlame(SubmitNodeCollector collector, PoseStack poseStack, EntityRenderState state, Quaternionf rotation, Operation<Void> original) {
		float s = state instanceof ArrowRenderState ? Modules.PVP_OPTIMIZER.arrowFlameScale() : 1;
		if (s >= 0.999f) {
			original.call(collector, poseStack, state, rotation);
			return;
		}
		poseStack.pushPose();
		poseStack.scale(s, s, s);
		original.call(collector, poseStack, state, rotation);
		poseStack.popPose();
	}
	//?}
//?} else {
/*public class EntityRenderDispatcherMixin implements com.stellarclient.compat.PlayerRenderers {
	@Shadow
	private Map<PlayerSkin.Model, EntityRenderer<? extends Player, ?>> playerRenderers;
	@Override
	public EntityRenderer<?, ?> stellar$playerRenderer(PlayerSkin.Model model) {
		EntityRenderer<?, ?> renderer = playerRenderers.get(model);
		return renderer != null ? renderer : playerRenderers.get(PlayerSkin.Model.WIDE);
	}
	@WrapOperation(method = "render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V",
		at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;renderFlame(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lorg/joml/Quaternionf;)V"))
	private void stellar$smallArrowFlame(EntityRenderDispatcher self, PoseStack poseStack, MultiBufferSource buffers, EntityRenderState state, Quaternionf rotation,
		Operation<Void> original) {
		float s = state instanceof ArrowRenderState ? Modules.PVP_OPTIMIZER.arrowFlameScale() : 1;
		if (s >= 0.999f) {
			original.call(self, poseStack, buffers, state, rotation);
			return;
		}
		poseStack.pushPose();
		poseStack.scale(s, s, s);
		original.call(self, poseStack, buffers, state, rotation);
		poseStack.popPose();
	}
*///?}
}
//?}
//?}
