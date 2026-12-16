package com.stellarclient.connection;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

/**
 * Auto Reconnect: a Reconnect button on Minecraft's disconnected screen that rejoins the last server, and an
 * optional countdown (off by default) that does it by itself, which you can cancel. The countdown gives up
 * after {@link #MAX_TRIES} failed tries in a row.
 */
public class AutoReconnectModule extends Module {
	public static final int MAX_TRIES = 3;
	private static final int ROW_W = 200;

	public final BooleanSetting auto = add(new BooleanSetting("auto", "Reconnect automatically", false));
	public final NumberSetting delay = add(new NumberSetting("delay", "Countdown", 5, 3, 30, 1, "s"));

	private ServerAddress lastAddress;
	private ServerData lastServer;
	private boolean wasSingleplayer;
	/** Automatic tries since the last time a join worked. */
	private int autoTries;

	/** The disconnected screen the buttons belong to, and its countdown. */
	private DisconnectedScreen screen;
	private Screen parent;
	private long reconnectAt = -1;
	private boolean cancelled;
	private Button reconnect;
	private Button cancel;

	public AutoReconnectModule() {
		super("auto_reconnect", "Auto Reconnect", "A Reconnect button when you lose connection, and an optional countdown that rejoins the last server by itself (cancel it any time).",
			Category.MULTIPLAYER, true);
	}

	/** A connection to a server is starting (from the server list, Direct Connect or a reconnect). */
	public void remember(ServerAddress address, ServerData data) {
		if (address == null || data == null || data.isRealm()) return;
		lastAddress = address;
		lastServer = data;
	}

	/** The server Reconnect goes to, or null. */
	public ServerData lastServer() {
		return lastServer;
	}

	/** For the game test: pretend we were on this server. */
	public void testRemember(String name, String ip) {
		remember(ServerAddress.parseString(ip), new ServerData(name, ip, ServerData.Type.OTHER));
	}

	/**
	 * The disconnected screen is being built: the Reconnect row to put above its Back button, or null when
	 * there is nothing to reconnect to. Called again when the window is resized; the countdown carries on.
	 */
	public LayoutElement buttons(DisconnectedScreen on, Screen parentScreen) {
		if (!enabled || lastServer == null) return null;
		if (on != screen) {
			screen = on;
			cancelled = false;
			reconnectAt = auto.get() && autoTries < MAX_TRIES ? System.currentTimeMillis() + Math.round(delay.get() * 1000) : -1;
		}
		parent = parentScreen;
		LinearLayout row = LinearLayout.horizontal().spacing(4);
		boolean withCancel = auto.get();
		reconnect = row.addChild(Button.builder(Component.literal("Reconnect"), b -> reconnectNow()).width(withCancel ? ROW_W - 54 : ROW_W).build());
		reconnect.setTooltip(Tooltip.create(Component.literal("Rejoin " + lastServer.name + " (" + lastServer.ip + ")")));
		cancel = withCancel ? row.addChild(Button.builder(Component.literal("Cancel"), b -> cancelCountdown()).width(50).build()) : null;
		updateLabels();
		return row;
	}

	/** True while the countdown runs on the open disconnected screen. */
	public boolean counting() {
		return reconnectAt >= 0 && screen != null && Minecraft.getInstance().gui.screen() == screen;
	}

	public void cancelCountdown() {
		if (reconnectAt < 0) return;
		reconnectAt = -1;
		cancelled = true;
		updateLabels();
	}

	/** Seconds left on the countdown (0 when none). */
	public int secondsLeft() {
		return reconnectAt < 0 ? 0 : (int) Math.max(0, Math.ceil((reconnectAt - System.currentTimeMillis()) / 1000.0));
	}

	/** For the game test: the Reconnect button of the open disconnected screen, or null. */
	public Button reconnectButton() {
		return screen != null && Minecraft.getInstance().gui.screen() == screen ? reconnect : null;
	}

	/** For the game test: the countdown's Cancel button, or null. */
	public Button cancelButton() {
		return reconnectButton() != null ? cancel : null;
	}

	private void updateLabels() {
		if (reconnect == null) return;
		reconnect.setMessage(Component.literal(reconnectAt >= 0 ? "Reconnect (" + secondsLeft() + ")" : "Reconnect"));
		if (cancel != null) {
			cancel.active = reconnectAt >= 0;
			cancel.setMessage(Component.literal(reconnectAt >= 0 ? "Cancel" : cancelled ? "Off" : "Stopped"));
			cancel.setTooltip(Tooltip.create(Component.literal(reconnectAt >= 0 ? "Stay on this screen"
				: cancelled ? "Auto-reconnect cancelled for this time" : "Auto-reconnect gave up after " + MAX_TRIES + " tries in a row")));
		}
	}

	private void reconnectNow() {
		if (lastServer == null || lastAddress == null) return;
		Minecraft mc = Minecraft.getInstance();
		reconnectAt = -1;
		screen = null;
		Screen back = parent != null ? parent : new JoinMultiplayerScreen(new TitleScreen());
		ConnectScreen.startConnecting(back, mc, lastAddress, lastServer, false, null);
	}

	@Override
	public void tick(Minecraft mc) {
		boolean single = mc.level != null && mc.hasSingleplayerServer();
		if (single && !wasSingleplayer) {
			// Singleplayer now: a later disconnected screen is not about the last server.
			lastServer = null;
			lastAddress = null;
		}
		wasSingleplayer = single;
		if (mc.level != null && !single && mc.getCurrentServer() != null) autoTries = 0; // joined fine

		if (screen != null && mc.gui.screen() != screen) {
			screen = null;
			reconnectAt = -1;
		}
		if (reconnectAt < 0 || screen == null) return;
		if (!enabled || !auto.get()) {
			cancelCountdown();
			return;
		}
		updateLabels();
		if (System.currentTimeMillis() >= reconnectAt) {
			autoTries++;
			reconnectNow();
		}
	}
}
