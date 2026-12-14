package dev.stellarclient.input;

import dev.stellarclient.core.CpsCounter;

/** Local click statistics fed by the mouse and keyboard mixins. Render thread only. */
public final class InputStats {
	public static final CpsCounter LEFT = new CpsCounter();
	public static final CpsCounter RIGHT = new CpsCounter();

	private InputStats() {
	}

	public static long now() {
		return System.nanoTime() / 1_000_000L;
	}

	public static void reset() {
		LEFT.reset();
		RIGHT.reset();
	}
}
