package com.stellarclient.compat;

// Before 26.2 the in-game HUD is not an object of its own: hiding it (F1) is the hideGui option.
// build.gradle turns mc.gui.hud.isHidden() / toggle() into these calls for those families.
//? if =1.21.6 {
/*import net.minecraft.client.Minecraft;

public final class LegacyGui {
	private LegacyGui() {
	}

	public static boolean hudHidden(Minecraft mc) {
		return mc.options.hideGui;
	}

	public static void toggleHud(Minecraft mc) {
		mc.options.hideGui = !mc.options.hideGui;
	}

}
*///?}
