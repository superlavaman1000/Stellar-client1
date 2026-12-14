package com.stellarclient.module;

import com.stellarclient.setting.Setting;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A Stellar feature that can be switched on and off and configured from the Right Shift menu. */
public abstract class Module {
	private final String id;
	private final String name;
	private final String description;
	private final Category category;
	private final boolean enabledByDefault;
	private final List<Setting<?>> settings = new ArrayList<>();

	public boolean enabled;
	public boolean favorite;

	protected Module(String id, String name, String description, Category category, boolean enabledByDefault) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.category = category;
		this.enabledByDefault = enabledByDefault;
		this.enabled = enabledByDefault;
	}

	protected <S extends Setting<?>> S add(S setting) {
		settings.add(setting);
		return setting;
	}

	public String id() {
		return id;
	}

	public String name() {
		return name;
	}

	public String description() {
		return description;
	}

	public Category category() {
		return category;
	}

	public List<Setting<?>> settings() {
		return Collections.unmodifiableList(settings);
	}

	public void toggle() {
		enabled = !enabled;
	}

	/** Restores this module's defaults. Favorites are kept. */
	public void resetToDefaults() {
		enabled = enabledByDefault;
		settings.forEach(Setting::reset);
	}
}
