package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.HudText;
import com.stellarclient.hud.Quads;
import com.stellarclient.module.Category;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/** A compass ribbon: the direction you're facing in the middle, with N/E/S/W marks sliding past. */
public class CompassModule extends HudModule {
	private static final int W = 121;
	private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

	public CompassModule() {
		super("direction", "Direction HUD", "A compass ribbon showing which way you're facing.", Category.HUD, false, 0, 4, false, false);
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.player != null;
	}

	@Override
	public int width(Minecraft mc) {
		return W;
	}

	@Override
	public int height(Minecraft mc) {
		return 22;
	}

	/** Heading in degrees, 0 = north, 90 = east. */
	private static float heading(Minecraft mc) {
		float h = (mc.player.getYRot() + 180) % 360;
		return h < 0 ? h + 360 : h;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		accentPanel(g, left, top, W, 22);
		float heading = heading(mc);
		int center = left + W / 2;
		g.enableScissor(left + 2, top, left + W - 2, top + 22);
		Quads marks = new Quads(g, 8);
		for (int deg = 0; deg < 360; deg += 15) {
			float off = Mth.wrapDegrees(deg - heading);
			if (Math.abs(off) > 62) continue;
			int x = center + Math.round(off);
			if (deg % 45 == 0) {
				String p = POINTS[deg / 45];
				HudText.centered(g, mc.font, p, x + 1, top + 3, deg % 90 == 0 ? text() : 0xFFA1A1AA);
			} else {
				marks.fill(x, top + 5, x + 1, top + 9, 0x80FFFFFF);
			}
		}
		marks.draw();
		g.disableScissor();
		g.fill(center, top + 13, center + 1, top + 15, accent());
		HudText.centered(g, mc.font, Math.round(heading) % 360 + "°", center + 1, top + 13, accent());
	}

	/** Top center unless moved. */
	@Override
	public int screenLeft(Minecraft mc, int screenW) {
		return x == 0 && !anchorRight ? (screenW - screenWidth(mc)) / 2 : super.screenLeft(mc, screenW);
	}
}
