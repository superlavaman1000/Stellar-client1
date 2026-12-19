//? if >=1.21.5 {
package com.stellarclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.GameRenderer;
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
	private void stellar$roll(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
		float roll = Modules.CAMERA.rollDegrees();
		if (roll != 0) com.stellarclient.compat.Poses.rotateDegrees(poseStack, Axis.ZP, roll);
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void stellar$frame(CallbackInfo ci) {
		com.stellarclient.hud.StellarHud.frame();
	}

	@ModifyArg(method = "render", at = @At(value = "INVOKE",
		//? if >=26.3 {
		target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJFILnet/minecraft/world/phys/Vec3;Z)V"),
		//?} else
		/*target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJLnet/minecraft/client/DeltaTracker;ILnet/minecraft/world/phys/Vec3;Z)V"),*/
		index = 5, require = 0)
	private int stellar$menuBlur(int radius) {
		if (com.stellarclient.ui.core.UiScreen.isOpen() && com.stellarclient.ui.Tokens.menuBlur()) return com.stellarclient.ui.UiTheme.blurRadius(radius);
		return radius;
	}
}
//?} else {
/*package com.stellarclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.4: bobHurt(PoseStack, float); the menu blur radius is the "Radius" uniform set in processBlurEffect.
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "bobHurt", at = @At("TAIL"))
	private void stellar$roll(PoseStack poseStack, float partialTick, CallbackInfo ci) {
		float roll = Modules.CAMERA.rollDegrees();
		if (roll != 0) poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void stellar$frame(CallbackInfo ci) {
		com.stellarclient.hud.StellarHud.frame();
	}

	@ModifyArg(method = "processBlurEffect", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/PostChain;setUniform(Ljava/lang/String;F)V"), index = 1, require = 0)
	private float stellar$menuBlur(float radius) {
		if (com.stellarclient.ui.core.UiScreen.isOpen() && com.stellarclient.ui.Tokens.menuBlur()) return com.stellarclient.ui.UiTheme.blurRadius((int) radius);
		return radius;
	}

	// 1.21.4 works out the field of view here (Camera.calculateFov/calculateHudFov from 1.21.5 on, see CameraMixin):
	// custom FOV and zoom for the world, the zoom for the hand (useFovSetting false). CameraFov keeps the world's.
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private float stellar$fov(float fov, net.minecraft.client.Camera camera, float partialTick, boolean useFovSetting) {
		if (!useFovSetting) {
			double zoom = Modules.ZOOM.current();
			return zoom <= 1.0001 || !Modules.ZOOM.zoomHand.get() ? fov : (float) (fov / zoom);
		}
		float custom = Modules.CAMERA.customFov();
		if (custom > 0) {
			int base = net.minecraft.client.Minecraft.getInstance().options.fov().get();
			if (base > 0) fov = fov * custom / base;
		}
		double zoom = Modules.ZOOM.frameZoom();
		if (zoom > 1.0001) fov = (float) (fov / zoom);
		com.stellarclient.compat.CameraFov.last = fov;
		return fov;
	}

	// Totem pop size (ScreenEffectRenderer draws it from 1.21.5 on).
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphics;drawSpecial(Ljava/util/function/Consumer;)V"))
	private void stellar$totemSize(net.minecraft.client.gui.GuiGraphics graphics, java.util.function.Consumer<net.minecraft.client.renderer.MultiBufferSource> draw,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		float s = Modules.PVP_OPTIMIZER.totemScale();
		if (s <= 0) return;
		if (s < 0.999f) graphics.pose().scale(s, s, s);
		original.call(graphics, draw);
	}
}
*///?}
