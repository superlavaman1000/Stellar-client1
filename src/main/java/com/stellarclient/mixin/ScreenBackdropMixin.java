package com.stellarclient.mixin;

import com.stellarclient.gui.title.MenuTransitions;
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
}
