package com.stellarclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import java.util.function.Supplier;

/**
 * A button on a module's settings page ("Choose a picture", "Open folder"). It holds no value, so it is never
 * saved: modules list it in {@link com.stellarclient.module.Module#pageSettings()} only, not as a setting.
 */
public class ActionSetting extends Setting<String> {
	private final Supplier<String> label;
	private final Runnable action;

	/** @param name the row's name; @param label the button's text (read each time the page is built) */
	public ActionSetting(String id, String name, Supplier<String> label, Runnable action) {
		super(id, name, "");
		this.label = label;
		this.action = action;
	}

	public String label() {
		return label.get();
	}

	public void run() {
		action.run();
	}

	@Override
	public JsonElement toJson() {
		return JsonNull.INSTANCE;
	}

	@Override
	public void fromJson(JsonElement json) {
	}
}
