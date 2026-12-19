//? if >=1.21.5 || =1.21.2 {
package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Hurt Camera: the damage tilt strength, and the roll when you die. Purely visual. */
@Mixin(GameRenderer.class)
public abstract class HurtCameraMixin {
	//? if =1.21.2 {
	/*// 1.21.2 reads the option itself (the only OptionInstance.get in bobHurt).
	@ModifyExpressionValue(method = "bobHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
	private Object stellar$hurtTilt(Object vanilla) {
		return Modules.HURT_CAMERA.tilt((Double) vanilla);
	}
	*///?} else {
	@ModifyExpressionValue(method = "bobHurt", at = @At(value = "FIELD",
		target = "Lnet/minecraft/client/renderer/state/OptionsRenderState;damageTiltStrength:D"))
	private double stellar$hurtTilt(double vanilla) {
		return Modules.HURT_CAMERA.tilt(vanilla);
	}
	//?}

	/** The first rotation in bobHurt is the death roll. */
	@ModifyArg(method = "bobHurt", at = @At(value = "INVOKE",
		//? if >=26.3 {
		target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V", ordinal = 0), index = 1)
		//?} else
		/*target = "Lcom/mojang/math/Axis;rotationDegrees(F)Lorg/joml/Quaternionf;", ordinal = 0), index = 0)*/
	private float stellar$deathRoll(float degrees) {
		return Modules.HURT_CAMERA.deathRoll(degrees);
	}
}
//?} else {
/*package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// 1.21.4: bobHurt reads the option directly and rotates with mulPose(Axis.rotationDegrees).
@Mixin(GameRenderer.class)
public abstract class HurtCameraMixin {
	@ModifyExpressionValue(method = "bobHurt", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
	private Object stellar$hurtTilt(Object vanilla) {
		return Modules.HURT_CAMERA.tilt(((Number) vanilla).doubleValue());
	}

	@ModifyArg(method = "bobHurt", at = @At(value = "INVOKE",
		target = "Lcom/mojang/math/Axis;rotationDegrees(F)Lorg/joml/Quaternionf;", ordinal = 0), index = 0)
	private float stellar$deathRoll(float degrees) {
		return Modules.HURT_CAMERA.deathRoll(degrees);
	}
}
*///?}
