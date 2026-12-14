package dev.stellarclient.core;

import java.util.ArrayDeque;
import java.util.Deque;

/** Bounded undo/redo stack of immutable snapshots. */
public final class History<T> {
	private final int limit;
	private final Deque<T> undo = new ArrayDeque<>();
	private final Deque<T> redo = new ArrayDeque<>();

	public History(int limit) {
		this.limit = limit;
	}

	/** Records the state before a change. Clears redo. */
	public void push(T before) {
		undo.push(before);
		while (undo.size() > limit) {
			undo.removeLast();
		}
		redo.clear();
	}

	public boolean canUndo() {
		return !undo.isEmpty();
	}

	public boolean canRedo() {
		return !redo.isEmpty();
	}

	/** Returns the state to restore, or null. {@code current} goes onto the redo stack. */
	public T undo(T current) {
		if (undo.isEmpty()) {
			return null;
		}
		redo.push(current);
		return undo.pop();
	}

	public T redo(T current) {
		if (redo.isEmpty()) {
			return null;
		}
		undo.push(current);
		return redo.pop();
	}

	public void clear() {
		undo.clear();
		redo.clear();
	}
}
