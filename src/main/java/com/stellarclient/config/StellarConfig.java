package com.stellarclient.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stellarclient.StellarClient;
import com.stellarclient.hud.HudModule;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.Setting;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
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
	public static boolean editorGrid = true;
	/** Each GUI size keeps its own HUD layout (see HudLayouts). */
	public static boolean perResolutionLayouts;
	/** The menu lists rarely used modules too. */
	public static boolean menuShowAll;

	private StellarConfig() {
	}

	public static void load() {
		if (!Files.exists(FILE)) {
			save();
			return;
		}
		try (Reader reader = Files.newBufferedReader(FILE)) {
			JsonObject root = GSON.fromJson(reader, JsonObject.class);
			if (root == null) root = new JsonObject();
			if (root.has("modules")) applyModules(root.getAsJsonObject("modules"));
			if (root.has("active_profile") && !root.get("active_profile").isJsonNull()) Profiles.setActiveName(root.get("active_profile").getAsString());
			if (root.has("editor")) {
				JsonObject editor = root.getAsJsonObject("editor");
				if (editor.has("grid")) editorGrid = editor.get("grid").getAsBoolean();
				if (editor.has("per_resolution")) perResolutionLayouts = editor.get("per_resolution").getAsBoolean();
				if (editor.has("menu_show_all")) menuShowAll = editor.get("menu_show_all").getAsBoolean();
			}
		} catch (Exception e) {
			StellarClient.LOGGER.error("Could not read {}, using defaults", FILE, e);
		}
		save(); // writes any modules or settings added since the file was created
	}

	/** Applies a saved set of modules (from the config file or a profile). Modules it doesn't mention are left alone. */
	public static void applyModules(JsonObject modules) {
		for (Module module : Modules.all()) {
			if (modules.has(module.id())) readModule(module, modules.getAsJsonObject(module.id()));
		}
	}

	private static void readModule(Module module, JsonObject m) {
		if (m.has("enabled")) module.setEnabledQuietly(m.get("enabled").getAsBoolean());
		if (m.has("favorite")) module.favorite = m.get("favorite").getAsBoolean();
		if (m.has("keybind")) module.keybind = m.get("keybind").getAsInt();
		if (m.has("settings")) {
			JsonObject settings = m.getAsJsonObject("settings");
			for (Setting<?> setting : module.settings()) {
				JsonElement value = settings.get(setting.id());
				if (value != null) setting.fromJson(value);
			}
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
			m.addProperty("enabled", module.enabled);
			m.addProperty("favorite", module.favorite);
			if (module.keybind != Module.NO_KEY) m.addProperty("keybind", module.keybind);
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
		root.addProperty("active_profile", Profiles.active());
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(FILE)) {
				GSON.toJson(root, writer);
			}
		} catch (IOException e) {
			StellarClient.LOGGER.error("Could not save {}", FILE, e);
		}
	}
}
