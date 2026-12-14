package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.stellarclient.module.Modules;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	/** While zooming, the scroll wheel changes the zoom instead of the hotbar slot. */
	@Inject(method = "onScroll", cancellable = true, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/ScrollWheelHandler;getNextScrollWheelSelection(DII)I"))
	private void stellar$zoomScroll(long handle, double xoffset, double yoffset, CallbackInfo ci, @Local(name = "wheel") int wheel) {
		if (Modules.ZOOM.onScroll(wheel)) ci.cancel();
	}

	/** Lower mouse sensitivity while zoomed, so aiming stays steady. */
	@ModifyExpressionValue(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;", ordinal = 0))
	private Object stellar$zoomSensitivity(Object sensitivity) {
		double zoom = Modules.ZOOM.amount(1);
		if (zoom <= 1.0001 || !Modules.ZOOM.lowerSensitivity.get() || !(sensitivity instanceof Double s)) return sensitivity;
		// Vanilla turns sensitivity s into (0.6s + 0.2)^3; scale that cube by 1/zoom.
		double ss = (s * 0.6 + 0.2) / Math.cbrt(zoom);
		return Math.max(0.0, (ss - 0.2) / 0.6);
	}
}
