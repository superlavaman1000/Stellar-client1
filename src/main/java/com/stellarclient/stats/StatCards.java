package com.stellarclient.stats;

import com.stellarclient.hud.Stats;
import com.stellarclient.ui.Tokens;
import java.util.List;
import java.util.Locale;

/** The statistic tiles shown by the statistics and session summary screens. */
final class StatCards {
	private StatCards() {
	}

	static List<StatGrid.Card> pvp(StatBlock b) {
		return List.of(
			new StatGrid.Card("Kills", Integer.toString(b.kills), Tokens.SUCCESS, false),
			new StatGrid.Card("Deaths", Integer.toString(b.deaths), Tokens.DANGER, false),
			new StatGrid.Card("KDR", b.kdr(), Tokens.accent(), false),
			new StatGrid.Card("Best streak", Integer.toString(b.highestStreak), Tokens.WARNING, false),
			new StatGrid.Card("Longest combo", Integer.toString(b.longestCombo), Tokens.accent2(), false),
			new StatGrid.Card("Hits landed", Integer.toString(b.hits), Tokens.TEXT_FAINT, true),
			new StatGrid.Card("Accuracy", b.accuracy(), Tokens.TEXT_FAINT, true),
			new StatGrid.Card("Highest CPS", Integer.toString(b.highestCps), Tokens.TEXT_FAINT, false),
			new StatGrid.Card("Totems popped", Integer.toString(b.totemsPopped), Tokens.WARNING, false),
			new StatGrid.Card("Pearls thrown", Integer.toString(b.pearlsThrown), Tokens.accent(), false),
			new StatGrid.Card("Damage taken", String.format(Locale.ROOT, "%.0f hearts", b.damageTaken / 2), Tokens.DANGER, false),
			new StatGrid.Card("Average fight", b.avgFight(), Tokens.TEXT_FAINT, false)
		);
	}

	static List<StatGrid.Card> general(StatBlock b) {
		return List.of(
			new StatGrid.Card("Playtime", Stats.duration(b.playMs), Tokens.accent(), false),
			new StatGrid.Card("Distance", distance(b.distance), Tokens.TEXT_FAINT, false),
			new StatGrid.Card("Average FPS", b.fpsSamples == 0 ? "-" : Integer.toString(b.avgFps()), Tokens.SUCCESS, false),
			new StatGrid.Card("Average ping", b.pingSamples == 0 ? "-" : b.avgPing() + " ms", Tokens.accent2(), false)
		);
	}

	/** The nine tiles of the session summary. */
	static List<StatGrid.Card> summary(StatBlock b) {
		return List.of(
			new StatGrid.Card("Kills", Integer.toString(b.kills), Tokens.SUCCESS, false),
			new StatGrid.Card("Deaths", Integer.toString(b.deaths), Tokens.DANGER, false),
			new StatGrid.Card("KDR", b.kdr(), Tokens.accent(), false),
			new StatGrid.Card("Longest combo", Integer.toString(b.longestCombo), Tokens.accent2(), false),
			new StatGrid.Card("Accuracy", b.accuracy(), Tokens.TEXT_FAINT, true),
			new StatGrid.Card("Best streak", Integer.toString(b.highestStreak), Tokens.WARNING, false),
			new StatGrid.Card("Average FPS", b.fpsSamples == 0 ? "-" : Integer.toString(b.avgFps()), Tokens.SUCCESS, false),
			new StatGrid.Card("Average ping", b.pingSamples == 0 ? "-" : b.avgPing() + " ms", Tokens.accent2(), false),
			new StatGrid.Card("Distance", distance(b.distance), Tokens.TEXT_FAINT, false)
		);
	}

	static String distance(double blocks) {
		return blocks >= 10_000 ? String.format(Locale.ROOT, "%.1f km", blocks / 1000) : Math.round(blocks) + " m";
	}
}
