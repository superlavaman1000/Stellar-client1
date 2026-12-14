package dev.stellarclient.modules;

import dev.stellarclient.core.Anchor;
import dev.stellarclient.core.WidgetLayout;
import dev.stellarclient.module.Category;
import dev.stellarclient.module.HudModule;
import dev.stellarclient.module.Size;
import dev.stellarclient.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

public final class PingModule extends HudModule {
	private String value = "";
	private int color = Theme.TEXT;

	public PingModule() {
		super("ping", "Ping", "Your latency to the server.", Category.PVP, "P");
	}

	@Override
	public boolean enabledByDefault() {
		return true;
	}

	@Override
	public WidgetLayout defaultLayout() {
		// Same line as FPS: FPS margin + FPS minimum width + 4px gap.
		return new WidgetLayout(Anchor.TOP_LEFT, 8 + FpsModule.MIN_WIDTH + 4, 8);
	}

	@Override
	public String availability(Minecraft mc) {
		if (mc.getConnection() == null) {
			return "Not connected to a world.";
		}
		if (mc.hasSingleplayerServer()) {
			return "Singleplayer worlds run locally, so there is no network latency to show.";
		}
		return null;
	}

	@Override
	public String dataNote() {
		return "Reported by the server in the player list. Servers refresh it every few seconds.";
	}

	@Override
	public Size measure(Minecraft mc, Font font, boolean allowSample) {
		setShowingSample(false);
		ClientPacketListener conn = mc.getConnection();
		PlayerInfo info = conn != null && mc.player != null ? conn.getPlayerInfo(mc.player.getUUID()) : null;
		if (conn == null) {
			if (!allowSample) {
				return null;
			}
			setShowingSample(true);
			value = "42 ms";
			color = Theme.TEXT;
		} else if (mc.hasSingleplayerServer()) {
			value = "local";
			color = Theme.TEXT_2;
		} else if (info == null) {
			value = "unavailable";
			color = Theme.TEXT_2;
		} else {
			int ms = info.getLatency();
			value = ms + " ms";
			color = ms < 80 ? Theme.TEXT : ms < 150 ? Theme.WARNING : Theme.ERROR;
		}
		return new Size(font.width("Ping " + value) + 6, 13);
	}

	@Override
	public void render(GuiGraphics g, Minecraft mc, Font font, Size size) {
		background(g, size.w(), size.h());
		text(g, font, "Ping", 3, 3, Theme.TEXT_2);
		text(g, font, value, 3 + font.width("Ping "), 3, color);
	}
}
