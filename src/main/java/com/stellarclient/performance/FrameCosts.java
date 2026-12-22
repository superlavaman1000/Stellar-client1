package com.stellarclient.performance;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What Stellar's own parts add to each frame, in milliseconds of the game thread: every HUD element, and the
 * cosmetics of the players in view. Only measured while something shows it (Performance Tweaks, "Show what Stellar
 * costs"), so it costs nothing the rest of the time.
 */
public final class FrameCosts {
	/** One part's time: this frame's so far, and the average over about the last second. */
	private static final class Cost {
		long now;
		double average;
	}

	public record Line(String name, double ms) {
	}

	private static final Map<String, Cost> COSTS = new LinkedHashMap<>();
	private static boolean on;

	private FrameCosts() {
	}

	/** Whether anything is being measured; callers skip the clock otherwise. */
	public static boolean on() {
		return on;
	}

	public static void setOn(boolean value) {
		if (on != value) COSTS.clear();
		on = value;
	}

	/** Start of a timed part: pass the result to {@link #add}. */
	public static long start() {
		return on ? System.nanoTime() : 0;
	}

	public static void add(String name, long start) {
		if (on && start != 0) COSTS.computeIfAbsent(name, k -> new Cost()).now += System.nanoTime() - start;
	}

	/** Once per frame: folds the last frame into the averages. */
	public static void frame() {
		if (!on) return;
		for (Cost c : COSTS.values()) {
			c.average += (c.now / 1e6 - c.average) * 0.02;
			c.now = 0;
		}
	}

	/** Everything measured, the most expensive first. */
	public static List<Line> lines() {
		List<Line> out = new ArrayList<>();
		COSTS.forEach((name, c) -> out.add(new Line(name, c.average)));
		out.sort(Comparator.comparingDouble(Line::ms).reversed());
		return out;
	}

	public static double total() {
		double sum = 0;
		for (Cost c : COSTS.values()) sum += c.average;
		return sum;
	}
}
