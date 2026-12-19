package com.stellarclient.mixin;

import com.stellarclient.inventory.InventoryStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Inventory Style: marks the background pass of a container screen and replaces the dim behind it. */
@Mixin(Screen.class)
public abstract class InventoryStyleScreenMixin {
	//? if <1.21.5 {
	/*// 1.21.4: Screen.render draws the background first (renderBackground), then the widgets.
	@Inject(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/Screen;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
	private void stellar$beginBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		InventoryStyle.beginBackground((Screen) (Object) this);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
		target = "Lnet/minecraft/client/gui/screens/Screen;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
	private void stellar$endBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		InventoryStyle.endBackground();
	}

	@Inject(method = "renderTransparentBackground", at = @At("HEAD"), cancellable = true)
	private void stellar$dim(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (InventoryStyle.drawDim((Screen) (Object) this, g)) ci.cancel();
	}
	*///?} else {
	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At(value = "INVOKE",
		//? if >=26.4 {
		/*target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
		*///?} else
		target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
	//? if >=26.4 {
	/*private void stellar$beginBackground(GuiGraphicsExtractor g, CallbackInfo ci) {
	*///?} else
	private void stellar$beginBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		InventoryStyle.beginBackground((Screen) (Object) this);
	}

	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
		//? if >=26.4 {
		/*target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
		*///?} else
		target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
	//? if >=26.4 {
	/*private void stellar$endBackground(GuiGraphicsExtractor g, CallbackInfo ci) {
	*///?} else
	private void stellar$endBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		InventoryStyle.endBackground();
	}

	@Inject(method = "extractTransparentBackground", at = @At("HEAD"), cancellable = true)
	private void stellar$dim(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (InventoryStyle.drawDim((Screen) (Object) this, g)) ci.cancel();
	}
	//?}
}
