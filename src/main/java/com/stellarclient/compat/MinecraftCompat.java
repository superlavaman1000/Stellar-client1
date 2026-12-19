package com.stellarclient.compat;

//? if =1.21.5 {
/*import com.mojang.authlib.minecraft.MinecraftSessionService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import com.mojang.realmsclient.RealmsMainScreen;

// 26.3 Minecraft methods on 1.21.5's Minecraft (injected by Loom, added at runtime by mixin.compat.MinecraftCompatMixin).
public interface MinecraftCompat {
	// 26.3's ClientLevel.DEFAULT_QUIT_MESSAGE (the build points that name here)
	Component DEFAULT_QUIT_MESSAGE = Component.translatable("multiplayer.status.quitting");

	private Minecraft self() {
		return (Minecraft) (Object) this;
	}

	// what 26.3's Minecraft.disconnectFromWorld does, the 1.21.5 way (PauseScreen.onDisconnect)
	default void disconnectFromWorld(Component message) {
		Minecraft mc = self();
		boolean local = mc.isLocalServer();
		var server = mc.getCurrentServer();
		if (mc.level != null) mc.level.disconnect();
		if (local) mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
		else mc.disconnect();
		TitleScreen title = new TitleScreen();
		if (local) mc.setScreen(title);
		else if (server != null && server.isRealm()) mc.setScreen(new RealmsMainScreen(title));
		else mc.setScreen(new JoinMultiplayerScreen(title));
	}

	default TextInputManager textInputManager() {
		return TextInputManager.INSTANCE;
	}

	default Services services() {
		return new Services(self().getMinecraftSessionService());
	}

	record Services(MinecraftSessionService sessionService) {
	}
}
*///?}
