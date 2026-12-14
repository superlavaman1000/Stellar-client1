package com.stellarclient.stats;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.Starfield;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Stats;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Shown when you leave a world or server: how the session went. */
public class SessionSummaryScreen extends Screen {
	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private final Screen parent;
	private final StatBlock session;
	private final List<Hit> hits = new ArrayList<>();

	public SessionSummaryScreen(Screen parent, StatBlock session) {
		super(Component.literal("Session summary"));
		this.parent = parent;
		this.session = session;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);

		int pw = Math.min(width - 24, 340);
		int ph = 170;
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));
		g.centeredText(font, "✦ Session summary", px + pw / 2, py + 10, Theme.TEXT);
		g.centeredText(font, "You played for " + Stats.duration(session.playMs), px + pw / 2, py + 22, Theme.TEXT_FAINT);

		List<StatCards.Card> cards = List.of(
			new StatCards.Card("Kills", Integer.toString(session.kills), Theme.GOOD, false),
			new StatCards.Card("Deaths", Integer.toString(session.deaths), Theme.BAD, false),
			new StatCards.Card("KDR", session.kdr(), Theme.LAVENDER, false),
			new StatCards.Card("Longest combo", Integer.toString(session.longestCombo), Theme.CYAN, false),
			new StatCards.Card("Accuracy", session.accuracy(), Theme.TEXT, true),
			new StatCards.Card("Best streak", Integer.toString(session.highestStreak), Theme.WARN, false),
			new StatCards.Card("Average FPS", session.fpsSamples == 0 ? "-" : Integer.toString(session.avgFps()), Theme.GOOD, false),
			new StatCards.Card("Average ping", session.pingSamples == 0 ? "-" : session.avgPing() + " ms", Theme.CYAN, false),
			new StatCards.Card("Distance", StatCards.distance(session.distance), Theme.TEXT, false)
		);
		StatCards.draw(g, font, cards, px + 12, py + 38, pw - 24, 3);

		int bw = (pw - 24 - 6) / 2;
		button(g, mx, my, px + 12, py + ph - 26, bw, 16, "All statistics", false,
			() -> minecraft.gui.setScreen(new StatisticsScreen(parent).allTime(true)));
		button(g, mx, my, px + 18 + bw, py + ph - 26, bw, 16, "Continue", true, this::onClose);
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
}
