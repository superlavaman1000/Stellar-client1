package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
public abstract class CameraMixin {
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

	/** The hand's field of view follows the zoom too, like Zoomify. */
	@ModifyReturnValue(method = "calculateHudFov", at = @At("RETURN"))
	private float stellar$zoomHand(float fov, float partialTicks) {
		double zoom = Modules.ZOOM.current();
		if (zoom <= 1.0001 || !Modules.ZOOM.zoomHand.get()) return fov;
		return (float) (fov / zoom);
	}
}
