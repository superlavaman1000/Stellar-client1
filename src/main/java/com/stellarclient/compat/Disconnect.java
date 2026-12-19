//? if <1.21.5 {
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
}
*///?}
