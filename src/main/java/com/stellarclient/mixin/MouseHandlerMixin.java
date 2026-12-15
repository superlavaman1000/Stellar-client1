package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.stellarclient.module.Modules;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	/** While zooming, the scroll wheel zooms further instead of changing the hotbar slot. */
	@Inject(method = "onScroll", cancellable = true, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/ScrollWheelHandler;getNextScrollWheelSelection(DII)I"))
	private void stellar$zoomScroll(long handle, double xoffset, double yoffset, CallbackInfo ci, @Local(name = "wheel") int wheel) {
		if (Modules.ZOOM.onScroll(wheel)) ci.cancel();
	}

	/** Turn slower while zoomed, in proportion to the zoom, so aim stays steady at any magnification. */
	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void stellar$zoomTurn(LocalPlayer player, double x, double y, Operation<Void> original) {
		double scale = Modules.ZOOM.turnScale();
		if (Modules.FREELOOK.active()) {
			Modules.FREELOOK.turn(x * scale, y * scale); // look around; the player keeps facing ahead
			return;
		}
		original.call(player, x * scale, y * scale);
	}

	/** Optional cinematic (smoothed) camera while zoomed. */
	@ModifyExpressionValue(method = "turnPlayer", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;smoothCamera:Z"))
	private boolean stellar$zoomCinematic(boolean smooth) {
		return smooth || Modules.ZOOM.cinematicNow();
	}
}
