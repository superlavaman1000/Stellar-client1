package com.stellarclient.mixin;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stellarclient.module.Modules;
import com.stellarclient.visual.ItemViewModule;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class FirstPersonHandsMixin {
	// Item View: offset, rotate and scale the held item after vanilla positions it.
	@Inject(method = "applyItemArmTransform", at = @At("TAIL"))
	private void stellar$itemView(PoseStack poseStack, HumanoidArm arm, float inverseArmHeight, CallbackInfo ci) {
		ItemViewModule view = Modules.ITEM_VIEW;
		// Lower Shield.
		float lower = Modules.LOWER_SHIELD.offset();
		if (lower > 0 && view.drawing.is(net.minecraft.world.item.Items.SHIELD)) poseStack.translate(0, -lower, 0);
		// PvP Optimizer: a smaller held totem, shrunk towards the bottom corner so it stays out of the way.
		float totem = Modules.PVP_OPTIMIZER.heldTotemScale(view.drawing);
		if (totem < 0.999f) {
			poseStack.translate(0, -0.12f * (1 - totem), 0);
			poseStack.scale(totem, totem, totem);
		}
		if (!view.enabled) return;
		int side = arm == HumanoidArm.RIGHT ? 1 : -1;
		boolean shield = view.drawingShield();
		// A shield adds its own offset, set separately for the main hand and the offhand.
		poseStack.translate(side * (view.x.get().floatValue() + (shield ? view.shieldX() : 0)),
			view.y.get().floatValue() + (shield ? view.shieldY() : 0), view.z.get().floatValue() + (shield ? view.shieldZ() : 0));
		com.stellarclient.compat.Poses.rotateDegrees(poseStack, Axis.XP, view.rotX.get().floatValue());
		com.stellarclient.compat.Poses.rotateDegrees(poseStack, Axis.YP, side * view.rotY.get().floatValue());
		com.stellarclient.compat.Poses.rotateDegrees(poseStack, Axis.ZP, side * view.rotZ.get().floatValue());
		float s = view.size.get().floatValue();
		poseStack.scale(s, s, s);
		if (shield) {
			float scale = view.shieldScale();
			poseStack.scale(scale, scale, scale);
		}
	}

	@Inject(method = "renderArmWithItem", at = @At("HEAD"))
	private void stellar$drawing(net.minecraft.client.player.AbstractClientPlayer player, float partialTicks, float xRot,
		net.minecraft.world.InteractionHand hand, float attack, net.minecraft.world.item.ItemStack itemStack, float inverseArmHeight,
		PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light, CallbackInfo ci) {
		Modules.ITEM_VIEW.drawing = itemStack;
		Modules.ITEM_VIEW.drawingHand = hand;
		com.stellarclient.pvp.PvpOptimizerModule.beginHand(itemStack);
		com.stellarclient.cosmetics.shield.ShieldSkins.beginHand(itemStack);
	}

	@Inject(method = "renderArmWithItem", at = @At("TAIL"))
	private void stellar$drawn(net.minecraft.client.player.AbstractClientPlayer player, float partialTicks, float xRot,
		net.minecraft.world.InteractionHand hand, float attack, net.minecraft.world.item.ItemStack itemStack, float inverseArmHeight,
		PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light, CallbackInfo ci) {
		com.stellarclient.pvp.PvpOptimizerModule.endHand();
		com.stellarclient.cosmetics.shield.ShieldSkins.endHand();
	}
}
*///?} else {
//? if =1.21.5 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stellarclient.module.Modules;
import com.stellarclient.visual.ItemViewModule;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.5: first-person hands are drawn by ItemInHandRenderer (renderArmWithItem); same changes as 26.3.
@Mixin(ItemInHandRenderer.class)
public abstract class FirstPersonHandsMixin {
	// Item View: offset, rotate and scale the held item after vanilla positions it.
	@Inject(method = "applyItemArmTransform", at = @At("TAIL"))
	private void stellar$itemView(PoseStack poseStack, HumanoidArm arm, float inverseArmHeight, CallbackInfo ci) {
		ItemViewModule view = Modules.ITEM_VIEW;
		// Lower Shield.
		float lower = Modules.LOWER_SHIELD.offset();
		if (lower > 0 && view.drawing.is(net.minecraft.world.item.Items.SHIELD)) poseStack.translate(0, -lower, 0);
		// PvP Optimizer: a smaller held totem, shrunk towards the bottom corner so it stays out of the way.
		float totem = Modules.PVP_OPTIMIZER.heldTotemScale(view.drawing);
		if (totem < 0.999f) {
			poseStack.translate(0, -0.12f * (1 - totem), 0);
			poseStack.scale(totem, totem, totem);
		}
		if (!view.enabled) return;
		int side = arm == HumanoidArm.RIGHT ? 1 : -1;
		boolean shield = view.drawingShield();
		// A shield adds its own offset, set separately for the main hand and the offhand.
		poseStack.translate(side * (view.x.get().floatValue() + (shield ? view.shieldX() : 0)),
			view.y.get().floatValue() + (shield ? view.shieldY() : 0), view.z.get().floatValue() + (shield ? view.shieldZ() : 0));
		poseStack.mulPose(Axis.XP.rotationDegrees(view.rotX.get().floatValue()));
		poseStack.mulPose(Axis.YP.rotationDegrees(side * view.rotY.get().floatValue()));
		poseStack.mulPose(Axis.ZP.rotationDegrees(side * view.rotZ.get().floatValue()));
		float s = view.size.get().floatValue();
		poseStack.scale(s, s, s);
		if (shield) {
			float scale = view.shieldScale();
			poseStack.scale(scale, scale, scale);
		}
	}

