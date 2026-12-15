package com.stellarclient.stats;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.Starfield;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Stats;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Stellar Statistics: this session or all-time, with a week of playtime and your most played servers. */
public class StatisticsScreen extends Screen {
	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();
	private boolean allTime;
	private long resetArmedAt;

	public StatisticsScreen(Screen parent) {
		super(Component.literal("Stellar Statistics"));
		this.parent = parent;
	}

	public StatisticsScreen allTime(boolean on) {
		this.allTime = on;
		return this;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);

		int pw = Math.min(width - 24, 500);
		int ph = Math.min(height - 24, 310);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));

		int cx = px + 12;
		int cw = pw - 24;
		button(g, mx, my, cx, py + 9, 40, 14, "‹ Back", false, this::onClose);
		g.text(font, "✦ Stellar Statistics", cx + 48, py + 12, Theme.TEXT, true);
		int tabW = 62;
		button(g, mx, my, cx + cw - tabW * 2 - 4, py + 9, tabW, 14, "Session", !allTime, () -> allTime = false);
		button(g, mx, my, cx + cw - tabW, py + 9, tabW, 14, "All time", allTime, () -> allTime = true);

		StatBlock b = allTime ? StellarStats.total() : StellarStats.session();
		int top = py + 32;
		int leftW = allTime ? cw - 150 : cw;
		g.text(font, "PvP", cx, top, Theme.TEXT_DIM, false);
		int used = StatCards.draw(g, font, StatCards.pvp(b), cx, top + 11, leftW, allTime ? 3 : 4);
		int gy = top + 11 + used + 8;
		g.text(font, "General", cx, gy, Theme.TEXT_DIM, false);
		StatCards.draw(g, font, StatCards.general(b), cx, gy + 11, leftW, allTime ? 2 : 4);

		if (allTime) drawSide(g, mx, my, cx + leftW + 10, top, 140, ph - 40);
		else if (minecraft.level == null) {
			g.centeredText(font, "Join a world to start a session.", px + pw / 2, py + ph - 18, Theme.TEXT_FAINT);
		}
		String note = "~ estimated from what your client can see";
		g.text(font, note, px + pw - 12 - font.width(note), py + ph - 12, Theme.TEXT_FAINT, false);
		com.stellarclient.gui.ClickFx.draw(g);
	}

	private void drawSide(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		// A week of playtime as bars.
		g.text(font, "Last 7 days", x, y, Theme.TEXT_DIM, false);
		long[] week = StellarStats.lastWeek();
		long max = 1;
		for (long v : week) max = Math.max(max, v);
		int chartY = y + 12, chartH = 60, bw = (w - 6 * 3) / 7;
		Theme.rounded(g, x, chartY, w, chartH + 14, 2, 0x66000000);
		LocalDate today = LocalDate.now();
		for (int i = 0; i < 7; i++) {
			int bx = x + 2 + i * (bw + 2);
			int bh = (int) Math.round((chartH - 8) * (double) week[i] / max);
			int color = i == 6 ? Theme.PRIMARY : Theme.withAlpha(Theme.LAVENDER, 0x99);
			if (bh > 0) g.fill(bx, chartY + chartH - bh, bx + bw, chartY + chartH, color);
			String day = today.minusDays(6 - i).getDayOfWeek().getDisplayName(TextStyle.NARROW, Locale.ROOT);
			g.centeredText(font, day, bx + bw / 2, chartY + chartH + 3, i == 6 ? Theme.TEXT : Theme.TEXT_FAINT);
			if (Ui.inside(mx, my, bx, chartY, bw, chartH)) {
				g.text(font, Stats.duration(week[i]), x + 4, chartY + 3, Theme.TEXT, false);
			}
		}

		// Most played servers.
		int sy = chartY + chartH + 22;
		g.text(font, "Most played", x, sy, Theme.TEXT_DIM, false);
		List<Map.Entry<String, Long>> servers = new ArrayList<>(StellarStats.servers().entrySet());
		servers.sort(Map.Entry.<String, Long>comparingByValue().reversed());
		boolean hide = Modules.STREAMER.hidesServer();
		for (int i = 0; i < Math.min(4, servers.size()); i++) {
			var e = servers.get(i);
			int ry = sy + 12 + i * 12;
			String name = e.getKey().equals("singleplayer") || e.getKey().equals("Singleplayer") ? "Singleplayer" : hide ? "Server " + (i + 1) : e.getKey();
			String time = Stats.duration(e.getValue());
			g.text(font, Ui.ellipsize(font, name, w - font.width(time) - 6), x, ry, Theme.TEXT, false);
			g.text(font, time, x + w - font.width(time), ry, Theme.TEXT_FAINT, false);
		}
		if (servers.isEmpty()) g.text(font, "Nothing yet.", x, sy + 12, Theme.TEXT_FAINT, false);

		boolean armed = System.currentTimeMillis() - resetArmedAt < 3000;
		button(g, mx, my, x, y + h - 30, w, 14, armed ? "Click again to reset" : "Reset statistics", false, () -> {
			if (System.currentTimeMillis() - resetArmedAt < 3000) {
				StellarStats.reset();
				resetArmedAt = 0;
			} else {
				resetArmedAt = System.currentTimeMillis();
			}
		});
	}

	private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, boolean primary, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, h);
		int color = primary ? (hover ? Theme.PRIMARY_HOVER : Theme.PRIMARY) : (hover ? 0x33FFFFFF : 0x1AFFFFFF);
		Theme.rounded(g, x, y, w, h, 2, color);
		g.centeredText(font, label, x + w / 2, y + (h - 8) / 2, primary || hover ? Theme.TEXT : Theme.TEXT_DIM);
		hits.add(new Hit(x, y, w, h, action));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (Ui.inside(event.x(), event.y(), hit.x(), hit.y(), hit.w(), hit.h())) {
				hit.action().run();
				Ui.click();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
