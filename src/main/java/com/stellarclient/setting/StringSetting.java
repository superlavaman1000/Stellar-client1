package com.stellarclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** A piece of free text, e.g. the name of a folder. Screens that use one give it its own control. */
public class StringSetting extends Setting<String> {
	public StringSetting(String id, String name, String defaultValue) {
		super(id, name, defaultValue);
	}

	@Override
	public void set(String value) {
		super.set(value == null ? "" : value);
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
