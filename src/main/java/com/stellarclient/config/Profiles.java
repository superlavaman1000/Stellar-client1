package com.stellarclient.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stellarclient.StellarClient;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Stellar Profiles: complete module setups saved by name, switched by hand or automatically when you join
 * a server (or singleplayer) the profile is linked to. The active profile keeps your latest changes.
 */
public final class Profiles {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("profiles");
	public static final String SINGLEPLAYER = "singleplayer";

	/** A saved profile: its name, the servers it's linked to, and every module's state. */
	public record Profile(String name, List<String> servers, JsonObject modules) {
		public boolean linkedTo(String key) {
			return servers.stream().anyMatch(s -> s.equalsIgnoreCase(key));
		}
	}

	private static String active;

	private Profiles() {
	}

	public static String active() {
		return active;
	}

	static void setActiveName(String name) {
		active = name;
	}

	private static Path file(String name) {
		String safe = name.replaceAll("[^A-Za-z0-9 _-]", "_").trim();
		return DIR.resolve((safe.isEmpty() ? "profile" : safe) + ".json");
	}

	public static List<Profile> list() {
		List<Profile> list = new ArrayList<>();
		if (!Files.isDirectory(DIR)) return list;
		try (Stream<Path> files = Files.list(DIR)) {
			files.filter(p -> p.toString().endsWith(".json")).sorted().forEach(p -> {
				Profile profile = read(p);
				if (profile != null) list.add(profile);
			});
		} catch (IOException e) {
			StellarClient.LOGGER.error("Could not list profiles", e);
		}
		return list;
	}

	public static Profile get(String name) {
		Path p = file(name);
		return Files.exists(p) ? read(p) : null;
	}

	private static Profile read(Path p) {
		try (Reader reader = Files.newBufferedReader(p)) {
			JsonObject root = GSON.fromJson(reader, JsonObject.class);
			List<String> servers = new ArrayList<>();
			if (root.has("servers")) for (JsonElement e : root.getAsJsonArray("servers")) servers.add(e.getAsString());
			JsonObject modules = root.has("modules") ? root.getAsJsonObject("modules") : new JsonObject();
			return new Profile(root.get("name").getAsString(), servers, modules);
		} catch (Exception e) {
			StellarClient.LOGGER.error("Could not read profile {}", p, e);
			return null;
		}
	}

	private static void write(Profile profile) {
		JsonObject root = new JsonObject();
		root.addProperty("name", profile.name());
		JsonArray servers = new JsonArray();
		profile.servers().forEach(servers::add);
		root.add("servers", servers);
		root.add("modules", profile.modules());
		try {
			Files.createDirectories(DIR);
			try (Writer writer = Files.newBufferedWriter(file(profile.name()))) {
				GSON.toJson(root, writer);
			}
		} catch (IOException e) {
			StellarClient.LOGGER.error("Could not save profile {}", profile.name(), e);
		}
	}

	/** Saves the current setup as a profile (keeping its linked servers if it already exists) and makes it active. */
	public static void saveCurrent(String name) {
		Profile existing = get(name);
		write(new Profile(name, existing == null ? new ArrayList<>() : existing.servers(), StellarConfig.modulesToJson()));
		active = name;
		StellarConfig.save();
	}

	/** Switches to a profile. The profile you're leaving keeps your latest changes first. */
	public static void load(String name) {
		Profile profile = get(name);
		if (profile == null) return;
		if (active != null && !active.equals(name) && get(active) != null) saveCurrent(active);
		StellarConfig.applyModules(profile.modules());
		active = name;
		StellarConfig.save();
	}

	public static void delete(String name) {
		try {
			Files.deleteIfExists(file(name));
		} catch (IOException e) {
			StellarClient.LOGGER.error("Could not delete profile {}", name, e);
		}
		if (name.equals(active)) {
			active = null;
			StellarConfig.save();
		}
	}

	/** Links or unlinks a profile to a server address (or SINGLEPLAYER). A server links to one profile at a time. */
	public static void toggleLink(String name, String key) {
		for (Profile p : list()) {
			boolean isTarget = p.name().equals(name);
			List<String> servers = new ArrayList<>(p.servers());
			boolean had = servers.removeIf(s -> s.equalsIgnoreCase(key));
			if (isTarget && !had) servers.add(key);
			if (had || isTarget) write(new Profile(p.name(), servers, p.modules()));
		}
	}

	/** The address of the server you're on (lowercase, default port dropped), SINGLEPLAYER, or null in menus. */
	public static String currentKey(Minecraft mc) {
		if (mc.level == null) return null;
		if (mc.isLocalServer()) return SINGLEPLAYER;
		ServerData data = mc.getCurrentServer();
		if (data == null) return null;
		String address = data.ip.toLowerCase(Locale.ROOT).trim();
		return address.endsWith(":25565") ? address.substring(0, address.length() - 6) : address;
	}

	/** Called when you join a world or server: switches to the profile linked to it, if any. */
	public static void onJoin(Minecraft mc) {
		String key = currentKey(mc);
		if (key == null) return;
		for (Profile p : list()) {
			if (p.linkedTo(key)) {
				if (!p.name().equals(active)) {
					load(p.name());
					StellarClient.LOGGER.info("Switched to profile {} for {}", p.name(), key);
				}
				return;
			}
		}
	}

	/** Applies a built-in preset on top of the current setup. */
	public static void applyPreset(Presets.Preset preset) {
		preset.apply();
		StellarConfig.save();
	}
}
