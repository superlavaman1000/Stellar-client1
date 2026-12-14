package dev.stellarclient.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Persisted state of one module. Setting values are stored as strings and parsed by their schema. */
public final class ModuleConfig {
	public boolean enabled;
	public boolean favorite;
	public Map<String, String> settings = new LinkedHashMap<>();
	public WidgetLayout layout = new WidgetLayout();

	public ModuleConfig copy() {
		ModuleConfig c = new ModuleConfig();
		c.enabled = enabled;
		c.favorite = favorite;
		c.settings = new LinkedHashMap<>(settings);
		c.layout = layout.copy();
		return c;
	}

	void sanitize() {
		if (settings == null) {
			settings = new LinkedHashMap<>();
		}
		settings.values().removeIf(v -> v == null);
		if (layout == null) {
			layout = new WidgetLayout();
		}
		layout.sanitize();
	}
}
