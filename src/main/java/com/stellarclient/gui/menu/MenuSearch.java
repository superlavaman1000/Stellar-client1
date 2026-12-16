package com.stellarclient.gui.menu;

import com.stellarclient.module.Module;
import com.stellarclient.module.ModuleGroups;
import com.stellarclient.setting.Setting;
import java.util.Locale;

/**
 * Forgiving search for the Right Shift menu. It matches module names first, then word starts,
 * initials ("ts" finds Toggle Sprint), aliases, letters inside the name, setting names, the description
 * and the group a module sits in, and ranks results in that order.
 */
public final class MenuSearch {
	/** How a module matched: score (higher is better), where in the name, and the setting it matched by. */
	public record Match(int score, int nameStart, int nameLength, String setting) {
		public boolean hit() {
			return score > 0;
		}
	}

	public static final Match NONE = new Match(0, -1, 0, null);

	private MenuSearch() {
	}

	public static Match match(Module m, String rawQuery) {
		String q = rawQuery.toLowerCase(Locale.ROOT).trim();
		if (q.isEmpty()) return new Match(1, -1, 0, null);
		String name = m.name().toLowerCase(Locale.ROOT);

		if (name.equals(q)) return new Match(100, 0, q.length(), null);
		if (name.startsWith(q)) return new Match(90, 0, q.length(), null);
		int word = wordStart(name, q);
		if (word >= 0) return new Match(80, word, q.length(), null);
		// Initials and alias words beat letters found mid-word ("ts" is Toggle Sprint, not "effecTS").
		if (q.length() >= 2 && initials(name).startsWith(q)) return new Match(76, -1, 0, null);
		String alias = ModuleGroups.aliases(m);
		if (!alias.isEmpty() && (" " + alias).contains(" " + q)) return new Match(74, -1, 0, null);
		int at = name.indexOf(q);
		if (at >= 0) return new Match(70, at, q.length(), null);
		if (!alias.isEmpty() && alias.contains(q)) return new Match(55, -1, 0, null);
		for (Setting<?> s : m.settings()) {
			if (s.name().toLowerCase(Locale.ROOT).contains(q)) return new Match(45, -1, 0, s.name());
		}
		if (m.description().toLowerCase(Locale.ROOT).contains(q)) return new Match(40, -1, 0, null);
		ModuleGroups.Group group = ModuleGroups.groupOf(m);
		if (group != null && group.name().toLowerCase(Locale.ROOT).contains(q)) return new Match(35, -1, 0, null);

		// Several words: every word has to appear somewhere.
		if (q.indexOf(' ') > 0) {
			StringBuilder sb = new StringBuilder(name).append(' ').append(alias).append(' ')
					.append(m.description().toLowerCase(Locale.ROOT)).append(' ').append(m.id());
			if (group != null) sb.append(' ').append(group.name().toLowerCase(Locale.ROOT));
			for (Setting<?> s : m.settings()) sb.append(' ').append(s.name().toLowerCase(Locale.ROOT));
			String all = sb.toString();
			boolean every = true;
			for (String part : q.split("\\s+")) every &= all.contains(part);
			if (every) return new Match(30, -1, 0, null);
		}
		// Letters in order with gaps ("crshr" finds Crosshair), for longer queries only.
		if (q.length() >= 3 && subsequence(name, q)) return new Match(20, -1, 0, null);
		return NONE;
	}

	/** Index of a word in name that starts with q, or -1. */
	private static int wordStart(String name, String q) {
		for (int i = 1; i < name.length(); i++) {
			char before = name.charAt(i - 1);
			if ((before == ' ' || before == '-' || before == '&') && name.startsWith(q, i)) return i;
		}
		return -1;
	}

	private static String initials(String name) {
		StringBuilder sb = new StringBuilder();
		for (String part : name.split("[\\s&-]+")) if (!part.isEmpty()) sb.append(part.charAt(0));
		return sb.toString();
	}

	private static boolean subsequence(String text, String q) {
		int j = 0;
		for (int i = 0; i < text.length() && j < q.length(); i++) if (text.charAt(i) == q.charAt(j)) j++;
		return j == q.length();
	}
}
