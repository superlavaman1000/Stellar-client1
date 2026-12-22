package com.stellarclient.mixin;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * Camera roll when strafing, applied next to vanilla's hurt tilt so the hand moves with it; and the menu
 * blur radius while a Stellar toolkit screen is open (so "Menu blur" works even when the vanilla
 * Menu Background Blur option is 0). Also samples clicks and frame times for the HUD at the start of each frame.
 ^/
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	// Every return: before 26.1 bobHurt returns early when the camera isn't hurt.
	@Inject(method = "bobHurt", at = @At("RETURN"))
	private void stellar$roll(PoseStack poseStack, float partialTick, CallbackInfo ci) {
		float roll = Modules.CAMERA.rollDegrees();
		if (roll != 0) com.stellarclient.compat.Poses.rotateDegrees(poseStack, Axis.ZP, roll);
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void stellar$frame(CallbackInfo ci) {
		com.stellarclient.hud.StellarHud.frame();
	}

	@ModifyArg(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJLnet/minecraft/client/DeltaTracker;I)V"),
		index = 5, require = 0)
	private int stellar$menuBlur(int radius) {
		if (com.stellarclient.ui.core.UiScreen.isOpen() && com.stellarclient.ui.Tokens.menuBlur()) return com.stellarclient.ui.UiTheme.blurRadius(radius);
		return radius;
	}
	// Zoom and custom FOV (CameraMixin on 26.x): before 26.1 Minecraft works out both fields of view in getFov, the world's
	// (useFovSetting true, once per frame) and the hand's (false).
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private float stellar$zoom(float fov, net.minecraft.client.Camera camera, float partialTicks, boolean world) {
		if (!world) {
			double zoom = Modules.ZOOM.current();
			if (zoom <= 1.0001 || !Modules.ZOOM.zoomHand.get()) return fov;
			return (float) (fov / zoom);
		}
		float custom = Modules.CAMERA.customFov();
		if (custom > 0) {
			int base = net.minecraft.client.Minecraft.getInstance().options.fov().get();
			if (base > 0) fov = fov * custom / base;
		}
		double zoom = Modules.ZOOM.frameZoom();
		return zoom <= 1.0001 ? fov : (float) (fov / zoom);
	}
}
*///?} else {
//? if >=1.21.9 || <=1.21.2 || =1.21.4 {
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
	//? if <1.21.2 {
	/*@Inject(method = "bobHurt", at = @At("TAIL"))
	private void stellar$roll(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
		float roll = Modules.CAMERA.rollDegrees();
		if (roll != 0) poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
	}
	*///?} else {
	//? if !=1.21.4 {
	//? if >=26.1 {
	@Inject(method = "bobHurt", at = @At("TAIL"))
	private void stellar$roll(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
	//?} else {
	/*// Every return: before 26.1 bobHurt returns early when the camera isn't hurt (1.21.2 and 1.21.11).
	@Inject(method = "bobHurt", at = @At("RETURN"))
	private void stellar$roll(PoseStack poseStack, float partialTick, CallbackInfo ci) {
	*///?}
	//?} else {
	/*@Inject(method = "bobHurt", at = @At("TAIL"))
	private void stellar$roll(PoseStack poseStack, float partialTick, CallbackInfo ci) {
	*///?}
		float roll = Modules.CAMERA.rollDegrees();
		//? if !=1.21.4 {
		if (roll != 0) com.stellarclient.compat.Poses.rotateDegrees(poseStack, Axis.ZP, roll);
		//?} else {
		/*if (roll != 0) poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
		*///?}
	}
	//?}

	@Inject(method = "render", at = @At("HEAD"))
	private void stellar$frame(CallbackInfo ci) {
		com.stellarclient.hud.StellarHud.frame();
	}

	//? if =1.21.2 {
	/*@org.spongepowered.asm.mixin.injection.Redirect(method = "processBlurEffect", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/Options;getMenuBackgroundBlurriness()I"))
	private int stellar$menuBlur(net.minecraft.client.Options options) {
		int radius = options.getMenuBackgroundBlurriness();
		if (com.stellarclient.ui.core.UiScreen.isOpen() && com.stellarclient.ui.Tokens.menuBlur()) return com.stellarclient.ui.UiTheme.blurRadius(radius);
		return radius;
	}

	// Shrinks or hides the totem pop animation (ScreenEffectRendererMixin on newer versions).
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphics;drawSpecial(Ljava/util/function/Consumer;)V"))
	private void stellar$totemSize(net.minecraft.client.gui.GuiGraphicsExtractor g, java.util.function.Consumer<?> draw,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original, @com.llamalad7.mixinextras.sugar.Local PoseStack poseStack) {
		float s = Modules.PVP_OPTIMIZER.totemScale();
		if (s <= 0) return;
		if (s < 0.999f) poseStack.scale(s, s, s);
		original.call(g, draw);
	}
	*///?} elif >1.21.2 {
	//? if !=1.21.4 {
	@ModifyArg(method = "render", at = @At(value = "INVOKE",
		//? if >=26.3 {
		target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJFILnet/minecraft/world/phys/Vec3;Z)V"),
		//?} else if >=26.1 {
		/*target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJLnet/minecraft/client/DeltaTracker;ILnet/minecraft/world/phys/Vec3;Z)V"),
		*///?} else if >=1.21.11 {
		/*target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJLnet/minecraft/client/DeltaTracker;ILnet/minecraft/client/Camera;Z)V"),
		*///?} else
		/*target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJLnet/minecraft/client/DeltaTracker;I)V"),*/
		index = 5, require = 0)
	private int stellar$menuBlur(int radius) {
		if (com.stellarclient.ui.core.UiScreen.isOpen() && com.stellarclient.ui.Tokens.menuBlur()) return com.stellarclient.ui.UiTheme.blurRadius(radius);
	//?} else {
	/*@ModifyArg(method = "processBlurEffect", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/PostChain;setUniform(Ljava/lang/String;F)V"), index = 1, require = 0)
	private float stellar$menuBlur(float radius) {
		if (com.stellarclient.ui.core.UiScreen.isOpen() && com.stellarclient.ui.Tokens.menuBlur()) return com.stellarclient.ui.UiTheme.blurRadius((int) radius);
	*///?}
		return radius;
	}
	//?}
