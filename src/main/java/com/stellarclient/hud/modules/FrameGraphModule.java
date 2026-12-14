package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.Stats;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A rolling graph of frame times: green is smooth, yellow and red bars are stutters. */
public class FrameGraphModule extends HudModule {
	private static final int BARS = 80;
	private static final int GRAPH_H = 30;

	public FrameGraphModule() {
		super("frame_time", "Frame Time Graph", "A live graph of frame times to spot stutters.", Category.PERFORMANCE, false, 4, 200, false, false);
	}

	@Override
	public int width(Minecraft mc) {
		return BARS + 8;
	}

	@Override
	public int height(Minecraft mc) {
		return GRAPH_H + 16;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		accentPanel(g, left, top, width(mc), height(mc));
		float sum = 0;
		float worst = 0;
		int base = top + 4 + GRAPH_H;
		int len = Stats.FRAMES.length;
		for (int i = 0; i < BARS; i++) {
			float ms = Stats.FRAMES[Math.floorMod(Stats.frameHead - BARS + i, len)];
			sum += ms;
			worst = Math.max(worst, ms);
			int h = Math.min(GRAPH_H, Math.max(1, Math.round(ms * GRAPH_H / 50f)));
			int color = ms <= 17 ? Theme.GOOD : ms <= 34 ? Theme.WARN : Theme.BAD;
			g.fill(left + 4 + i, base - h, left + 5 + i, base, color);
		}
		// 60 FPS line.
		int line = base - Math.round(16.7f * GRAPH_H / 50f);
		g.fill(left + 4, line, left + 4 + BARS, line + 1, 0x40FFFFFF);
		String info = String.format(Locale.ROOT, "%.1f ms  max %.0f", sum / BARS, worst);
		g.text(mc.font, info, left + 4, base + 3, text(), true);
	}
}
