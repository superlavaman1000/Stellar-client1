package com.stellarclient.input;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.StellarClient;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.input.Keybind.Mode;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.social.Notifications;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Stellar's keybinds: the actions in Controls, every module's own key, and the code that runs them. */
public final class Keybinds {
	/** "Stellar Client" in Controls. */
	//? if <1.21.2 {
	/*public static final String CATEGORY = "key.category.stellar.main";
	*///?} elif =1.21.6 {
	/*public static final String CATEGORY = com.stellarclient.compat.KeyCategory.register(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "main"));
	*///?} else
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "main"));
	/** Module keys; never listed in Controls, only used to group them in Stellar's own Keybinds page. */
	//? if <1.21.2 {
	/*public static final String MODULES = "key.category.stellar.modules";
	*///?} elif =1.21.6 {
	/*public static final String MODULES = com.stellarclient.compat.KeyCategory.register(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "modules"));
	*///?} else
	public static final KeyMapping.Category MODULES = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "modules"));

	/** Stellar actions in Controls whose behaviour can be chosen (keyed by mapping name). */
	private static final Map<String, Keybind> ACTIONS = new LinkedHashMap<>();
	/** Modules held on by a Hold key, with the state to restore on release. */
	private static final Map<Module, Boolean> HOLDING = new HashMap<>();

	public static final KeyMapping MENU = controls("key.stellar.menu", InputConstants.KEY_RSHIFT);
	public static final KeyMapping SOCIAL = controls("key.stellar.social", InputConstants.KEY_O);
	public static final KeyMapping ORBIT = controls("key.stellar.orbit", InputConstants.KEY_Z);
	public static final KeyMapping MAP = controls("key.stellar.world_map", InputConstants.KEY_M);
	public static final KeyMapping MINIMAP_ZOOM_IN = controls("key.stellar.minimap_zoom_in", InputConstants.KEY_EQUALS);
	public static final KeyMapping MINIMAP_ZOOM_OUT = controls("key.stellar.minimap_zoom_out", InputConstants.KEY_MINUS);
	/** Orbit: hold the key and let go to choose, or press it once and click to choose. */
	public static final Keybind ORBIT_BIND = action(ORBIT, m -> m == Mode.HOLD ? "let go to choose" : "press, then click to choose", Mode.HOLD, Mode.TOGGLE);

	private Keybinds() {
	}

	/** A key listed in Controls under Stellar Client (register it with KeyMappingHelper). */
	public static KeyMapping controls(String name, int defaultKey) {
		return new KeyMapping(name, com.stellarclient.compat.Keys.KEYBOARD, defaultKey, CATEGORY);
	}

	/** A module's own key: unbound by default and kept out of Controls. */
	public static KeyMapping moduleMapping(String moduleId) {
		return new KeyMapping("stellar.module." + moduleId, com.stellarclient.compat.Keys.KEYBOARD, InputConstants.UNKNOWN.getValue(), MODULES);
	}

	/** Gives a Controls action a choice of modes (Orbit: hold or toggle). */
	public static Keybind action(KeyMapping mapping, java.util.function.Function<Mode, String> hint, Mode... modes) {
		Keybind bind = new Keybind(mapping, true, hint, modes);
		ACTIONS.put(mapping.getName(), bind);
		return bind;
	}

	/** The Keybind for a Controls mapping, if Stellar gives it modes (null otherwise). */
	public static Keybind actionFor(KeyMapping mapping) {
		if (ACTIONS.containsKey(mapping.getName())) return ACTIONS.get(mapping.getName());
		for (Module m : Modules.all()) {
			if (m.handlesOwnKey() && m.bind().mapping == mapping) return m.bind();
		}
		return null;
	}

	/** Every module whose key can be set, in menu order. */
	public static List<Module> bindableModules() {
		List<Module> out = new ArrayList<>();
		for (Module m : Modules.all()) if (!m.handlesOwnKey()) out.add(m);
		return out;
	}

	/** Every mapping a key can clash with: Minecraft's Controls plus Stellar's module keys. */
	public static KeyMapping[] allMappings(Minecraft mc) {
		List<KeyMapping> all = new ArrayList<>(List.of(mc.options.keyMappings));
		for (Module m : bindableModules()) all.add(m.bind().mapping);
		return all.toArray(KeyMapping[]::new);
	}

	/** Names of the other binds on the same key ("Hotbar Slot 1", "Fullbright"...). */
	public static List<String> conflicts(Minecraft mc, KeyMapping mapping) {
		List<String> out = new ArrayList<>();
		if (mapping.isUnbound()) return out;
		for (KeyMapping other : allMappings(mc)) {
			if (other == mapping || other.getCategory() == KeyMapping.Category.DEBUG || !mapping.same(other)) continue;
			// Like vanilla: two keys both still on their defaults (Zoom on C, Save Toolbar on C) are not a clash.
			if (other.isDefault() && mapping.isDefault()) continue;
			out.add(displayName(other));
		}
		return out;
	}

	/** A friendly name for any mapping, module keys included. */
	public static String displayName(KeyMapping mapping) {
		String name = mapping.getName();
		if (name.startsWith("stellar.module.")) {
			Module m = Modules.byId(name.substring("stellar.module.".length()));
			if (m != null) return m.name();
		}
		return Component.translatable(name).getString();
	}

	// ---------- running module keys ----------

	public static void tick(Minecraft mc) {
		boolean changed = false;
		for (Module module : bindableModules()) {
			Keybind bind = module.bind();
			KeyMapping key = bind.mapping;
			switch (bind.mode()) {
				case TOGGLE -> {
					while (key.consumeClick()) {
						module.toggle();
						changed = true;
						Notifications.toast(module.name(), module.enabled ? "On" : "Off", module.enabled ? 0xFF4ADE80 : 0xFFF87171);
					}
				}
				case HOLD -> {
					while (key.consumeClick()) {
						// Hold reads isDown; just drop the counted presses.
					}
					boolean down = key.isDown() && mc.gui.screen() == null;
					if (down && !HOLDING.containsKey(module)) {
						HOLDING.put(module, module.enabled);
						module.setEnabled(true);
					} else if (!down && HOLDING.containsKey(module)) {
						module.setEnabled(HOLDING.remove(module));
					}
				}
				case PRESS -> {
					while (key.consumeClick()) {
						if (mc.gui.screen() != null) continue;
						Screen own = module.screen(null);
						mc.gui.setScreen(own != null ? own : new StellarMenuScreen(module));
					}
				}
			}
		}
		if (changed) StellarConfig.save();
	}

	/** The real on/off state of a module, ignoring a Hold key that is down right now (what the config saves). */
	public static boolean savedState(Module module) {
		Boolean suspended = com.stellarclient.data.ServerRules.savedState(module);
		if (suspended != null) return suspended;
		Boolean before = HOLDING.get(module);
		return before != null ? before : module.enabled;
	}

	// ---------- saving the modes of Controls actions ----------

	public static JsonObject toJson() {
		JsonObject o = new JsonObject();
		ACTIONS.forEach((name, bind) -> o.addProperty(name, bind.mode().label));
		return o;
	}

	public static void fromJson(JsonObject o) {
		ACTIONS.forEach((name, bind) -> {
			if (o.has(name)) bind.setMode(Mode.of(o.get(name).getAsString()));
		});
	}
}
