package com.stellarclient.compat.hud;

//? if =1.21.5 {
/*import net.minecraft.client.gui.LayeredDraw;

// 1.21.5 stand-in for Fabric's HudElement (1.21.6+): a HUD layer, which 1.21.5's LayeredDraw.Layer already is.
@FunctionalInterface
public interface HudElement extends LayeredDraw.Layer {
}
*///?} else if =1.21.4 {
/*import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

// Fabric's HudElement (1.21.6 and newer) for older Minecraft, where HUD layers are LayeredDraw.Layer.
@FunctionalInterface
public interface HudElement {
	void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta);
}
*///?}
