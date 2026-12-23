package com.stellarclient.streamer;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Replaces your name and other players' names in text, as whole words in any case. Made once for a set of
 * names: ordinary names are looked up word by word, and only names with other characters in them (some servers
 * list those) need a regular expression. Plain Java, no game classes.
 */
final class NameHider {
	private final Map<String, String> aliases = new HashMap<>();
	private final Pattern oddMine, oddOthers;
	private final String mine, other;

	/** {@code me} becomes {@code mine}, everyone in {@code others} becomes {@code other}. */
	NameHider(String me, String mine, List<String> others, String other) {
		this.mine = mine;
		this.other = other;
		StringBuilder odd = new StringBuilder();
		for (String name : others) {
			if (name == null || name.isEmpty() || name.equalsIgnoreCase(me)) continue;
			if (plain(name)) aliases.put(name.toLowerCase(Locale.ROOT), other);
			else odd.append(odd.isEmpty() ? "" : "|").append(Pattern.quote(name));
		}
		oddOthers = odd.isEmpty() ? null : wholeWords(odd.toString());
		boolean any = me != null && !me.isEmpty();
		if (any && plain(me)) aliases.put(me.toLowerCase(Locale.ROOT), mine);
		oddMine = any && !plain(me) ? wholeWords(Pattern.quote(me)) : null;
	}

	private static Pattern wholeWords(String names) {
		return Pattern.compile("(?i)(?<![A-Za-z0-9_])(?:" + names + ")(?![A-Za-z0-9_])");
	}

	private static boolean nameChar(char c) {
		return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_';
	}

	private static boolean plain(String name) {
		for (int i = 0; i < name.length(); i++) if (!nameChar(name.charAt(i))) return false;
		return true;
	}

	String hide(String text) {
		String out = oddMine == null ? text : oddMine.matcher(text).replaceAll(mine);
		out = hideWords(out);
		return oddOthers == null ? out : oddOthers.matcher(out).replaceAll(other);
	}

	private String hideWords(String text) {
		if (aliases.isEmpty()) return text;
		StringBuilder out = null;
		int copied = 0, i = 0, n = text.length();
		while (i < n) {
			if (!nameChar(text.charAt(i))) {
				i++;
				continue;
			}
			int start = i;
			while (i < n && nameChar(text.charAt(i))) i++;
			String alias = aliases.get(text.substring(start, i).toLowerCase(Locale.ROOT));
			if (alias == null) continue;
			if (out == null) out = new StringBuilder(n);
			out.append(text, copied, start).append(alias);
			copied = i;
		}
		return out == null ? text : out.append(text, copied, n).toString();
	}
}
