package com.stellarclient.mixin;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/^* Hurt Camera: the damage tilt strength, and the roll when you die. Purely visual. ^/
@Mixin(GameRenderer.class)
public abstract class HurtCameraMixin {
	//? if >=26.1 {
	@ModifyExpressionValue(method = "bobHurt", at = @At(value = "FIELD",
		target = "Lnet/minecraft/client/renderer/state/OptionsRenderState;damageTiltStrength:D"))
	private double stellar$hurtTilt(double vanilla) {
	//?} else {
	/^@ModifyExpressionValue(method = "bobHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
	private Object stellar$hurtTilt(Object option) {
		double vanilla = (Double) option;
	^///?}
		return Modules.HURT_CAMERA.tilt(vanilla);
	}

	/^* The first rotation in bobHurt is the death roll. ^/
	@ModifyArg(method = "bobHurt", at = @At(value = "INVOKE",
		//? if >=26.3 {
		target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V", ordinal = 0), index = 1)
		//?} else
		/^target = "Lcom/mojang/math/Axis;rotationDegrees(F)Lorg/joml/Quaternionf;", ordinal = 0), index = 0)^/
	private float stellar$deathRoll(float degrees) {
		return Modules.HURT_CAMERA.deathRoll(degrees);
	}
}
*///?} else {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Hurt Camera: the damage tilt strength, and the roll when you die. Purely visual. */
@Mixin(GameRenderer.class)
public abstract class HurtCameraMixin {
	//? if !=1.21.4 {
	//? if =1.21.2 {
	/*// 1.21.2 reads the option itself (the only OptionInstance.get in bobHurt).
	@ModifyExpressionValue(method = "bobHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
	private Object stellar$hurtTilt(Object vanilla) {
		return Modules.HURT_CAMERA.tilt((Double) vanilla);
	}
	*///?} elif <1.21.2 {
	/*@ModifyExpressionValue(method = "bobHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
	private Object stellar$hurtTilt(Object vanilla) {
		return Modules.HURT_CAMERA.tilt((Double) vanilla);
	}

	// The first rotation in bobHurt is the death roll.
	@ModifyArg(method = "bobHurt", at = @At(value = "INVOKE", target = "Lcom/mojang/math/Axis;rotationDegrees(F)Lorg/joml/Quaternionf;", ordinal = 0))
	private float stellar$deathRoll(float degrees) {
		return Modules.HURT_CAMERA.deathRoll(degrees);
	}

	// 1.21 works out the field of view here (26.3: Camera.calculateFov and calculateHudFov, see CameraMixin).
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private double stellar$zoom(double fov, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) boolean world) {
		if (!world) {
			double zoom = Modules.ZOOM.current();
			return zoom <= 1.0001 || !Modules.ZOOM.zoomHand.get() ? fov : fov / zoom;
		}
		float custom = Modules.CAMERA.customFov();
		if (custom > 0) {
			int base = net.minecraft.client.Minecraft.getInstance().options.fov().get();
			if (base > 0) fov = fov * custom / base;
		}
		double zoom = Modules.ZOOM.frameZoom();
		return zoom <= 1.0001 ? fov : fov / zoom;
	}
	*///?} elif >=26.1 {
	@ModifyExpressionValue(method = "bobHurt", at = @At(value = "FIELD",
		target = "Lnet/minecraft/client/renderer/state/OptionsRenderState;damageTiltStrength:D"))
	private double stellar$hurtTilt(double vanilla) {
		return Modules.HURT_CAMERA.tilt(vanilla);
	}
	//?} else {
	/*// 1.21.11 (before 26.1): bobHurt reads the option itself: options.damageTiltStrength().get(), its only get() call.
	@ModifyExpressionValue(method = "bobHurt", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
	private Object stellar$hurtTilt(Object vanilla) {
		return Modules.HURT_CAMERA.tilt((Double) vanilla);
	}
	*///?}

	//?} else {
	/*@ModifyExpressionValue(method = "bobHurt", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
	private Object stellar$hurtTilt(Object vanilla) {
		return Modules.HURT_CAMERA.tilt(((Number) vanilla).doubleValue());
	}
	*///?}
	//? if >=1.21.2 {
	/** The first rotation in bobHurt is the death roll. */
	@ModifyArg(method = "bobHurt", at = @At(value = "INVOKE",
		//? if >=26.3 {
		target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V", ordinal = 0), index = 1)
		//?} else
		/*target = "Lcom/mojang/math/Axis;rotationDegrees(F)Lorg/joml/Quaternionf;", ordinal = 0), index = 0)*/
	private float stellar$deathRoll(float degrees) {
		return Modules.HURT_CAMERA.deathRoll(degrees);
	}
	//?}
}
//?}
