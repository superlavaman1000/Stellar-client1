package com.stellarclient.compat;

//? if =1.21.5 {
/*import net.minecraft.client.Minecraft;

// 26.3 (from 1.21.9) keeps the F3 screen and its parts in Minecraft.debugEntries; 1.21.5 has one F3 toggle and the
// hitbox switch on the entity render dispatcher. Used by the game tests.
public final class DebugCompat {
	private DebugCompat() {
	}

	public static void setOverlay(Minecraft mc, boolean visible) {
		if (mc.getDebugOverlay().showDebugScreen() != visible) mc.getDebugOverlay().toggleOverlay();
	}

	public static void hitboxes(Minecraft mc, String status) {
		mc.getEntityRenderDispatcher().setRenderHitBoxes(!"NEVER".equals(status));
	}
}
*///?}
