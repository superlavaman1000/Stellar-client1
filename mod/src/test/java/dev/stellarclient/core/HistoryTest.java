package dev.stellarclient.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class HistoryTest {
	@Test
	void undoThenRedo() {
		History<String> h = new History<>(10);
		h.push("a");
		assertEquals("a", h.undo("b"));
		assertEquals("b", h.redo("a"));
	}

	@Test
	void newChangeClearsRedo() {
		History<String> h = new History<>(10);
		h.push("a");
		h.undo("b");
		h.push("c");
		assertFalse(h.canRedo());
	}

	@Test
	void limitDropsOldest() {
		History<Integer> h = new History<>(2);
		h.push(1);
		h.push(2);
		h.push(3);
		assertEquals(3, h.undo(4));
		assertEquals(2, h.undo(3));
		assertNull(h.undo(2));
	}
}
