package com.stellarclient.waypoints;

import com.stellarclient.hud.HudModule;
import com.stellarclient.module.Category;
import com.stellarclient.setting.NumberSetting;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Your nearest waypoints with distance and an arrow pointing the way. */
public class WaypointsModule extends HudModule {
	public final NumberSetting count = add(new NumberSetting("count", "Waypoints shown", 3, 1, 8, 1, ""));

	public WaypointsModule() {
		super("waypoints", "Waypoints", "Your nearest waypoints with distance and direction. Add one with Stellar Orbit or /stellar waypoint add.",
			Category.WORLD, false, 4, 150, false, false);
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.player != null && !Waypoints.nearby(mc).isEmpty();
	}

	@Override
	public int width(Minecraft mc) {
		int w = 60;
		for (Waypoints.Waypoint wp : shown(mc)) w = Math.max(w, mc.font.width(line(mc, wp)) + 20);
		return w;
	}

	@Override
	public int height(Minecraft mc) {
		return Math.max(1, shown(mc).size()) * 11 + 6;
	}

	private List<Waypoints.Waypoint> shown(Minecraft mc) {
		List<Waypoints.Waypoint> all = Waypoints.nearby(mc);
		return all.subList(0, Math.min(all.size(), count.get().intValue()));
	}

	private String line(Minecraft mc, Waypoints.Waypoint wp) {
		return wp.name + "  " + Math.round(Waypoints.distance(mc, wp)) + "m " + Waypoints.arrow(mc, wp);
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int x, int y) {
		int w = width(mc);
		accentPanel(g, x, y, w, height(mc));
		int ly = y + 4;
		for (Waypoints.Waypoint wp : shown(mc)) {
			g.fill(x + 5, ly + 2, x + 9, ly + 6, wp.color);
			g.text(mc.font, line(mc, wp), x + 13, ly, text(), true);
			ly += 11;
		}
	}
}
