//? if <1.21.5 && !=1.21.2 {
/*package com.stellarclient.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

// GuiGraphics.blurBeforeThisStratum (1.21.6) for older Minecraft: draw what is queued, then blur the frame
// so far, the way vanilla's Screen.renderBlurredBackground does it.
public final class MenuBlur {
	private MenuBlur() {
	}

	public static void blur(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		g.nextStratum();
		mc.gameRenderer.processBlurEffect();
		mc.getMainRenderTarget().bindWrite(false);
	}
}
*///?}
