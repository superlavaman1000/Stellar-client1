package com.stellarclient.connection;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.social.Notifications;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.UiRoot;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.SettingRow;
import com.stellarclient.ui.widgets.Toggle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Smart Disconnect: Disconnect in the Esc menu asks first while you're on a multiplayer server, so a misclick
 * doesn't throw you out of a game. "Don't ask again" in the dialog switches this module off (turn it back on
 * in its settings). Singleplayer's Save and Quit never asks.
 */
public class SmartDisconnectModule extends Module {
	/** For the game test: treat singleplayer as a server. */
	public static boolean testAsMultiplayer;
	private Modal open;

	public SmartDisconnectModule() {
		super("smart_disconnect", "Smart Disconnect", "Asks before you disconnect from a multiplayer server, so a misclick doesn't cost you the game. Tick \"Don't ask again\" in the dialog to stop.",
			Category.MULTIPLAYER, true);
	}

	/** True when leaving now should ask first. */
	public boolean shouldAsk(Minecraft mc) {
		return enabled && mc.level != null && (testAsMultiplayer || !mc.isLocalServer());
	}

	private static String serverName(Minecraft mc) {
		if (mc.getCurrentServer() == null) return "this server";
		String name = mc.getCurrentServer().name;
		return name == null || name.isBlank() || name.equals(Component.translatable("selectServer.defaultName").getString()) ? mc.getCurrentServer().ip : name;
	}

	/** Asks in a Stellar dialog (Stellar's Esc menu), then runs {@code leave} if you confirm. */
	public Modal confirm(UiRoot root, Runnable leave) {
		Minecraft mc = Minecraft.getInstance();
		boolean[] dontAsk = {false};
		Modal m = new Modal("Disconnect?", "You'll leave " + serverName(mc) + " and any game you're in.");
		m.width(230);
		m.content(new SettingRow("Don't ask again", new Toggle(() -> dontAsk[0], v -> dontAsk[0] = v)), Tokens.ROW);
		m.button(Button.secondary("Stay", m::close).back());
		Button ok = Button.destructive("Disconnect", null);
		ok.onClick(() -> {
			m.close();
			if (dontAsk[0]) stopAsking();
			leave.run();
		});
		m.button(ok);
		open = root.open(m);
		return open;
	}

	/** Asks with Minecraft's own yes/no screen (Minecraft's Esc menu), then runs {@code leave}. */
	public void confirmVanilla(Minecraft mc, Screen back, Runnable leave) {
		mc.gui.setScreen(new ConfirmScreen(yes -> {
			mc.gui.setScreen(back);
			if (yes) leave.run();
		}, Component.literal("Disconnect?"), Component.literal("You'll leave " + serverName(mc) + " and any game you're in."),
			Component.literal("Disconnect"), Component.literal("Stay")));
	}

	private void stopAsking() {
		setEnabled(false);
		StellarConfig.save();
		Notifications.toast(name(), "Off: Disconnect won't ask again. Switch it back on in Stellar Settings.", 0xFFFACC15);
	}

	/** For the game test: the dialog last opened, or null. */
	public Modal openDialog() {
		return open;
	}
}
