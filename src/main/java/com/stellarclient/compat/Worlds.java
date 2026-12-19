package com.stellarclient.compat;

//? if =1.21.2 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

// Leaving a world on 1.21.2 (newer Minecraft has Minecraft.disconnectFromWorld): what 1.21.2's pause menu does.
public final class Worlds {
	private Worlds() {
	}

	public static void disconnect(Minecraft mc) {
		boolean local = mc.isLocalServer();
		ServerData server = mc.getCurrentServer();
		if (mc.level != null) mc.level.disconnect();
		if (local) mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
		else mc.disconnect();
		TitleScreen title = new TitleScreen();
		if (local) mc.setScreen(title);
		else if (server != null && server.isRealm()) mc.setScreen(new com.mojang.realmsclient.RealmsMainScreen(title));
		else mc.setScreen(new JoinMultiplayerScreen(title));
	}
}
*///?}
