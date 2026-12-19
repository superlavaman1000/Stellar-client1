package com.stellarclient.mixin;

import com.stellarclient.gui.title.MenuTransitions;
import com.stellarclient.social.Notifications;
import com.stellarclient.ui.UiScale;
import com.stellarclient.ui.core.UiScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Minecraft's own menus outside a world (Singleplayer, Multiplayer, Options...) show Stellar's End backdrop
 * instead of the panorama, so leaving the title screen keeps the same moving background. Vanilla still
 * blurs and dims it afterwards. Minecraft's own title screen keeps its panorama.
 */
@Mixin(Screen.class)
public abstract class ScreenBackdropMixin {
	//? if <1.21.2 {
	/*@Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
	private void stellar$backdrop121(net.minecraft.client.gui.GuiGraphics raw, float partialTick, CallbackInfo ci) {
		stellar$backdrop(GuiGraphicsExtractor.of(raw), partialTick, ci);
	}

	// After the screen has drawn and before vanilla's deferred tooltip: toasts, a toolkit screen's top layer, then
	// the tooltips Stellar asked for this frame.
	@Inject(method = "renderWithTooltip", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/Screen;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", shift = At.Shift.AFTER))
	private void stellar$toastsUnderTooltips121(net.minecraft.client.gui.GuiGraphics raw, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		stellar$toastsUnderTooltips(GuiGraphicsExtractor.of(raw), mouseX, mouseY, partialTick, ci);
		GuiGraphicsExtractor.flushDeferred(raw);
	}

	@Inject(method = "renderWithTooltip", at = @At("HEAD"))
	private void stellar$uiScale121(net.minecraft.client.gui.GuiGraphics raw, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		stellar$uiScale(GuiGraphicsExtractor.of(raw), mouseX, mouseY, partialTick, ci);
	}
	*///?}

	//? if !=1.21.4 {
	//? if =1.21.2
	/*@Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)*/
	//? if >1.21.2
	@Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
	//?} else {
	/*@Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
	*///?}
	//? if >=26.4 {
	/*private void stellar$backdrop(GuiGraphicsExtractor g, CallbackInfo ci) {
	*///?} else
	private void stellar$backdrop(GuiGraphicsExtractor g, float partialTick, CallbackInfo ci) {
		if (MenuTransitions.drawVanillaBackdrop((Screen) (Object) this, g)) ci.cancel();
	}

	/**
	 * Stellar's in-game toasts go above the open screen but under tooltips: first the toasts, then a toolkit
	 * screen's own tooltip, then vanilla's deferred item tooltips.
	 */
	//? if >=1.21.2 {
	//? if =1.21.2 {
	/*// 1.21.2: after the screen's render(), before the deferred tooltip.
	@Inject(method = "renderWithTooltip", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
		target = "Lnet/minecraft/client/gui/screens/Screen;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
	*///?}
	//? if !=1.21.4 {
	//? if !=1.21.2
	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At(value = "INVOKE",
		//? if >=26.4 {
		/*target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements()V"))
		*///?} else if >=1.21.6 {
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements(IIF)V"))
		//?} else if !=1.21.2 {
		/*// before 1.21.6: right after the screen has drawn, before its deferred tooltip
		shift = At.Shift.AFTER, target = "Lnet/minecraft/client/gui/screens/Screen;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
		*///?}
	//?} else {
	/*@Inject(method = "renderWithTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;render(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", shift = At.Shift.AFTER))
	*///?}
	//?}
	//? if >=26.4 {
	/*private void stellar$toastsUnderTooltips(GuiGraphicsExtractor g, CallbackInfo ci) {
		int mouseX = g.mouseX(), mouseY = g.mouseY();
	*///?} else
	private void stellar$toastsUnderTooltips(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		Screen self = (Screen) (Object) this;
		// The screen itself is done: back to Minecraft's own scale and the dark scheme for the toasts...
		float f = UiScale.factorFor(self);
		UiScale.pop(g);
		UiScale.suspend();
		com.stellarclient.ui.UiTheme.use(false);
		try {
			Notifications.renderOverScreen(self, g, Math.round(mouseX * f), Math.round(mouseY * f));
		} finally {
			UiScale.resume();
		}
		// ...then the screen's own tooltip, in the screen's space again.
		if (self instanceof UiScreen ui) {
			com.stellarclient.ui.UiTheme.use(ui.themeAware());
			UiScale.push(g, self);
			ui.extractTopLayer(g);
			UiScale.pop(g);
			com.stellarclient.ui.UiTheme.use(false);
		}
	}

	/** "Stellar menu size": a toolkit screen draws (and is laid out) at its own scale, see {@link UiScale}. */
	//? if !=1.21.4 {
	//? if =1.21.2
	/*@Inject(method = "renderWithTooltip", at = @At("HEAD"))*/
	//? if >1.21.2
	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("HEAD"))
	//?} else {
	/*@Inject(method = "renderWithTooltip", at = @At("HEAD"))
	*///?}
	//? if >=26.4 {
	/*private void stellar$uiScale(GuiGraphicsExtractor g, CallbackInfo ci) {
	*///?} else
	private void stellar$uiScale(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		UiScale.push(g, (Screen) (Object) this);
		//? if =1.21.4 {
		/*if ((Object) this instanceof com.stellarclient.compat.CompatScreen s) s.extractBackground(g, mouseX, mouseY, partialTick);
		*///?}
	}
}
