//? if <1.21.9 && !=1.21.2 {
/*package com.stellarclient.compat;

import net.minecraft.client.Minecraft;

// Minecraft.debugEntries.setOverlayVisible (1.21.9+) for older versions, where F3 is a toggle on the overlay.
public final class DebugView {
	private DebugView() {
	}

	public static void overlay(Minecraft mc, boolean visible) {
		if (mc.getDebugOverlay().showDebugScreen() != visible) mc.getDebugOverlay().toggleOverlay();
	}
}
*///?}
