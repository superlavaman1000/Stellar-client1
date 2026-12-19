//? if <1.21.5 && !=1.21.2 {
/*package com.stellarclient.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.network.chat.Component;

// 1.21.4: Minecraft.disconnectFromWorld(Component) does not exist; this is what the pause menu's Disconnect does.
public final class Disconnect {
	private Disconnect() {
	}

	public static void fromWorld(Minecraft mc) {
		boolean local = mc.isLocalServer();
		if (mc.level != null) mc.level.disconnect();
		if (local) mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
		else mc.disconnect();
	}

	// CommonComponents.disconnectButtonLabel(local) (1.21.5+): what 1.21.4's pause menu shows.
	public static Component label(boolean local) {
		return local ? Component.translatable("menu.returnToMenu") : net.minecraft.network.chat.CommonComponents.GUI_DISCONNECT;
	}
}
*///?}
