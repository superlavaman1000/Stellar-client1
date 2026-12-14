package com.stellarclient.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.stellarclient.StellarClient;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.StellarHud;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Saves and loads HUD settings at .minecraft/config/stellar.json.
 *
 * Each module has "enabled", "x" and "y". Negative x/y anchor to the right/bottom edge.
 */
public final class StellarConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar.json");

	private StellarConfig() {
	}

	public static void load() {
		if (!Files.exists(FILE)) {
			save();
			return;
		}
		try (Reader reader = Files.newBufferedReader(FILE)) {
			JsonObject root = GSON.fromJson(reader, JsonObject.class);
			JsonObject modules = root != null && root.has("modules") ? root.getAsJsonObject("modules") : new JsonObject();
			for (HudModule module : StellarHud.MODULES) {
				if (!modules.has(module.id())) continue;
				JsonObject m = modules.getAsJsonObject(module.id());
				if (m.has("enabled")) module.enabled = m.get("enabled").getAsBoolean();
				if (m.has("x")) module.x = m.get("x").getAsInt();
				if (m.has("y")) module.y = m.get("y").getAsInt();
			}
		} catch (Exception e) {
			StellarClient.LOGGER.error("Could not read {}, using defaults", FILE, e);
		}
		save(); // writes any modules added since the file was created
	}

	public static void save() {
		JsonObject modules = new JsonObject();
		for (HudModule module : StellarHud.MODULES) {
			JsonObject m = new JsonObject();
			m.addProperty("enabled", module.enabled);
			m.addProperty("x", module.x);
			m.addProperty("y", module.y);
			modules.add(module.id(), m);
		}
		JsonObject root = new JsonObject();
		root.add("modules", modules);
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