	@Inject(method = "renderArmWithItem", at = @At("HEAD"))
	private void stellar$drawing(AbstractClientPlayer player, float partialTicks, float xRot, InteractionHand hand, float attack, ItemStack itemStack,
		float inverseArmHeight, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		Modules.ITEM_VIEW.drawing = itemStack;
		Modules.ITEM_VIEW.drawingHand = hand;
		com.stellarclient.pvp.PvpOptimizerModule.beginHand(itemStack);
		com.stellarclient.cosmetics.shield.ShieldSkins.beginHand(itemStack);
	}

	@Inject(method = "renderArmWithItem", at = @At("TAIL"))
	private void stellar$drawn(AbstractClientPlayer player, float partialTicks, float xRot, InteractionHand hand, float attack, ItemStack itemStack,
		float inverseArmHeight, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		com.stellarclient.pvp.PvpOptimizerModule.endHand();
		com.stellarclient.cosmetics.shield.ShieldSkins.endHand();
	}
}
*///?} else if >=1.21.2 {
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stellarclient.module.Modules;
import com.stellarclient.visual.ItemViewModule;
//? if >=26.3 {
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
//?} else
/*import net.minecraft.client.renderer.ItemInHandRenderer;*/
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=26.3 {
@Mixin(FirstPersonHandsAndItemsRenderer.class)
//?} else
/*@Mixin(ItemInHandRenderer.class)*/
public abstract class FirstPersonHandsMixin {
	/** Item View: offset, rotate and scale the held item after vanilla positions it. */
	@Inject(method = "applyItemArmTransform", at = @At("TAIL"))
	private void stellar$itemView(PoseStack poseStack, HumanoidArm arm, float inverseArmHeight, CallbackInfo ci) {
		ItemViewModule view = Modules.ITEM_VIEW;
		// Lower Shield.
		float lower = Modules.LOWER_SHIELD.offset();
		if (lower > 0 && view.drawing.is(net.minecraft.world.item.Items.SHIELD)) poseStack.translate(0, -lower, 0);
		// PvP Optimizer: a smaller held totem, shrunk towards the bottom corner so it stays out of the way.
		float totem = Modules.PVP_OPTIMIZER.heldTotemScale(view.drawing);
		if (totem < 0.999f) {
			poseStack.translate(0, -0.12f * (1 - totem), 0);
			poseStack.scale(totem, totem, totem);
		}
		if (!view.enabled) return;
		int side = arm == HumanoidArm.RIGHT ? 1 : -1;
		boolean shield = view.drawingShield();
		// A shield adds its own offset, set separately for the main hand and the offhand.
		poseStack.translate(side * (view.x.get().floatValue() + (shield ? view.shieldX() : 0)),
			view.y.get().floatValue() + (shield ? view.shieldY() : 0), view.z.get().floatValue() + (shield ? view.shieldZ() : 0));
		//? if !=1.21.4 {
		com.stellarclient.compat.Poses.rotateDegrees(poseStack, Axis.XP, view.rotX.get().floatValue());
		com.stellarclient.compat.Poses.rotateDegrees(poseStack, Axis.YP, side * view.rotY.get().floatValue());
		com.stellarclient.compat.Poses.rotateDegrees(poseStack, Axis.ZP, side * view.rotZ.get().floatValue());
		//?} else {
		/*poseStack.mulPose(Axis.XP.rotationDegrees(view.rotX.get().floatValue()));
		poseStack.mulPose(Axis.YP.rotationDegrees(side * view.rotY.get().floatValue()));
		poseStack.mulPose(Axis.ZP.rotationDegrees(side * view.rotZ.get().floatValue()));
		*///?}
		float s = view.size.get().floatValue();
		poseStack.scale(s, s, s);
		if (shield) {
			float scale = view.shieldScale();
			poseStack.scale(scale, scale, scale);
		}
	}

	//? if =1.21.2 {
	/*@Inject(method = "renderArmWithItem", at = @At("HEAD"))
	private void stellar$drawing(net.minecraft.client.player.AbstractClientPlayer player, float partialTicks, float xRot,
		net.minecraft.world.InteractionHand hand, float attack, net.minecraft.world.item.ItemStack itemStack, float inverseArmHeight,
		PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light, CallbackInfo ci) {
	*///?} else {
	// 26.1 and older (1.21.11 too) call it renderArmWithItem.
	//? if >=26.2 {
	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	//?} else
	/*@Inject(method = "renderArmWithItem", at = @At("HEAD"))*/
	//? if >=26.3 {
	private void stellar$drawing(net.minecraft.client.renderer.state.level.PlayerRenderState playerState,
		net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot,
	//?} else
	/*private void stellar$drawing(net.minecraft.client.player.AbstractClientPlayer player, float partialTicks, float xRot,*/
		net.minecraft.world.InteractionHand hand, float attack, net.minecraft.world.item.ItemStack itemStack, float inverseArmHeight,
		//? if !=1.21.4 {
		PoseStack poseStack, net.minecraft.client.renderer.SubmitNodeCollector collector, int light, CallbackInfo ci) {
		//?} else {
		/*PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light, CallbackInfo ci) {
		*///?}
	//?}
		Modules.ITEM_VIEW.drawing = itemStack;
		Modules.ITEM_VIEW.drawingHand = hand;
		com.stellarclient.pvp.PvpOptimizerModule.beginHand(itemStack);
		com.stellarclient.cosmetics.shield.ShieldSkins.beginHand(itemStack);
	}

	//? if =1.21.2 {
	/*@Inject(method = "renderArmWithItem", at = @At("TAIL"))
	private void stellar$drawn(net.minecraft.client.player.AbstractClientPlayer player, float partialTicks, float xRot,
		net.minecraft.world.InteractionHand hand, float attack, net.minecraft.world.item.ItemStack itemStack, float inverseArmHeight,
		PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light, CallbackInfo ci) {
	*///?} else {
	// 26.1 and older (1.21.11 too) call it renderArmWithItem.
	//? if >=26.2 {
	@Inject(method = "submitArmWithItem", at = @At("TAIL"))
	//?} else
	/*@Inject(method = "renderArmWithItem", at = @At("TAIL"))*/
	//? if >=26.3 {
	private void stellar$drawn(net.minecraft.client.renderer.state.level.PlayerRenderState playerState,
		net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot,
	//?} else
	/*private void stellar$drawn(net.minecraft.client.player.AbstractClientPlayer player, float partialTicks, float xRot,*/
		net.minecraft.world.InteractionHand hand, float attack, net.minecraft.world.item.ItemStack itemStack, float inverseArmHeight,
		//? if !=1.21.4 {
		PoseStack poseStack, net.minecraft.client.renderer.SubmitNodeCollector collector, int light, CallbackInfo ci) {
		//?} else {
		/*PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light, CallbackInfo ci) {
		*///?}
	//?}
		com.stellarclient.pvp.PvpOptimizerModule.endHand();
		com.stellarclient.cosmetics.shield.ShieldSkins.endHand();
	}
}
//?}
//?}
