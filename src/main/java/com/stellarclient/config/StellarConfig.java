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
	public static boolean editorGrid = false;
	/** Each GUI size keeps its own HUD layout (see HudLayouts). */
	public static boolean perResolutionLayouts;
	/** The menu lists rarely used modules too. */
	public static boolean menuShowAll;
	/**
	 * May presets and configs switch the Crystal Optimizer on? Null until the player was asked. Kept here and
	 * not with the module's settings, so nobody else's profile or shared config can answer for them.
	 */
	public static Boolean crystalsAnswer;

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
			if (root.has("modules")) readModules(root.getAsJsonObject("modules"));
			if (root.has("keys")) Keybinds.fromJson(root.getAsJsonObject("keys"));
			if (root.has("active_profile") && !root.get("active_profile").isJsonNull()) Profiles.setActiveName(root.get("active_profile").getAsString());
			if (root.has("editor")) {
				JsonObject editor = root.getAsJsonObject("editor");
				if (editor.has("grid")) editorGrid = editor.get("grid").getAsBoolean();
				if (editor.has("per_resolution")) perResolutionLayouts = editor.get("per_resolution").getAsBoolean();
				if (editor.has("menu_show_all")) menuShowAll = editor.get("menu_show_all").getAsBoolean();
			}
			if (root.has("asked")) {
				JsonObject asked = root.getAsJsonObject("asked");
				if (asked.has("crystal_optimizer")) crystalsAnswer = asked.get("crystal_optimizer").getAsBoolean();
			}
		} catch (Exception e) {
			// Keep the player's file before anything is saved over it: their settings can still be put back from it.
			Path kept = FILE.resolveSibling("stellar.json.unreadable-" + System.currentTimeMillis());
			try {
				Files.copy(FILE, kept);
			} catch (IOException copy) {
				StellarClient.LOGGER.error("Could not keep a copy of {}", FILE, copy);
			}
			StellarClient.LOGGER.error("Could not read {}, using defaults (the file is kept as {})", FILE, kept.getFileName(), e);
		}
		save(); // writes any modules or settings added since the file was created
	}

	/**
	 * Applies a saved set of modules from a profile, config or backup. Modules it doesn't mention are left alone.
	 * What the server you're on forbids stays off, and the Crystal Optimizer only comes on after the player agreed
	 * to it once.
	 */
	public static void applyModules(JsonObject modules) {
		com.stellarclient.data.ServerRules.whileLoading(() -> Modules.PVP_ENGINE.whileLoading(() -> readModules(modules)));
	}

	private static void readModules(JsonObject modules) {
		for (Module module : Modules.all()) {
			if (!modules.has(module.id())) continue;
			// One module that can't be read (another mod failing, a bad value) keeps its defaults; the rest still load.
			try {
				readModule(module, modules.getAsJsonObject(module.id()));
			} catch (RuntimeException e) {
				StellarClient.LOGGER.error("Could not read the settings of {}, keeping its defaults", module.id(), e);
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
		try {
			readBind(module, m);
		} catch (RuntimeException e) {
			StellarClient.LOGGER.error("Could not read the key of {}, keeping its default", module.id(), e);
		}
		if (m.has("settings")) {
			JsonObject settings = m.getAsJsonObject("settings");
			for (Setting<?> setting : module.settings()) {
				JsonElement value = settings.get(setting.id());
				if (value != null) setting.fromJson(value);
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
			if (module == Modules.PVP_ENGINE && Modules.PVP_ENGINE.crystalsPending()) settings.addProperty(Modules.PVP_ENGINE.crystalOptimizer.id(), true);
			m.add("settings", settings);
			modules.add(module.id(), m);
		}
		return modules;
	}

	public static void save() {
		JsonObject modules = modulesToJson();
		// On at start-up counts as a yes, so an open question is saved as off here.
		if (Modules.PVP_ENGINE.crystalsPending()) {
			modules.getAsJsonObject(Modules.PVP_ENGINE.id()).getAsJsonObject("settings").addProperty(Modules.PVP_ENGINE.crystalOptimizer.id(), false);
		}
		JsonObject editor = new JsonObject();
		editor.addProperty("grid", editorGrid);
		editor.addProperty("per_resolution", perResolutionLayouts);
		editor.addProperty("menu_show_all", menuShowAll);

		JsonObject root = new JsonObject();
		root.addProperty("version", 2);
		root.add("modules", modules);
		root.add("editor", editor);
		if (crystalsAnswer != null) {
			JsonObject asked = new JsonObject();
			asked.addProperty("crystal_optimizer", crystalsAnswer);
			root.add("asked", asked);
		}
		root.add("keys", Keybinds.toJson());
		root.addProperty("active_profile", Profiles.active());
		try {
			Files.createDirectories(FILE.getParent());
			// Written next to it and then moved over it, so a crash or full disk mid-save can't leave half a file.
			Path tmp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
			try (Writer writer = Files.newBufferedWriter(tmp)) {
				GSON.toJson(root, writer);
			}
			try {
				Files.move(tmp, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
			} catch (java.nio.file.AtomicMoveNotSupportedException e) {
				Files.move(tmp, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			StellarClient.LOGGER.error("Could not save {}", FILE, e);
		}
	}
}
