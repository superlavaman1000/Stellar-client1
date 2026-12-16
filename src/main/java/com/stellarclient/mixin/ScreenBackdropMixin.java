package com.stellarclient.mixin;

import com.stellarclient.gui.title.MenuTransitions;
import com.stellarclient.social.Notifications;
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
	@Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
	private void stellar$backdrop(GuiGraphicsExtractor g, float partialTick, CallbackInfo ci) {
		if (MenuTransitions.drawVanillaBackdrop((Screen) (Object) this, g)) ci.cancel();
	}

	/**
	 * Stellar's in-game toasts go above the open screen but under tooltips: first the toasts, then a toolkit
	 * screen's own tooltip, then vanilla's deferred item tooltips.
	 */
	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements(IIF)V"))
	private void stellar$toastsUnderTooltips(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		Screen self = (Screen) (Object) this;
		Notifications.renderOverScreen(self, g, mouseX, mouseY);
		if (self instanceof UiScreen ui) ui.extractTopLayer(g);
	}
}
