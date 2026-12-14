package dev.stellarclient.core;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Root of {@code config/stellarclient/client.json}. Each Stellar instance has its own game directory,
 * so this file is per-instance. Unknown module ids are kept so a newer build's settings survive a downgrade.
 */
public final class StellarConfig {
	public static final int SCHEMA_VERSION = 1;

	public int schemaVersion = SCHEMA_VERSION;
	public Map<String, ModuleConfig> modules = new LinkedHashMap<>();

	public StellarConfig copy() {
		StellarConfig c = new StellarConfig();
		c.schemaVersion = schemaVersion;
		modules.forEach((k, v) -> c.modules.put(k, v.copy()));
		return c;
	}

	void sanitize() {
		if (modules == null) {
			modules = new LinkedHashMap<>();
		}
		modules.values().removeIf(m -> m == null);
		modules.values().forEach(ModuleConfig::sanitize);
	}
}
