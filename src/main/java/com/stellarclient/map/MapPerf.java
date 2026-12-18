package com.stellarclient.map;

import java.util.Locale;

/**
 * Cheap timers around the map's work, so a change to the map can be measured: how long the game thread
 * spends scanning chunks each tick and drawing the minimap and world map each frame, and how long the
 * background worker spends shading tiles. Two System.nanoTime() calls per measured section.
 */
public final class MapPerf {
	/** One timed section: total time, how often, and the slowest single run. */
	public static final class Timer {
		private final String name;
		private volatile long totalNs, count, worstNs;

		Timer(String name) {
			this.name = name;
		}

		public void add(long ns) {
			totalNs += ns;
			count++;
			if (ns > worstNs) worstNs = ns;
		}

		public long count() {
			return count;
		}

		public double averageMicros() {
			return count == 0 ? 0 : totalNs / 1000.0 / count;
		}

		public double worstMicros() {
			return worstNs / 1000.0;
		}

		void reset() {
			totalNs = count = worstNs = 0;
		}

		@Override
		public String toString() {
			return String.format(Locale.ROOT, "%s avg %.1f us, worst %.1f us, n=%d", name, averageMicros(), worstMicros(), count);
		}
	}

	/** Game thread: one tick of the chunk scanner. */
	public static final Timer SCAN_TICK = new Timer("scan tick");
	/** Game thread: one frame of the minimap. */
	public static final Timer MINIMAP_FRAME = new Timer("minimap frame");
	/** Game thread: one frame of the world map's terrain. */
	public static final Timer WORLDMAP_FRAME = new Timer("world map frame");
	/** Worker thread: shading one tile. */
	public static final Timer TILE = new Timer("tile (worker)");

	private MapPerf() {
	}

	public static void reset() {
		SCAN_TICK.reset();
		MINIMAP_FRAME.reset();
		WORLDMAP_FRAME.reset();
		TILE.reset();
	}

	public static String report() {
		return SCAN_TICK + " | " + MINIMAP_FRAME + " | " + WORLDMAP_FRAME + " | " + TILE;
	}
}
