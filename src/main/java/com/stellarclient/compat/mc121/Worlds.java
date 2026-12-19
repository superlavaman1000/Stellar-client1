package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;

// 26.3's Minecraft.disconnectFromWorld: leave the world (saving a singleplayer one) and go back to the menus.
public final class Worlds {
	private Worlds() {
	}

	public static void disconnect(Minecraft mc) {
		boolean local = mc.isLocalServer();
		if (mc.level != null) mc.level.disconnect();
		if (local) mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
		else mc.disconnect();
		TitleScreen title = new TitleScreen();
		mc.setScreen(local ? title : new JoinMultiplayerScreen(title));
	}

	// 26.3 MusicManager knows the playing track; 1.21 does not say, so the Music HUD element shows nothing.
	public static String musicKey(Minecraft mc) {
		return null;
	}

	// The field of view in degrees, with the sprint/speed change (1.21's GameRenderer.getFov is private).
	public static double fov() {
		Minecraft mc = Minecraft.getInstance();
		double fov = mc.options.fov().get();
		if (mc.player != null) fov *= mc.player.getFieldOfViewModifier();
		return fov;
	}
}
*///?}
