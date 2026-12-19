package com.stellarclient.connection;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.StringSetting;
import net.minecraft.client.gui.screens.Screen;

/**
 * Server Version: which Minecraft version Stellar joins servers with. Its card opens the version picker for
 * the default (servers on Auto and Direct Connect); each server's own choice is under Edit on the server list.
 * Needs ViaFabricPlus, which the Stellar Launcher installs; see {@link ServerVersions}.
 */
public class ServerVersionModule extends Module {
	/** "Auto" or a version name ("1.21.4"); kept as text so a choice survives a game started without ViaFabricPlus. */
	public final StringSetting version = add(new StringSetting("version", "Default version", ServerVersions.AUTO));

	public ServerVersionModule() {
		super("server_version", "Server Version", "Join servers on any Minecraft version from 1.21 to "
			+ ServerVersions.gameVersion() + " with every Stellar feature. Auto finds each server's version; pick one to force it.",
			Category.MULTIPLAYER, true);
	}

	@Override
	public boolean hasToggle() {
		return false;
	}

	@Override
	public Screen screen(Screen parent) {
		return new ServerVersionScreen(parent, null);
	}
}
