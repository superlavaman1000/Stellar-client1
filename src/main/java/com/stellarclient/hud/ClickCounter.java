package com.stellarclient.hud;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.KeyMapping;

/**
 * Counts clicks per second for one key binding (attack or use).
 *
 * It is polled every rendered frame and records a click on each press, so it follows
 * whatever button the player has bound, not only the physical left/right mouse buttons.
 */
public final class ClickCounter {
	private final Deque<Long> clicks = new ArrayDeque<>();
	private boolean wasDown;
	/** Every press since the game started. */
	private long total;

	public void update(KeyMapping key) {
		boolean down = key.isDown();
		long now = System.currentTimeMillis();
		if (down && !wasDown) {
			clicks.addLast(now);
			total++;
		}
		wasDown = down;
		while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000L) {
			clicks.removeFirst();
		}
	}

	public long total() {
		return total;
	}

	public int cps() {
		return clicks.size();
	}
}
