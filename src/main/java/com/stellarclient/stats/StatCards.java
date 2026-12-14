package com.stellarclient.stats;

import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Stats;
import com.stellarclient.hud.Theme;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Draws a block of statistics as a grid of small cards. Shared by the statistics and summary screens. */
final class StatCards {
	record Card(String label, String value, int color, boolean estimated) {
	}

	private StatCards() {
	}

	static List<Card> pvp(StatBlock b) {
		return List.of(
			new Card("Kills", Integer.toString(b.kills), Theme.GOOD, false),
			new Card("Deaths", Integer.toString(b.deaths), Theme.BAD, false),
			new Card("KDR", b.kdr(), Theme.LAVENDER, false),
			new Card("Best streak", Integer.toString(b.highestStreak), Theme.WARN, false),
			new Card("Longest combo", Integer.toString(b.longestCombo), Theme.CYAN, false),
			new Card("Hits landed", Integer.toString(b.hits), Theme.TEXT, true),
			new Card("Accuracy", b.accuracy(), Theme.TEXT, true),
			new Card("Highest CPS", Integer.toString(b.highestCps), Theme.TEXT, false),
			new Card("Totems popped", Integer.toString(b.totemsPopped), Theme.WARN, false),
			new Card("Pearls thrown", Integer.toString(b.pearlsThrown), Theme.LAVENDER, false),
			new Card("Damage taken", String.format(Locale.ROOT, "%.0f ❤", b.damageTaken / 2), Theme.BAD, false),
			new Card("Average fight", b.avgFight(), Theme.TEXT, false)
		);
	}

	static List<Card> general(StatBlock b) {
		return List.of(
			new Card("Playtime", Stats.duration(b.playMs), Theme.TEXT, false),
			new Card("Distance", distance(b.distance), Theme.TEXT, false),
			new Card("Average FPS", b.fpsSamples == 0 ? "-" : Integer.toString(b.avgFps()), Theme.GOOD, false),
			new Card("Average ping", b.pingSamples == 0 ? "-" : b.avgPing() + " ms", Theme.CYAN, false)
		);
	}

	static String distance(double blocks) {
		return blocks >= 10_000 ? String.format(Locale.ROOT, "%.1f km", blocks / 1000) : Math.round(blocks) + " m";
	}

	/** Lays the cards out in rows of {@code columns}; returns the height used. */
	static int draw(GuiGraphicsExtractor g, Font font, List<Card> cards, int x, int y, int w, int columns) {
		int gap = 4, ch = 28;
		int cw = (w - gap * (columns - 1)) / columns;
		for (int i = 0; i < cards.size(); i++) {
			Card c = cards.get(i);
			int cx = x + (i % columns) * (cw + gap), cy = y + (i / columns) * (ch + gap);
			Theme.rounded(g, cx, cy, cw, ch, 2, 0x66000000);
			g.fill(cx, cy + 3, cx + 1, cy + ch - 3, c.color());
			g.text(font, Ui.ellipsize(font, c.label() + (c.estimated() ? " ~" : ""), cw - 10), cx + 6, cy + 5, Theme.TEXT_FAINT, false);
			g.text(font, Ui.ellipsize(font, c.value(), cw - 10), cx + 6, cy + 16, c.color(), false);
		}
		int rows = (cards.size() + columns - 1) / columns;
		return rows * (ch + gap) - gap;
	}
}
