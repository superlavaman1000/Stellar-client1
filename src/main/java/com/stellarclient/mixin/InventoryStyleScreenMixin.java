package com.stellarclient.mixin;

//? if =1.21.5 {
/*import com.stellarclient.inventory.InventoryStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Before 1.21.6 the background is drawn from inside Screen.render (a container screen's render calls it there).
@Mixin(Screen.class)
public abstract class InventoryStyleScreenMixin {
	@Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/Screen;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
	private void stellar$beginBackground(GuiGraphics g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		InventoryStyle.beginBackground((Screen) (Object) this);
	}

	@Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
		target = "Lnet/minecraft/client/gui/screens/Screen;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
	private void stellar$endBackground(GuiGraphics g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		InventoryStyle.endBackground();
	}

	@Inject(method = "renderTransparentBackground", at = @At("HEAD"), cancellable = true)
	private void stellar$dim(GuiGraphics g, CallbackInfo ci) {
		if (InventoryStyle.drawDim((Screen) (Object) this, g)) ci.cancel();
	}
}
*///?} else if >=1.21.2 {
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
	//? if =1.21.2 {
	/*@Inject(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/Screen;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
	*///?}
	//? if !=1.21.4 {
	//? if !=1.21.2
	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At(value = "INVOKE",
		//? if >=26.4 {
		/*target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
		*///?}
		//? if !=1.21.2 <26.4
		target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
	//?} else {
	/*@Inject(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/Screen;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
	*///?}
	//? if >=26.4 {
	/*private void stellar$beginBackground(GuiGraphicsExtractor g, CallbackInfo ci) {
	*///?} else
	private void stellar$beginBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		InventoryStyle.beginBackground((Screen) (Object) this);
	}

	//? if =1.21.2 {
	/*@Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
		target = "Lnet/minecraft/client/gui/screens/Screen;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
	*///?}
	//? if !=1.21.4 {
	//? if !=1.21.2
	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
		//? if >=26.4 {
		/*target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
		*///?}
		//? if !=1.21.2 <26.4
		target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
	//?} else {
	/*@Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
		target = "Lnet/minecraft/client/gui/screens/Screen;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
	*///?}
	//? if >=26.4 {
	/*private void stellar$endBackground(GuiGraphicsExtractor g, CallbackInfo ci) {
	*///?} else
	private void stellar$endBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		InventoryStyle.endBackground();
	}

	//? if !=1.21.4 {
	//? if =1.21.2
	/*@Inject(method = "renderTransparentBackground", at = @At("HEAD"), cancellable = true)*/
	//? if !=1.21.2
	@Inject(method = "extractTransparentBackground", at = @At("HEAD"), cancellable = true)
	//?} else {
	/*@Inject(method = "renderTransparentBackground", at = @At("HEAD"), cancellable = true)
	*///?}
	private void stellar$dim(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (InventoryStyle.drawDim((Screen) (Object) this, g)) ci.cancel();
	}
}
//?}
