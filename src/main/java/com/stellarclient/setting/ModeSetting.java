package com.stellarclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;

/** One choice out of a fixed list, e.g. a crosshair style. Clicking it in the menu cycles through the options. */
public class ModeSetting extends Setting<String> {
	private final List<String> options;

	public ModeSetting(String id, String name, String defaultValue, String... options) {
		super(id, name, defaultValue);
		this.options = List.of(options);
	}

	public List<String> options() {
		return options;
	}

	public boolean is(String option) {
		return get().equals(option);
	}

	public void cycle(int direction) {
		int i = options.indexOf(get());
		set(options.get(Math.floorMod(i + direction, options.size())));
	}

	@Override
	public void set(String value) {
		if (options.contains(value)) super.set(value);
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(get());
	}

	@Override
	public void fromJson(JsonElement json) {
		if (json.isJsonPrimitive()) set(json.getAsString());
	}
}
