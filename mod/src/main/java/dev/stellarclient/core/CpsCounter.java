package dev.stellarclient.core;

/**
 * Counts clicks per second over a rolling one-second window.
 *
 * <p>Call {@link #press(long)} once per press transition (button down, never on repeat or release).
 * A press counts while {@code now - pressTime < 1000 ms}; a press exactly 1000 ms old has left the
 * window. Storage is a fixed ring buffer, so memory stays bounded no matter how long a session runs.
 */
public final class CpsCounter {
	public static final long WINDOW_MS = 1000L;

	private final long[] times;
	private int head;
	private int size;

	public CpsCounter() {
		this(64);
	}

	public CpsCounter(int capacity) {
		if (capacity < 1) {
			throw new IllegalArgumentException("capacity must be positive");
		}
		this.times = new long[capacity];
	}

	public void press(long nowMs) {
		times[head] = nowMs;
		head = (head + 1) % times.length;
		if (size < times.length) {
			size++;
		}
	}

	/** Presses inside the window ending at {@code nowMs}. Capped at the buffer capacity. */
	public int cps(long nowMs) {
		int count = 0;
		for (int i = 0; i < size; i++) {
			long t = times[Math.floorMod(head - 1 - i, times.length)];
			long age = nowMs - t;
			if (age >= WINDOW_MS) {
				break; // newest-first, so everything older is outside too
			}
			if (age >= 0) {
				count++;
			}
		}
		return count;
	}

	public int capacity() {
		return times.length;
	}

	public void reset() {
		head = 0;
		size = 0;
	}
}
