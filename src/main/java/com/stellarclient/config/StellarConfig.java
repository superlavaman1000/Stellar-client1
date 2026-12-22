package com.stellarclient.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stellarclient.StellarClient;
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.hud.HudModule;
import com.stellarclient.input.Keybind;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.Setting;
import java.io.IOException;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Saves and loads every module's state at .minecraft/config/stellar.json:
 * enabled, favorite, settings, and for HUD modules their position.
 */
public final class StellarConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar.json");

	/** HUD editor: snap elements to a grid while dragging. */
	public static boolean editorGrid = false;
	/** Each GUI size keeps its own HUD layout (see HudLayouts). */
	public static boolean perResolutionLayouts;
	/** The menu lists rarely used modules too. */
	public static boolean menuShowAll;

	private StellarConfig() {
	}

	public static void load() {
		JsonObject root = SafeFiles.read(FILE, text -> GSON.fromJson(text, JsonObject.class));
		if (root == null) root = new JsonObject();
		try {
			if (root.has("modules")) applyModules(root.getAsJsonObject("modules"));
			if (root.has("keys")) Keybinds.fromJson(root.getAsJsonObject("keys"));
			if (root.has("active_profile") && !root.get("active_profile").isJsonNull()) Profiles.setActiveName(root.get("active_profile").getAsString());
			if (root.has("editor")) {
				JsonObject editor = root.getAsJsonObject("editor");
				if (editor.has("grid")) editorGrid = editor.get("grid").getAsBoolean();
				if (editor.has("per_resolution")) perResolutionLayouts = editor.get("per_resolution").getAsBoolean();
				if (editor.has("menu_show_all")) menuShowAll = editor.get("menu_show_all").getAsBoolean();
			}
		} catch (Exception e) {
			StellarClient.LOGGER.error("Some of {} could not be read", FILE, e);
		}
		save(); // writes any modules or settings added since the file was created
	}

	/** Applies a saved set of modules (from the config file or a profile). Modules it doesn't mention are left alone. */
	public static void applyModules(JsonObject modules) {
		for (Module module : Modules.all()) {
			if (!modules.has(module.id())) continue;
			try {
				readModule(module, modules.getAsJsonObject(module.id()));
			} catch (RuntimeException e) {
				// One bad value (a hand-edited or older file) must not reset every module after it.
				StellarClient.LOGGER.warn("Could not read all settings of {}", module.id(), e);
			}
		}
		Modules.PVP_ENGINE.resync();
	}

	/**
	 * A module's key and mode. Zoom and Freelook keep their key in Minecraft's Controls (options.txt), so only
	 * their mode is read here. Versions before 0.10 stored a raw key code under "keybind" that switched the
	 * module itself; for Zoom and Freelook that clashed with their real key, so it is dropped.
	 */
	private static void readBind(Module module, JsonObject m) {
		Keybind bind = module.bind();
		if (!bind.inControls) {
			if (m.has("key")) {
				bind.setKey(InputConstants.getKey(m.get("key").getAsString()));
			} else if (m.has("keybind") && m.get("keybind").getAsInt() > 0) {
				bind.setKey(com.stellarclient.compat.Keys.KEYBOARD.getOrCreate(m.get("keybind").getAsInt()));
			}
		}
		String mode = m.has("key_mode") ? m.get("key_mode").getAsString()
			: m.has("settings") && m.getAsJsonObject("settings").has("key_mode") ? m.getAsJsonObject("settings").get("key_mode").getAsString() : null;
		if (mode != null) bind.setMode(Keybind.Mode.of(mode));
	}

	private static void readModule(Module module, JsonObject m) {
		if (m.has("enabled")) module.setEnabledQuietly(m.get("enabled").getAsBoolean());
		if (m.has("favorite")) module.favorite = m.get("favorite").getAsBoolean();
		readBind(module, m);
		if (m.has("settings")) {
			JsonObject settings = m.getAsJsonObject("settings");
			for (Setting<?> setting : module.settings()) {
				JsonElement value = settings.get(setting.id());
				if (value == null) continue;
				try {
					setting.fromJson(value);
				} catch (RuntimeException e) {
					StellarClient.LOGGER.warn("Bad value for {} of {}, keeping the usual one", setting.id(), module.id(), e);
				}
			}
			module.migrate(settings);
		}
		if (module instanceof HudModule hud) {
			if (m.has("x")) hud.x = m.get("x").getAsInt();
			if (m.has("y")) hud.y = m.get("y").getAsInt();
			hud.anchorRight = m.has("anchor_right") && m.get("anchor_right").getAsBoolean();
			hud.anchorBottom = m.has("anchor_bottom") && m.get("anchor_bottom").getAsBoolean();
			// Version 0.1 stored right/bottom anchoring as negative numbers.
			if (hud.x < 0) {
				hud.x = -hud.x;
				hud.anchorRight = true;
			}
			if (hud.y < 0) {
				hud.y = -hud.y;
				hud.anchorBottom = true;
			}
		}
	}

	/** Every module's state as JSON: what the config file and profiles store. */
	public static JsonObject modulesToJson() {
		JsonObject modules = new JsonObject();
		for (Module module : Modules.all()) {
			JsonObject m = new JsonObject();
			m.addProperty("enabled", Keybinds.savedState(module));
			m.addProperty("favorite", module.favorite);
			Keybind bind = module.bind();
			if (!bind.inControls && !bind.unbound()) m.addProperty("key", bind.key().getName());
			if (bind.modes().size() > 1) m.addProperty("key_mode", bind.mode().label);
			if (module instanceof HudModule hud) {
				m.addProperty("x", hud.x);
				m.addProperty("y", hud.y);
				m.addProperty("anchor_right", hud.anchorRight);
				m.addProperty("anchor_bottom", hud.anchorBottom);
			}
			JsonObject settings = new JsonObject();
			for (Setting<?> setting : module.settings()) settings.add(setting.id(), setting.toJson());
			m.add("settings", settings);
			modules.add(module.id(), m);
		}
		return modules;
	}

	public static void save() {
		JsonObject modules = modulesToJson();
		JsonObject editor = new JsonObject();
		editor.addProperty("grid", editorGrid);
		editor.addProperty("per_resolution", perResolutionLayouts);
		editor.addProperty("menu_show_all", menuShowAll);

		JsonObject root = new JsonObject();
		root.addProperty("version", 2);
		root.add("modules", modules);
		root.add("editor", editor);
		root.add("keys", Keybinds.toJson());
		root.addProperty("active_profile", Profiles.active());
		try {
			SafeFiles.write(FILE, GSON.toJson(root));
		} catch (IOException e) {
			StellarClient.LOGGER.error("Could not save {}", FILE, e);
		}
	}
}
