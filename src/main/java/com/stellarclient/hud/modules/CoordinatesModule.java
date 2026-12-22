package com.stellarclient.hud.modules;

import com.stellarclient.hud.TextModule;
import net.minecraft.client.Minecraft;

/** Shows block coordinates and facing, e.g. "120, 64, -35 N". */
public class CoordinatesModule extends TextModule {
	public CoordinatesModule() {
		super("coordinates", "Coordinates", "Your X, Y, Z position and facing.", com.stellarclient.module.Category.HUD, 4, 38, false);
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.player != null;
	}

	@Override
	protected String value(Minecraft mc) {
		if (com.stellarclient.data.ServerRules.hidesCoordinates(mc)) return "Hidden by server";
		if (com.stellarclient.module.Modules.STREAMER.hidesCoords()) return "Hidden";
		var p = mc.player;
		return (int) Math.floor(p.getX()) + ", " + (int) Math.floor(p.getY()) + ", " + (int) Math.floor(p.getZ());
	}

	@Override
	protected String label(Minecraft mc) {
		if (mc.player == null || com.stellarclient.data.ServerRules.hidesCoordinates(mc)) return "";
		return mc.player.getDirection().getName().substring(0, 1).toUpperCase(java.util.Locale.ROOT);
	}
}
