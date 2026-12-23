package com.stellarclient.hud.modules;

import com.stellarclient.hud.TextModule;
import net.minecraft.client.Minecraft;

/** Shows block coordinates and facing, e.g. "120, 64, -35 N". */
public class CoordinatesModule extends TextModule {
	public CoordinatesModule() {
		super("coordinates", "Coordinates", "Your X, Y, Z position and facing.", com.stellarclient.module.Category.HUD, 4, 38, false);
	}

	/** The last position written out, and its text. */
	private int x0, y0, z0;
	private String at;
	private net.minecraft.core.Direction facing;
	private String letter;

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.player != null;
	}

	@Override
	protected String value(Minecraft mc) {
		if (com.stellarclient.data.ServerRules.hidesCoordinates(mc)) return "Hidden by server";
		if (com.stellarclient.module.Modules.STREAMER.hidesCoords()) return "Hidden";
		var p = mc.player;
		int x = (int) Math.floor(p.getX()), y = (int) Math.floor(p.getY()), z = (int) Math.floor(p.getZ());
		if (at == null || x != x0 || y != y0 || z != z0) {
			x0 = x;
			y0 = y;
			z0 = z;
			at = x + ", " + y + ", " + z;
		}
		return at;
	}

	@Override
	protected String label(Minecraft mc) {
		if (mc.player == null || com.stellarclient.data.ServerRules.hidesCoordinates(mc)) return "";
		var now = mc.player.getDirection();
		if (now != facing) {
			facing = now;
			letter = now.getName().substring(0, 1).toUpperCase(java.util.Locale.ROOT);
		}
		return letter;
	}
}
