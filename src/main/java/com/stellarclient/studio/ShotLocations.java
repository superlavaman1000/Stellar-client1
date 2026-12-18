package com.stellarclient.studio;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.stellarclient.StellarClient;
import com.stellarclient.config.Profiles;
import com.stellarclient.waypoints.Waypoints;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Remembers where each screenshot was taken, so Studio can show it and lead you back. */
public final class ShotLocations {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("screenshot-locations.json");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final int MAX = 2000;

	/** Where a screenshot was taken: block position, dimension id and the world or server key. */
	public record Location(int x, int y, int z, String dimension, String world) {
		/** "Overworld", "Nether", "End" or the dimension's own name. */
		public String dimensionName() {
			return switch (dimension) {
				case "minecraft:overworld" -> "Overworld";
				case "minecraft:the_nether" -> "Nether";
				case "minecraft:the_end" -> "End";
				default -> dimension.substring(dimension.indexOf(':') + 1);
			};
		}
	}

	private static Map<String, Location> all;

	private ShotLocations() {
	}

	private static void ensureLoaded() {
		if (all != null) return;
		all = new LinkedHashMap<>();
		if (!Files.exists(FILE)) return;
		try (Reader reader = Files.newBufferedReader(FILE)) {
			Map<String, Location> read = GSON.fromJson(reader, new TypeToken<LinkedHashMap<String, Location>>() { }.getType());
			if (read != null) all.putAll(read);
		} catch (IOException | RuntimeException e) {
			StellarClient.LOGGER.warn("Couldn't read screenshot locations", e);
		}
	}

	private static void save() {
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(FILE)) {
				GSON.toJson(all, writer);
			}
		} catch (IOException e) {
			StellarClient.LOGGER.warn("Couldn't save screenshot locations", e);
		}
	}

	/** Records where you are now for a screenshot that was just saved. */
	public static void record(String fileName) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || !com.stellarclient.module.Modules.STUDIO.saveLocations.get()) return;
		// The server hides coordinates (reduced debug info): don't keep them with the screenshot either.
		if (com.stellarclient.data.ServerRules.hidesCoordinates(mc)) return;
		ensureLoaded();
		String world = Profiles.currentKey(mc);
		all.put(fileName, new Location(mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(),
			Waypoints.dimension(mc), world == null ? "" : world));
		while (all.size() > MAX) all.remove(all.keySet().iterator().next());
		save();
	}

	public static Location get(String fileName) {
		ensureLoaded();
		return all.get(fileName);
	}

	/** Gives an edited copy the same location as its original. */
	public static void copy(String from, String to) {
		ensureLoaded();
		Location loc = all.get(from);
		if (loc == null) return;
		all.put(to, loc);
		save();
	}

	public static void forget(String fileName) {
		ensureLoaded();
		if (all.remove(fileName) != null) save();
	}

	/** Whether you are in the same world and dimension as this location right now. */
	public static boolean here(Location loc) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return false;
		String world = Profiles.currentKey(mc);
		return loc.world().equals(world == null ? "" : world) && loc.dimension().equals(Waypoints.dimension(mc));
	}
}
