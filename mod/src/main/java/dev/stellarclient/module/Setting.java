package dev.stellarclient.module;

import java.util.List;

/** One entry of a module's settings schema. Values are persisted as strings. */
public final class Setting {
	public enum Type { BOOL, CHOICE, INT }

	public final String id;
	public final String label;
	public final Type type;
	public final String defaultValue;
	public final List<String> choices;
	public final List<String> choiceLabels;
	public final int min;
	public final int max;
	public final int step;
	public final String unit;

	private Setting(String id, String label, Type type, String def, List<String> choices, List<String> choiceLabels,
			int min, int max, int step, String unit) {
		this.id = id;
		this.label = label;
		this.type = type;
		this.defaultValue = def;
		this.choices = choices;
		this.choiceLabels = choiceLabels;
		this.min = min;
		this.max = max;
		this.step = step;
		this.unit = unit;
	}

	public static Setting bool(String id, String label, boolean def) {
		return new Setting(id, label, Type.BOOL, Boolean.toString(def), List.of(), List.of(), 0, 0, 0, "");
	}

	/** {@code options} alternates value, label, value, label... */
	public static Setting choice(String id, String label, String def, String... options) {
		List<String> values = new java.util.ArrayList<>();
		List<String> labels = new java.util.ArrayList<>();
		for (int i = 0; i + 1 < options.length; i += 2) {
			values.add(options[i]);
			labels.add(options[i + 1]);
		}
		return new Setting(id, label, Type.CHOICE, def, List.copyOf(values), List.copyOf(labels), 0, 0, 0, "");
	}

	public static Setting integer(String id, String label, int def, int min, int max, int step, String unit) {
		return new Setting(id, label, Type.INT, Integer.toString(def), List.of(), List.of(), min, max, step, unit);
	}

	/** Coerces a stored value into range; unknown or malformed values fall back to the default. */
	public String normalize(String raw) {
		if (raw == null) {
			return defaultValue;
		}
		return switch (type) {
			case BOOL -> raw.equals("true") || raw.equals("false") ? raw : defaultValue;
			case CHOICE -> choices.contains(raw) ? raw : defaultValue;
			case INT -> {
				try {
					yield Integer.toString(Math.max(min, Math.min(max, Integer.parseInt(raw.trim()))));
				} catch (NumberFormatException e) {
					yield defaultValue;
				}
			}
		};
	}

	public String display(String value) {
		return switch (type) {
			case BOOL -> value.equals("true") ? "On" : "Off";
			case CHOICE -> choiceLabels.get(Math.max(0, choices.indexOf(value)));
			case INT -> value + unit;
		};
	}

	/** Next value for a click: toggles, cycles, or steps by {@code direction}. */
	public String step(String value, int direction) {
		return switch (type) {
			case BOOL -> value.equals("true") ? "false" : "true";
			case CHOICE -> choices.get(Math.floorMod(choices.indexOf(value) + direction, choices.size()));
			case INT -> normalize(Integer.toString(Integer.parseInt(value) + direction * step));
		};
	}
}
