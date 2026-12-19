//? if <1.21.6 && !=1.21.2 {
/*package com.stellarclient.compat.hud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

// Fabric's HudElement (1.21.6 and newer) for older Minecraft, where HUD layers are LayeredDraw.Layer.
@FunctionalInterface
public interface HudElement {
	void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta);
}
*///?}
