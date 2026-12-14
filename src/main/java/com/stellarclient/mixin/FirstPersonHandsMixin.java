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
		if (!view.enabled) return;
		int side = arm == HumanoidArm.RIGHT ? 1 : -1;
		poseStack.translate(side * view.x.get().floatValue(), view.y.get().floatValue(), view.z.get().floatValue());
		poseStack.rotateDegrees(Axis.XP, view.rotX.get().floatValue());
		poseStack.rotateDegrees(Axis.YP, side * view.rotY.get().floatValue());
		poseStack.rotateDegrees(Axis.ZP, side * view.rotZ.get().floatValue());
		float s = view.size.get().floatValue();
		poseStack.scale(s, s, s);
	}
}
