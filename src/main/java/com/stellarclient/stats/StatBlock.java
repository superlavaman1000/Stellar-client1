package com.stellarclient.stats;

/** One set of statistics: all-time, or a single session. Saved as JSON, so the fields stay plain. */
public class StatBlock implements Cloneable {
	public int kills;
	public int deaths;
	public int hits;
	public int attacks;
	public int longestCombo;
	public int highestStreak;
	public int highestCps;
	public int totemsPopped;
	public int pearlsThrown;
	public int fights;
	public long fightMs;
	public float damageTaken;
	public long playMs;
	public double distance;
	public long fpsSum;
	public int fpsSamples;
	public long pingSum;
	public int pingSamples;

	/** The numbers as they are now, for saving in the background. */
	StatBlock copy() {
		try {
			return (StatBlock) super.clone();
		} catch (CloneNotSupportedException e) {
			throw new AssertionError(e);
		}
	}

	public String kdr() {
		return String.format(java.util.Locale.ROOT, "%.2f", deaths == 0 ? kills : (double) kills / deaths);
	}

	/** Landed hits out of attacks on living targets. Estimated: the client only sees the hurt animation. */
	public String accuracy() {
		return attacks == 0 ? "-" : Math.round(Math.min(1, (double) hits / attacks) * 100) + "%";
	}

	public int avgFps() {
		return fpsSamples == 0 ? 0 : (int) (fpsSum / fpsSamples);
	}

	public int avgPing() {
		return pingSamples == 0 ? 0 : (int) (pingSum / pingSamples);
	}

	public String avgFight() {
		return fights == 0 ? "-" : com.stellarclient.hud.Stats.duration(fightMs / fights);
	}
}
