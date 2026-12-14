package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
public abstract class CameraMixin {
	/** Zoom divides the field of view. */
	@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
	private float stellar$zoom(float fov, float partialTicks) {
		float custom = Modules.CAMERA.customFov();
		if (custom > 0) {
			int base = net.minecraft.client.Minecraft.getInstance().options.fov().get();
			if (base > 0) fov = fov * custom / base;
		}
		double zoom = Modules.ZOOM.amount(partialTicks);
		return zoom <= 1.0001 ? fov : (float) (fov / zoom);
	}
}
