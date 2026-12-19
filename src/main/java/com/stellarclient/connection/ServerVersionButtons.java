package com.stellarclient.connection;

import com.stellarclient.mixin.ManageServerScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * The Version buttons on Minecraft's server screens (only when ViaFabricPlus is installed): top left on the
 * multiplayer and Direct Connect screens for the default, and a full-width row on Add/Edit Server for that
 * server's own choice. Each opens {@link ServerVersionScreen}.
 */
public final class ServerVersionButtons {
	/** Add/Edit Server: the Version row goes under Resource Packs; Done and Cancel move down to make room. */
	private static final int ROW_SHIFT = 6;

	private ServerVersionButtons() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!ServerVersions.installed()) return;
			// Any screen (the title screen first): reaching ViaFabricPlus early also hides its own buttons
			// before the first server screen is built.
			boolean serverScreen = screen instanceof JoinMultiplayerScreen || screen instanceof ManageServerScreen || screen instanceof DirectJoinServerScreen;
			if (!ServerVersions.available() || !serverScreen) return;
			// Pings and joins from here on use the default.
			ServerVersions.applyDefault();
			if (screen instanceof ManageServerScreen manage) addToManage(mc, manage, w, h);
			else addTopLeft(mc, screen);
		});
	}

	/** The default's button, top left (the multiplayer screen and Direct Connect). */
	private static void addTopLeft(Minecraft mc, Screen screen) {
		// Built before its button was switched off (a first open): take ViaFabricPlus's own button out.
		try {
			Screens.getWidgets(screen).removeIf(wd -> "ViaFabricPlus".equals(wd.getMessage().getString()));
		} catch (RuntimeException ignored) {
			// a list that can't be changed: it stays, next time it's gone
		}
		Button b = Button.builder(Component.literal("Version: " + ServerVersions.defaultChoice()), btn -> {
			if (screen instanceof DirectJoinServerScreen) keepTypedAddress(mc, screen);
			mc.gui.setScreen(new ServerVersionScreen(screen, null));
		}).bounds(6, 6, 104, 20).tooltip(Tooltip.create(Component.literal(
			"The Minecraft version Stellar joins with, for servers on Auto and for Direct Connect. Auto finds each server's version. "
				+ "To set one server's own version, select it and press Edit."))).build();
		Screens.getWidgets(screen).add(b);
	}

	/** Add/Edit Server: this server's own version, under Resource Packs. */
	private static void addToManage(Minecraft mc, ManageServerScreen screen, int w, int h) {
		ServerData server = ((ManageServerScreenAccessor) screen).stellar$serverData();
		if (server == null) return;
		for (AbstractWidget wd : Screens.getWidgets(screen)) {
			if (!(wd instanceof Button)) continue;
			Component m = wd.getMessage();
			if (m.equals(CommonComponents.GUI_DONE) || m.equals(CommonComponents.GUI_CANCEL)) wd.setY(wd.getY() + ROW_SHIFT);
		}
		String own = ServerVersions.choiceFor(server);
		String label = ServerVersions.AUTO.equals(own) && !ServerVersions.AUTO.equals(ServerVersions.defaultChoice())
			? "Auto (" + ServerVersions.defaultChoice() + ")" : own;
		Button b = Button.builder(Component.literal("Server Version: " + label), btn -> {
			keepTypedFields(screen, server);
			mc.gui.setScreen(new ServerVersionScreen(screen, server));
		}).bounds(w / 2 - 100, h / 4 + 96, 200, 20).tooltip(Tooltip.create(Component.literal(
			"The Minecraft version Stellar joins this server with. Auto finds it from the server list."))).build();
		Screens.getWidgets(screen).add(b);
	}

	/**
	 * Add/Edit Server builds its fields again from the server when it comes back from the picker: what was typed
	 * goes into the server first (the copy being edited, so Cancel still throws it away).
	 */
	private static void keepTypedFields(Screen screen, ServerData server) {
		int i = 0;
		for (GuiEventListener l : screen.children()) {
			if (!(l instanceof EditBox box)) continue;
			if (i == 0) server.name = box.getValue();
			else if (i == 1) server.ip = box.getValue();
			i++;
		}
	}

	/** Direct Connect fills its field from the last address used: keep what was typed. */
	private static void keepTypedAddress(Minecraft mc, Screen screen) {
		for (GuiEventListener l : screen.children()) {
			if (l instanceof EditBox box) {
				mc.options.lastMpIp = box.getValue();
				return;
			}
		}
	}
}
