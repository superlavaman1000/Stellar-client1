package com.stellarclient.insights;

import java.util.ArrayList;
import java.util.List;

/** One recorded fight. Plain fields, saved as JSON. */
public class Fight {
	/** Something that happened, at a time from the fight's start. */
	public static class Event {
		public long t;
		/** "hit" (you landed one), "crit", "hurt" (you got hit), "combo_lost". */
		public String type;
		public float amount;

		public Event() {
		}

		Event(long t, String type, float amount) {
			this.t = t;
			this.type = type;
			this.amount = amount;
		}
	}

	public long startedAt;
	public long durationMs;
	public String opponent = "";
	/** "win", "loss" or "" when the fight just ended. */
	public String result = "";
	public int hits;
	public int attacks;
	public int swings;
	public int crits;
	public int longestCombo;
	public int combosLost;
	public float damageDealt;
	public float damageTaken;
	public int hotbarSwitches;
	public List<Event> events = new ArrayList<>();
	/**
	 * Movement, sampled 5 times a second: {time ms, your x, your z, your yaw, their x, their z}.
	 * Their position is {@link #NONE} until we know who you're fighting.
	 */
	public List<float[]> frames = new ArrayList<>();

	/** Stands in for "unknown" in frames (JSON has no NaN). */
	public static final float NONE = 1e9f;

	public int misses() {
		return Math.max(0, swings - hits);
	}

	/** Landed hits out of all swings during the fight. */
	public double accuracy() {
		return swings == 0 ? 0 : Math.min(1, hits / (double) swings);
	}

	public double critRate() {
		return hits == 0 ? 0 : crits / (double) hits;
	}

	/** Hotbar switches per minute. */
	public double switchesPerMinute() {
		return durationMs < 1000 ? 0 : hotbarSwitches * 60_000.0 / durationMs;
	}
}
