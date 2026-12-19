package com.stellarclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.GameRenderer;
//? if >=1.21.2
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Camera roll when strafing, applied next to vanilla's hurt tilt so the hand moves with it; and the menu
 * blur radius while a Stellar toolkit screen is open (so "Menu blur" works even when the vanilla
 * Menu Background Blur option is 0). Also samples clicks and frame times for the HUD at the start of each frame.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	//? if <1.21.2 {
	/*@Inject(method = "bobHurt", at = @At("TAIL"))
	private void stellar$roll(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
		float roll = Modules.CAMERA.rollDegrees();
		if (roll != 0) poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
	}
	*///?} else {
	@Inject(method = "bobHurt", at = @At("TAIL"))
	private void stellar$roll(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
		float roll = Modules.CAMERA.rollDegrees();
		if (roll != 0) com.stellarclient.compat.Poses.rotateDegrees(poseStack, Axis.ZP, roll);
	}
	//?}

	@Inject(method = "render", at = @At("HEAD"))
	private void stellar$frame(CallbackInfo ci) {
		com.stellarclient.hud.StellarHud.frame();
	}

	//? if >=1.21.2 {
	@ModifyArg(method = "render", at = @At(value = "INVOKE",
		//? if >=26.3 {
		target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJFILnet/minecraft/world/phys/Vec3;Z)V"),
		//?} else
		/*target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJLnet/minecraft/client/DeltaTracker;ILnet/minecraft/world/phys/Vec3;Z)V"),*/
		index = 5, require = 0)
	//?}
	private int stellar$menuBlur(int radius) {
		if (com.stellarclient.ui.core.UiScreen.isOpen() && com.stellarclient.ui.Tokens.menuBlur()) return com.stellarclient.ui.UiTheme.blurRadius(radius);
		return radius;
	}
}
