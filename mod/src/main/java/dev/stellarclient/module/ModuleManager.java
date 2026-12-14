package dev.stellarclient.module;

import dev.stellarclient.core.ConfigStore;
import dev.stellarclient.core.ModuleConfig;
import dev.stellarclient.core.StellarConfig;
import java.util.List;
import java.util.Optional;

/** Owns the module list and the live config, and binds each module to its config entry. */
public final class ModuleManager {
	private final ConfigStore store;
	private final List<HudModule> modules;
	private StellarConfig config = new StellarConfig();

	public ModuleManager(ConfigStore store, List<HudModule> modules) {
		this.store = store;
		this.modules = List.copyOf(modules);
	}

	public void load() {
		config = store.load();
		bindAll();
	}

	private void bindAll() {
		for (HudModule m : modules) {
			ModuleConfig mc = config.modules.get(m.id);
			if (mc == null) {
				mc = defaults(m);
				config.modules.put(m.id, mc);
			}
			m.bind(mc);
		}
	}

	public static ModuleConfig defaults(HudModule m) {
		ModuleConfig mc = new ModuleConfig();
		mc.enabled = m.enabledByDefault();
		mc.layout = m.defaultLayout();
		return mc;
	}

	/** Restores defaults for settings and position. Keeps enabled and favourite, which the user chose separately. */
	public void reset(HudModule m) {
		ModuleConfig fresh = defaults(m);
		fresh.enabled = m.config().enabled;
		fresh.favorite = m.config().favorite;
		config.modules.put(m.id, fresh);
		m.bind(fresh);
	}

	public List<HudModule> all() {
		return modules;
	}

	public Optional<HudModule> byId(String id) {
		return modules.stream().filter(m -> m.id.equals(id)).findFirst();
	}

	public StellarConfig snapshot() {
		return config.copy();
	}

	public void restore(StellarConfig snapshot) {
		config = snapshot.copy();
		bindAll();
	}

	public void save() {
		store.saveAsync(config);
	}

	public ConfigStore store() {
		return store;
	}
}
