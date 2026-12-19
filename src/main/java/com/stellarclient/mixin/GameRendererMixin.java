package com.stellarclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.GameRenderer;
//? if >=26.1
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
	@Inject(method = "bobHurt", at = @At("TAIL"))
	//? if >=26.1 {
	private void stellar$roll(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
		float roll = Modules.CAMERA.rollDegrees();
		if (roll != 0) com.stellarclient.compat.Poses.rotateDegrees(poseStack, Axis.ZP, roll);
	//?} else {
	/*private void stellar$roll(PoseStack poseStack, float partialTick, CallbackInfo ci) {
		float roll = Modules.CAMERA.rollDegrees();
		if (roll != 0) poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
	*///?}
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void stellar$frame(CallbackInfo ci) {
		com.stellarclient.hud.StellarHud.frame();
	}

	@ModifyArg(method = "render", at = @At(value = "INVOKE",
		//? if >=26.3 {
		target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJFILnet/minecraft/world/phys/Vec3;Z)V"),
		//?} elif >=26.1 {
		/*target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJLnet/minecraft/client/DeltaTracker;ILnet/minecraft/world/phys/Vec3;Z)V"),
		*///?} elif >=1.21.11 {
		/*target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJLnet/minecraft/client/DeltaTracker;ILnet/minecraft/client/Camera;Z)V"),
		*///?} else
		/*target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJLnet/minecraft/client/DeltaTracker;I)V"),*/
		index = 5, require = 0)
	private int stellar$menuBlur(int radius) {
		if (com.stellarclient.ui.core.UiScreen.isOpen() && com.stellarclient.ui.Tokens.menuBlur()) return com.stellarclient.ui.UiTheme.blurRadius(radius);
		return radius;
	}

	//? if <26.1 {
	/*/^* Zoom advances once per frame (26.1+: CameraMixin.calculateFov, which runs once a frame). ^/
	@Inject(method = "renderLevel", at = @At("HEAD"))
	private void stellar$advanceZoom(net.minecraft.client.DeltaTracker deltaTracker, CallbackInfo ci) {
		Modules.ZOOM.frameZoom();
	}

	/^*
	 * Before 26.1 getFov gave both fields of view: the world's (useFovSetting) gets the custom FOV and the zoom,
	 * the hand's follows the zoom when "zoom hand" is on (26.1+: CameraMixin.calculateFov and calculateHudFov).
	 ^/
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private float stellar$zoom(float fov, net.minecraft.client.Camera camera, float partialTicks, boolean useFovSetting) {
		double zoom = Modules.ZOOM.current();
		if (!useFovSetting) {
			if (zoom <= 1.0001 || !Modules.ZOOM.zoomHand.get()) return fov;
			return (float) (fov / zoom);
		}
		float custom = Modules.CAMERA.customFov();
		if (custom > 0) {
			int base = net.minecraft.client.Minecraft.getInstance().options.fov().get();
			if (base > 0) fov = fov * custom / base;
		}
		return zoom <= 1.0001 ? fov : (float) (fov / zoom);
	}
	*///?}
}
