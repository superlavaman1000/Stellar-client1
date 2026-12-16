package com.stellarclient.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;

/**
 * A list of short texts (Auto GG's end-of-game patterns, for example). Edited on the module's own screen,
 * so the settings page has no row for it; it is saved with the module like every other setting.
 */
public class StringListSetting extends Setting<List<String>> {
	private final List<String> defaults;

	public StringListSetting(String id, String name, List<String> defaultValue) {
		super(id, name, new ArrayList<>(defaultValue));
		this.defaults = List.copyOf(defaultValue);
	}

	public List<String> defaults() {
		return defaults;
	}

	@Override
	public void set(List<String> value) {
		super.set(new ArrayList<>(value));
	}

	@Override
	public void reset() {
		set(defaults);
	}

	@Override
	public JsonElement toJson() {
		JsonArray a = new JsonArray();
		for (String s : get()) a.add(s);
		return a;
	}

	@Override
	public void fromJson(JsonElement json) {
		if (!json.isJsonArray()) return;
		List<String> out = new ArrayList<>();
		for (JsonElement e : json.getAsJsonArray()) if (e.isJsonPrimitive()) out.add(e.getAsString());
		set(out);
	}
}
