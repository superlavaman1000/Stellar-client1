package com.stellarclient.mixin;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
public abstract class CameraMixin {
	/^* Custom FOV, then zoom divides the field of view. Runs once per frame. (Before 26.1: GameRendererMixin.) ^/

	/^* Freelook: the camera takes its own direction instead of the player's. ^/
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "setup", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
	private float stellar$freelookYaw(net.minecraft.world.entity.Entity entity, float a,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<Float> original) {
		return Modules.FREELOOK.active() ? Modules.FREELOOK.yaw() : original.call(entity, a);
	}

	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "setup", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
	private float stellar$freelookPitch(net.minecraft.world.entity.Entity entity, float a,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<Float> original) {
		return Modules.FREELOOK.active() ? Modules.FREELOOK.pitch() : original.call(entity, a);
	}

	/^* The hand's field of view follows the zoom too, like Zoomify. ^/
}
*///?} else {
//? if !=1.21.5 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
public abstract class CameraMixin {
	// Before 26.1 GameRenderer.getFov worked out both fields of view: GameRendererMixin zooms them there
	// (HurtCameraMixin on 1.21). Freelook below hooks setup on every 1.21 version.
	//? if >=26.1 {
	/** Custom FOV, then zoom divides the field of view. Runs once per frame. */
	@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
	private float stellar$zoom(float fov, float partialTicks) {
		float custom = Modules.CAMERA.customFov();
		if (custom > 0) {
			int base = net.minecraft.client.Minecraft.getInstance().options.fov().get();
			if (base > 0) fov = fov * custom / base;
		}
		double zoom = Modules.ZOOM.frameZoom();
		return zoom <= 1.0001 ? fov : (float) (fov / zoom);
	}
	//?}
//? if !=1.21.4 {

	/** Freelook: the camera takes its own direction instead of the player's. */
	//? if >=26.1 {
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE",
	//?} else
	/*@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "setup", at = @At(value = "INVOKE",*/
		target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
//?} else {
	/*@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
*///?}
	private float stellar$freelookYaw(net.minecraft.world.entity.Entity entity, float a,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<Float> original) {
		return Modules.FREELOOK.active() ? Modules.FREELOOK.yaw() : original.call(entity, a);
	}

	//? if !=1.21.4 {
	//? if >=26.1 {
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE",
	//?} else
	/*@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "setup", at = @At(value = "INVOKE",*/
		target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
	//?} else {
	/*@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
	*///?}
	private float stellar$freelookPitch(net.minecraft.world.entity.Entity entity, float a,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<Float> original) {
		return Modules.FREELOOK.active() ? Modules.FREELOOK.pitch() : original.call(entity, a);
	}

	//? if >=26.1 {
	/** The hand's field of view follows the zoom too, like Zoomify. */
	@ModifyReturnValue(method = "calculateHudFov", at = @At("RETURN"))
	private float stellar$zoomHand(float fov, float partialTicks) {
		double zoom = Modules.ZOOM.current();
		if (zoom <= 1.0001 || !Modules.ZOOM.zoomHand.get()) return fov;
		return (float) (fov / zoom);
	}
	//?}
}
//?} else {
/*import com.stellarclient.module.Modules;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Before 26.1 the camera turns to the entity in setup and the field of view is GameRenderer.getFov
// (mixin.compat.GameRendererZoomMixin has the custom FOV and zoom there).
@Mixin(Camera.class)
public abstract class CameraMixin {
	// Freelook: the camera takes its own direction instead of the player's.
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "setup", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
	private float stellar$freelookYaw(net.minecraft.world.entity.Entity entity, float a,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<Float> original) {
		return Modules.FREELOOK.active() ? Modules.FREELOOK.yaw() : original.call(entity, a);
	}

	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "setup", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
	private float stellar$freelookPitch(net.minecraft.world.entity.Entity entity, float a,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<Float> original) {
		return Modules.FREELOOK.active() ? Modules.FREELOOK.pitch() : original.call(entity, a);
	}
}
*///?}
//?}
