package com.stellarclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stellarclient.module.Modules;
import com.stellarclient.visual.ItemViewModule;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {
	/** Item View: offset, rotate and scale the held item after vanilla positions it. */
	@Inject(method = "applyItemArmTransform", at = @At("TAIL"))
	private void stellar$itemView(PoseStack poseStack, HumanoidArm arm, float inverseArmHeight, CallbackInfo ci) {
		ItemViewModule view = Modules.ITEM_VIEW;
		// PvP Optimizer: a lower shield.
		float lower = Modules.PVP_OPTIMIZER.shieldOffset();
		if (lower > 0 && view.drawing.is(net.minecraft.world.item.Items.SHIELD)) poseStack.translate(0, -lower, 0);
		// PvP Optimizer: a smaller held totem, shrunk towards the bottom corner so it stays out of the way.
		float totem = Modules.PVP_OPTIMIZER.heldTotemScale(view.drawing);
		if (totem < 0.999f) {
			poseStack.translate(0, -0.12f * (1 - totem), 0);
			poseStack.scale(totem, totem, totem);
		}
		if (!view.enabled) return;
		int side = arm == HumanoidArm.RIGHT ? 1 : -1;
		poseStack.translate(side * view.x.get().floatValue(), view.y.get().floatValue(), view.z.get().floatValue());
		poseStack.rotateDegrees(Axis.XP, view.rotX.get().floatValue());
		poseStack.rotateDegrees(Axis.YP, side * view.rotY.get().floatValue());
		poseStack.rotateDegrees(Axis.ZP, side * view.rotZ.get().floatValue());
		float s = view.size.get().floatValue();
		poseStack.scale(s, s, s);
		if (view.drawing.is(net.minecraft.world.item.Items.SHIELD)) {
			float shield = view.shieldSize.get().floatValue();
			poseStack.scale(shield, shield, shield);
		}
	}

	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	private void stellar$drawing(net.minecraft.client.renderer.state.level.PlayerRenderState playerState,
		net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot,
		net.minecraft.world.InteractionHand hand, float attack, net.minecraft.world.item.ItemStack itemStack, float inverseArmHeight,
		PoseStack poseStack, net.minecraft.client.renderer.SubmitNodeCollector collector, int light, CallbackInfo ci) {
		Modules.ITEM_VIEW.drawing = itemStack;
		com.stellarclient.pvp.PvpOptimizerModule.beginHand(itemStack);
		com.stellarclient.cosmetics.shield.ShieldSkins.beginHand(itemStack);
	}

	@Inject(method = "submitArmWithItem", at = @At("TAIL"))
	private void stellar$drawn(net.minecraft.client.renderer.state.level.PlayerRenderState playerState,
		net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot,
		net.minecraft.world.InteractionHand hand, float attack, net.minecraft.world.item.ItemStack itemStack, float inverseArmHeight,
		PoseStack poseStack, net.minecraft.client.renderer.SubmitNodeCollector collector, int light, CallbackInfo ci) {
		com.stellarclient.pvp.PvpOptimizerModule.endHand();
		com.stellarclient.cosmetics.shield.ShieldSkins.endHand();
	}
}
