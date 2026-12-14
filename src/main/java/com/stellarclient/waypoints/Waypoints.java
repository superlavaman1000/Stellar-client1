package com.stellarclient.waypoints;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.stellarclient.StellarClient;
import com.stellarclient.config.Profiles;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Saved spots, kept per server (or singleplayer) and dimension, in config/stellar/waypoints.json. */
public final class Waypoints {
	public static final class Waypoint {
		public String name;
		public int x;
		public int y;
		public int z;
		public String dimension;
		public int color;

		public Waypoint(String name, int x, int y, int z, String dimension, int color) {
			this.name = name;
			this.x = x;
			this.y = y;
			this.z = z;
			this.dimension = dimension;
			this.color = color;
		}
	}

	public static final int[] COLORS = {0xFFA78BFA, 0xFF22D3EE, 0xFF4ADE80, 0xFFFACC15, 0xFFF87171, 0xFFF472B6, 0xFF38BDF8};

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("waypoints.json");
	private static Map<String, List<Waypoint>> all = new LinkedHashMap<>();
	private static boolean loaded;

	private Waypoints() {
	}

	/** Forgets what's in memory so the next use reads the file again (after Stellar Sync restores it). */
	public static void reload() {
		all.clear();
		loaded = false;
	}

	private static void ensureLoaded() {
		if (loaded) return;
		loaded = true;
		if (!Files.exists(FILE)) return;
		try (Reader r = Files.newBufferedReader(FILE)) {
			Map<String, List<Waypoint>> read = GSON.fromJson(r, new TypeToken<LinkedHashMap<String, List<Waypoint>>>() { }.getType());
			if (read != null) all = read;
		} catch (Exception e) {
			StellarClient.LOGGER.error("Could not read {}", FILE, e);
		}
	}

	private static void save() {
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer w = Files.newBufferedWriter(FILE)) {
				GSON.toJson(all, w);
			}
		} catch (Exception e) {
			StellarClient.LOGGER.error("Could not save {}", FILE, e);
		}
	}

	private static String key(Minecraft mc) {
		String k = Profiles.currentKey(mc);
		return k == null ? "none" : k;
	}

	public static String dimension(Minecraft mc) {
		return mc.level == null ? "" : mc.level.dimension().identifier().toString();
	}

	/** Waypoints on this server, in every dimension. */
	public static List<Waypoint> here(Minecraft mc) {
		ensureLoaded();
		return all.getOrDefault(key(mc), List.of());
	}

	/** Waypoints in this dimension, nearest first. */
	public static List<Waypoint> nearby(Minecraft mc) {
		if (mc.player == null) return List.of();
		String dim = dimension(mc);
		List<Waypoint> out = new ArrayList<>();
		for (Waypoint w : here(mc)) if (w.dimension.equals(dim)) out.add(w);
		out.sort(Comparator.comparingDouble(w -> distance(mc, w)));
		return out;
	}

	public static double distance(Minecraft mc, Waypoint w) {
		double dx = w.x + 0.5 - mc.player.getX();
		double dz = w.z + 0.5 - mc.player.getZ();
		double dy = w.y - mc.player.getY();
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** Adds a waypoint where you stand. Returns it, or null outside a world. */
	public static Waypoint addHere(Minecraft mc, String name) {
		if (mc.player == null) return null;
		ensureLoaded();
		List<Waypoint> list = all.computeIfAbsent(key(mc), k -> new ArrayList<>());
		if (name == null || name.isBlank()) name = "Waypoint " + (list.size() + 1);
		Waypoint w = new Waypoint(name.trim(), mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(), dimension(mc),
			COLORS[list.size() % COLORS.length]);
		list.add(w);
		save();
		return w;
	}

	/** Adds a waypoint at given coordinates in the current dimension. */
	public static Waypoint add(Minecraft mc, String name, int x, int y, int z) {
		ensureLoaded();
		List<Waypoint> list = all.computeIfAbsent(key(mc), k -> new ArrayList<>());
		if (name == null || name.isBlank()) name = "Waypoint " + (list.size() + 1);
		Waypoint w = new Waypoint(name.trim(), x, y, z, dimension(mc), COLORS[list.size() % COLORS.length]);
		list.add(w);
		save();
		return w;
	}

	public static boolean remove(Minecraft mc, String name) {
		ensureLoaded();
		List<Waypoint> list = all.get(key(mc));
		if (list == null || !list.removeIf(w -> w.name.equalsIgnoreCase(name))) return false;
		save();
		return true;
	}

	public static int clear(Minecraft mc) {
		ensureLoaded();
		List<Waypoint> removed = all.remove(key(mc));
		save();
		return removed == null ? 0 : removed.size();
	}

	/** An arrow pointing toward the waypoint, relative to where you're looking. */
	public static String arrow(Minecraft mc, Waypoint w) {
		double dx = w.x + 0.5 - mc.player.getX();
		double dz = w.z + 0.5 - mc.player.getZ();
		double target = Math.toDegrees(Math.atan2(-dx, dz)); // Minecraft yaw of the direction to the waypoint
		double rel = ((target - mc.player.getYRot()) % 360 + 540) % 360 - 180; // -180..180, 0 = straight ahead
		String[] arrows = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
		int i = (int) Math.round(rel / 45.0);
		return arrows[((i % 8) + 8) % 8];
	}
}
