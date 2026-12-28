package com.stellarclient.compat;

// Before 1.21.9 there are no debug entries: the F3 screen is open when the debug overlay shows.
// build.gradle turns mc.debugEntries.isOverlayVisible() into this call for those families.
//? if =1.21.6 {
/*import net.minecraft.client.Minecraft;

public final class LegacyDebug {
	private LegacyDebug() {
	}

	public static boolean debugOpen(Minecraft mc) {
		return mc.getDebugOverlay().showDebugScreen();
	}
}
*///?}
