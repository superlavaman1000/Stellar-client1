package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.HudText;
import com.stellarclient.hud.Quads;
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

	/** The numbers under the graph, a few times a second: every frame they change too fast to read. */
	private static final long INFO_NANOS = 200_000_000L;
	private String info;
	private long infoAt;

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
		Quads q = new Quads(g, BARS / 2);
		// Neighbouring bars of the same height and colour are one rectangle.
		int from = 0, height = 0, shade = 0;
		for (int i = 0; i < BARS; i++) {
			float ms = Stats.FRAMES[Math.floorMod(Stats.frameHead - BARS + i, len)];
			sum += ms;
			worst = Math.max(worst, ms);
			int h = Math.min(GRAPH_H, Math.max(1, Math.round(ms * GRAPH_H / 50f)));
			int color = ms <= 17 ? Theme.GOOD : ms <= 34 ? Theme.WARN : Theme.BAD;
			if (h == height && color == shade) continue;
			if (height > 0) q.fill(left + 4 + from, base - height, left + 4 + i, base, shade);
			from = i;
			height = h;
			shade = color;
		}
		q.fill(left + 4 + from, base - height, left + 4 + BARS, base, shade);
		// 60 FPS line.
		int line = base - Math.round(16.7f * GRAPH_H / 50f);
		q.fill(left + 4, line, left + 4 + BARS, line + 1, 0x40FFFFFF);
		q.draw();
		long now = System.nanoTime();
		if (info == null || now - infoAt >= INFO_NANOS) {
			info = String.format(Locale.ROOT, "%.1f ms  max %.0f", sum / BARS, worst);
			infoAt = now;
		}
		HudText.draw(g, mc.font, info, left + 4, base + 3, text(), true);
	}
}
