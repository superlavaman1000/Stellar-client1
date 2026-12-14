package com.stellarclient.hud;

/**
 * Estimates the server's ticks per second from its time updates: the game clock it reports
 * against how much real time passed between two updates.
 */
public final class TpsTracker {
	private static long lastGameTime = -1;
	private static long lastNanos;
	private static double tps = -1;
	private static long lastUpdate;

	private TpsTracker() {
	}

	/** Called (on the main thread) for every time update from the server. */
	public static void onTime(long gameTime) {
		long now = System.nanoTime();
		if (lastGameTime >= 0) {
			double seconds = (now - lastNanos) / 1e9;
			long ticks = gameTime - lastGameTime;
			// Ignore bursts (packets batched together) and clock jumps (/time set).
			if (seconds >= 0.5 && ticks > 0 && ticks < 2000) {
				double sample = Math.min(20, ticks / seconds);
				tps = tps < 0 ? sample : tps * 0.7 + sample * 0.3;
				lastUpdate = System.currentTimeMillis();
			} else if (seconds < 0.5) {
				return; // keep the older reference point
			}
		}
		lastGameTime = gameTime;
		lastNanos = now;
	}

	/** The estimate, or -1 if there is none (yet, or for a while). */
	public static double tps() {
		return System.currentTimeMillis() - lastUpdate > 10_000 ? -1 : tps;
	}

	public static void reset() {
		lastGameTime = -1;
		tps = -1;
	}
}
