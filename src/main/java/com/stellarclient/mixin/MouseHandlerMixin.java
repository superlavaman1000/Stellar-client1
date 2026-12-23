package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.Window;
import com.stellarclient.module.Modules;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	/** While zooming, the scroll wheel zooms further instead of changing the hotbar slot. */
	//? if <1.21.2 {
	/*@Inject(method = "onScroll", cancellable = true, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/player/Inventory;swapPaint(D)V"))
	private void stellar$zoomScroll(long handle, double xoffset, double yoffset, CallbackInfo ci, @Local(ordinal = 2) int wheel) {
	*///?} else {
	@Inject(method = "onScroll", cancellable = true, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/ScrollWheelHandler;getNextScrollWheelSelection(DII)I"))
	// 1.21.x jars have no local variable names: the scroll amount is the method's first int local.
	//? if >=26.1 {
	private void stellar$zoomScroll(long handle, double xoffset, double yoffset, CallbackInfo ci, @Local(name = "wheel") int wheel) {
	//?} else
	/*private void stellar$zoomScroll(long handle, double xoffset, double yoffset, CallbackInfo ci, @Local(ordinal = 0) int wheel) {*/
	//?}
		if (Modules.ZOOM.onScroll(wheel)) ci.cancel();
	}

	/** Hotbar: the wheel off, reversed or stopped at the ends. Zoom took its scrolling before this (above). */
	//? if <1.21.2 {
	/*@WrapOperation(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;swapPaint(D)V"))
	private void stellar$hotbarScroll(net.minecraft.world.entity.player.Inventory inventory, double wheel, Operation<Void> original) {
		original.call(inventory, Modules.HOTBAR.wheel(wheel, inventory.selected, net.minecraft.world.entity.player.Inventory.getSelectionSize()));
	}
	*///?} else {
	@WrapOperation(method = "onScroll", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/ScrollWheelHandler;getNextScrollWheelSelection(DII)I"))
	private int stellar$hotbarScroll(double wheel, int selected, int size, Operation<Integer> original) {
		return original.call(Modules.HOTBAR.wheel(wheel, selected, size), selected, size);
	}
	//?}

	/**
	 * Scrollable Tooltips: the screen gets the wheel first, so bundles, the creative list and other lists scroll as
	 * always; what it leaves moves a tooltip too tall for the screen. With Ctrl held the tooltip comes first.
	 */
	@WrapOperation(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseScrolled(DDDD)Z"))
	private boolean stellar$tooltipScroll(net.minecraft.client.gui.screens.Screen screen, double x, double y, double scrollX, double scrollY,
		Operation<Boolean> original) {
		boolean tall = Modules.SCROLLABLE_TOOLTIPS.showing();
		boolean first = tall && net.minecraft.client.Minecraft.getInstance().hasControlDown();
		if (!first && original.call(screen, x, y, scrollX, scrollY)) return true;
		if (tall) Modules.SCROLLABLE_TOOLTIPS.scroll(scrollY);
		return tall;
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

	/**
	 * "Stellar menu size": a toolkit screen at its own scale gets the mouse (positions and drag distances) in
	 * its own space, so every screen keeps working in plain GUI pixels. See {@code UiScale}.
	 */
	// 1.21.2 and older have no getScaledX/YPos (each caller scales inline), so menu size stays at Minecraft's scale there (UiScale).
	//? if >1.21.2 {
	//? if !=1.21.4 {
	@Inject(method = "getScaledXPos(Lcom/mojang/blaze3d/platform/Window;D)D", at = @At("RETURN"), cancellable = true)
	private static void stellar$uiScaleX(Window window, double x, CallbackInfoReturnable<Double> cir) {
		float f = com.stellarclient.ui.UiScale.factor();
		if (f != 1f) cir.setReturnValue(cir.getReturnValue() / f);
	}

	//? if >=1.21.2
	@Inject(method = "getScaledYPos(Lcom/mojang/blaze3d/platform/Window;D)D", at = @At("RETURN"), cancellable = true)
	private static void stellar$uiScaleY(Window window, double y, CallbackInfoReturnable<Double> cir) {
		float f = com.stellarclient.ui.UiScale.factor();
		if (f != 1f) cir.setReturnValue(cir.getReturnValue() / f);
	}
	//?}
	//?}

	/** Optional cinematic (smoothed) camera while zoomed. */
	@ModifyExpressionValue(method = "turnPlayer", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;smoothCamera:Z"))
	private boolean stellar$zoomCinematic(boolean smooth) {
		return smooth || Modules.ZOOM.cinematicNow();
	}
}
