package com.stellarclient.mixin.compat;

//? if =1.21.5 {
/*import com.stellarclient.ui.core.UiScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 26.3 draws a screen's background before the screen itself (Screen.extractBackground, then extractRenderState); 1.21.5
// draws it from inside Screen.render. Stellar's screens (UiScreen) are written the 26.3 way, so on 1.21.5 their
// background is drawn here, first, and UiScreen.render leaves Screen.render's own background out.
@Mixin(Screen.class)
public abstract class ScreenRenderOrderMixin {
	@Inject(method = "renderWithTooltip", at = @At("HEAD"))
	private void stellar$backgroundFirst(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if ((Object) this instanceof UiScreen screen) screen.renderBackground(g, mouseX, mouseY, partialTick);
	}
}
*///?}