//? if !=1.21.4 {

	//? if >=1.21.4 <26.1 {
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
//?} else {
	/*@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getFov", at = @At("RETURN"))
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
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphics;drawSpecial(Ljava/util/function/Consumer;)V"))
	private void stellar$totemSize(net.minecraft.client.gui.GuiGraphics graphics, java.util.function.Consumer<net.minecraft.client.renderer.MultiBufferSource> draw,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		float s = Modules.PVP_OPTIMIZER.totemScale();
		if (s <= 0) return;
		if (s < 0.999f) graphics.pose().scale(s, s, s);
		original.call(graphics, draw);
	}
*///?}
	//? if =1.21.2 {
	/*// Zoom and custom FOV (CameraMixin on 26.x): 1.21.2 works out both fields of view in getFov, the world's
	// (useFovSetting true, once per frame) and the hand's (false).
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private float stellar$zoom(float fov, net.minecraft.client.Camera camera, float partialTicks, boolean world) {
		if (!world) {
			double zoom = Modules.ZOOM.current();
			if (zoom <= 1.0001 || !Modules.ZOOM.zoomHand.get()) return fov;
			return (float) (fov / zoom);
		}
		float custom = Modules.CAMERA.customFov();
		if (custom > 0) {
			int base = net.minecraft.client.Minecraft.getInstance().options.fov().get();
			if (base > 0) fov = fov * custom / base;
		}
		double zoom = Modules.ZOOM.frameZoom();
		return zoom <= 1.0001 ? fov : (float) (fov / zoom);
	}
	*///?}
}
//?} else {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stellarclient.module.Modules;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.5: camera roll next to the hurt tilt, the HUD frame sample, and the totem pop size (GameRenderer draws the
// totem animation here; 26.3 does it in ScreenEffectRenderer). The menu blur radius has no hook: 1.21.5's blur
// reads the vanilla Menu Background Blur option directly.
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "bobHurt", at = @At("TAIL"))
	private void stellar$roll(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
		float roll = Modules.CAMERA.rollDegrees();
		if (roll != 0) poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void stellar$frame(CallbackInfo ci) {
		com.stellarclient.hud.StellarHud.frame();
	}

	// Shrinks or hides the totem pop animation.
	@WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphics;drawSpecial(Ljava/util/function/Consumer;)V"))
	private void stellar$totemSize(GuiGraphics graphics, Consumer<MultiBufferSource> draw, Operation<Void> original) {
		float s = Modules.PVP_OPTIMIZER.totemScale();
		if (s <= 0) return;
		if (s < 0.999f) graphics.pose().scale(s, s, s);
		original.call(graphics, draw);
	}
}
*///?}
//?}
