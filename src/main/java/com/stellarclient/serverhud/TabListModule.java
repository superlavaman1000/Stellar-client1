package com.stellarclient.serverhud;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

/**
 * The player list (Tab): ping as a coloured number of milliseconds instead of bars, player heads optional,
 * and a size of its own. Stellar badges and Streamer Mode names keep working (PlayerTabOverlayMixin).
 */
public class TabListModule extends Module {
	public final BooleanSetting numericPing = add(new BooleanSetting("numeric_ping", "Ping in ms", true));
	public final BooleanSetting heads = add(new BooleanSetting("heads", "Player heads", true));
	public final NumberSetting scale = add(new NumberSetting("scale", "Scale", 1.0, 0.5, 1.5, 0.05, "x"));

	public TabListModule() {
		super("tab_list", "Tab List", "Ping in milliseconds, player heads on or off and a smaller or bigger player list.",
			Category.HUD, false);
	}

	public float scaleFactor() {
		return enabled ? scale.get().floatValue() : 1f;
	}

	public boolean numbers() {
		return enabled && numericPing.get();
	}

	/** Heads stay on wherever Minecraft shows them unless this is on and they're switched off. */
	public boolean showHeads(boolean vanilla) {
		return vanilla && (!enabled || heads.get());
	}

	public static String pingText(int latency) {
		return latency < 0 ? "?" : latency + "ms";
	}

	/** Green when it's fast, through yellow and orange, to red when it's slow; grey when unknown. */
	public static int pingColor(int latency) {
		if (latency < 0) return 0xFFAAAAAA;
		if (latency < 60) return 0xFF55FF55;
		if (latency < 100) return 0xFFA8E05F;
		if (latency < 150) return 0xFFFFFF55;
		if (latency < 250) return 0xFFFFAA00;
		return 0xFFFF5555;
	}

	/** Room the widest ping number needs, in place of the 10 px bars (plus the same 3 px gap). */
	public int pingColumn(Minecraft mc) {
		Font font = mc.font;
		int widest = font.width(pingText(0));
		ClientPacketListener connection = mc.getConnection();
		if (connection != null) {
			for (PlayerInfo info : connection.getListedOnlinePlayers()) widest = Math.max(widest, font.width(pingText(info.getLatency())));
		}
		return widest + 4;
	}
}
