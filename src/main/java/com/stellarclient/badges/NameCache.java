package com.stellarclient.badges;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;

/**
 * Remembers what was made of a player's name, so a name tag or tab list row is only put together again when
 * something about it changed. Vanilla makes a new, equal name every frame, so names are compared by content.
 * Two results per player: the name tag and the tab list row often show a different name. Client thread only.
 */
public final class NameCache<T> {
	private static final int MAX = 1000;

	private static final class Row {
		Component name, otherName;
		Object look, otherLook;
		Object result, otherResult;
	}

	private final Map<UUID, Row> rows = new HashMap<>();

	/**
	 * What was remembered for this name, or null. {@code look} stands for everything else the result was made
	 * from: a new object whenever any of that changes.
	 */
	@SuppressWarnings("unchecked")
	public T get(UUID player, Component name, Object look) {
		Row r = rows.get(player);
		if (r == null) return null;
		if (r.look == look && name.equals(r.name)) return (T) r.result;
		if (r.otherLook == look && name.equals(r.otherName)) return (T) r.otherResult;
		return null;
	}

	public void put(UUID player, Component name, Object look, T result) {
		Row r = rows.get(player);
		if (r == null) {
			// Enough for a full tab list; past that, start over rather than keep everyone ever seen.
			if (rows.size() >= MAX) rows.clear();
			rows.put(player, r = new Row());
		}
		r.otherName = r.name;
		r.otherLook = r.look;
		r.otherResult = r.result;
		r.name = name;
		r.look = look;
		r.result = result;
	}
}
