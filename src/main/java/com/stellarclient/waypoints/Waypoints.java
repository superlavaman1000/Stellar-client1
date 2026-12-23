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
		/** Hidden waypoints stay in the list but aren't drawn on the maps or in the world. */
		public boolean hidden;
		/** The symbol drawn for it (one of ICONS), or null for the plain diamond. */
		public String icon;
		/** Off switches (stored this way round so older saved waypoints keep them on). */
		public boolean noBeam;
		public boolean noMarker;
		/** An area (a trap, a farm, a zone): how many blocks it covers east (x) and south (z) from x, z. 0 or 1 is a single spot. */
		public int sizeX;
		public int sizeZ;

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

	/** The editor's palette: 12 vivid colours, 12 soft ones, and 12 neutrals and earth tones. */
	public static final int[] PALETTE = {
		0xFFEF4444, 0xFFF97316, 0xFFF59E0B, 0xFFEAB308, 0xFF84CC16, 0xFF22C55E, 0xFF14B8A6, 0xFF06B6D4, 0xFF3B82F6, 0xFF6366F1, 0xFF8B5CF6, 0xFFEC4899,
		0xFFFCA5A5, 0xFFFDBA74, 0xFFFDE047, 0xFFBEF264, 0xFF86EFAC, 0xFF5EEAD4, 0xFF67E8F9, 0xFF93C5FD, 0xFFA5B4FC, 0xFFC4B5FD, 0xFFF0ABFC, 0xFFF9A8D4,
		0xFFFFFFFF, 0xFFD4D4D8, 0xFFA1A1AA, 0xFF71717A, 0xFF3F3F46, 0xFF18181B, 0xFF92400E, 0xFFB45309, 0xFFFFD700, 0xFF7F1D1D, 0xFF14532D, 0xFF1E3A8A,
	};

	/** Symbols a waypoint can use; null (the first choice) is the plain diamond. */
	public static final String[] ICONS = {null, "★", "⌂", "❤", "⚔", "⚒", "⚑", "☀", "☾", "✦", "☠", "⚠", "●"};

	/** Blocks an area covers east (x); 1 for a plain waypoint. */
	public static int width(Waypoint w) {
		return Math.max(1, w.sizeX);
	}

	/** Blocks an area covers south (z); 1 for a plain waypoint. */
	public static int length(Waypoint w) {
		return Math.max(1, w.sizeZ);
	}

	public static boolean isArea(Waypoint w) {
		return width(w) > 1 || length(w) > 1;
	}

	/** The middle of the waypoint (of its area, for an area), where its marker and beam go. */
	public static double centerX(Waypoint w) {
		return w.x + width(w) / 2.0;
	}

	public static double centerZ(Waypoint w) {
		return w.z + length(w) / 2.0;
	}

	/** Whether a block column is inside this waypoint's area. */
	public static boolean covers(Waypoint w, int bx, int bz) {
		return bx >= w.x && bx < w.x + width(w) && bz >= w.z && bz < w.z + length(w);
	}

	/** Whether this waypoint gets a beacon beam (the Waypoint Markers module also has a switch for all of them). */
	public static boolean beam(Waypoint w) {
		return !w.hidden && !w.noBeam;
	}

	/** Whether this waypoint gets a marker with its name in the world. */
	public static boolean marker(Waypoint w) {
		return !w.hidden && !w.noMarker;
	}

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
		near = null;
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
		near = null;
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

	/** The last answer of {@link #nearby} and what it was for; null after any waypoint changed. */
	private static List<Waypoint> near;
	private static Object nearPlayer, nearLevel;
	private static double nearX, nearY, nearZ;
	private static int nearFrame;

	/**
	 * Visible waypoints in this dimension, nearest first (read only). The maps, the list, the beams and the areas all
	 * ask for it several times a frame, so it is sorted once per frame and again only when you or a waypoint moved.
	 */
	public static List<Waypoint> nearby(Minecraft mc) {
		if (mc.player == null || here(mc).isEmpty()) return List.of();
		int frame = com.stellarclient.hud.StellarHud.frameNumber();
		double x = mc.player.getX(), y = mc.player.getY(), z = mc.player.getZ();
		if (near != null && nearFrame == frame && nearPlayer == mc.player && nearLevel == mc.level && nearX == x && nearY == y && nearZ == z) return near;
		List<Waypoint> found = sorted(mc);
		nearFrame = frame;
		nearPlayer = mc.player;
		nearLevel = mc.level;
		nearX = x;
		nearY = y;
		nearZ = z;
		near = found;
		return found;
	}

	private static List<Waypoint> sorted(Minecraft mc) {
		String dim = dimension(mc);
		List<Waypoint> out = new ArrayList<>();
		for (Waypoint w : here(mc)) if (w.dimension.equals(dim) && !w.hidden) out.add(w);
		if (out.size() > 1) out.sort(Comparator.comparingDouble(w -> squaredDistance(mc, w)));
		return java.util.Collections.unmodifiableList(out);
	}

	/** Every waypoint on this server in one dimension (hidden ones too), for the world map's list. */
	public static List<Waypoint> inDimension(Minecraft mc, String dimension) {
		List<Waypoint> out = new ArrayList<>();
		for (Waypoint w : here(mc)) if (w.dimension.equals(dimension)) out.add(w);
		return out;
	}

	/** Saves after a waypoint was renamed, recoloured or hidden. */
	public static void changed() {
		save();
	}

	/** Whether this is the death waypoint (drawn with a skull). */
	public static boolean isDeath(Waypoint w) {
		return w.name.equals(com.stellarclient.world.DeathWaypointsModule.NAME);
	}

	/** Adds a waypoint with a chosen name, colour and dimension. */
	public static Waypoint add(Minecraft mc, String name, int x, int y, int z, String dimension, int color) {
		ensureLoaded();
		List<Waypoint> list = all.computeIfAbsent(key(mc), k -> new ArrayList<>());
		if (name == null || name.isBlank()) name = "Waypoint " + (list.size() + 1);
		Waypoint w = new Waypoint(name.trim(), x, y, z, dimension, color);
		list.add(w);
		save();
		return w;
	}

	/** Removes this exact waypoint. */
	public static void remove(Minecraft mc, Waypoint w) {
		ensureLoaded();
		List<Waypoint> list = all.get(key(mc));
		if (list != null && list.remove(w)) save();
	}

	/** A colour for the next new waypoint. */
	public static int nextColor(Minecraft mc) {
		return COLORS[here(mc).size() % COLORS.length];
	}

	public static double distance(Minecraft mc, Waypoint w) {
		return Math.sqrt(squaredDistance(mc, w));
	}

	private static double squaredDistance(Minecraft mc, Waypoint w) {
		double dx = centerX(w) - mc.player.getX();
		double dz = centerZ(w) - mc.player.getZ();
		double dy = w.y - mc.player.getY();
		return dx * dx + dy * dy + dz * dz;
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
		double dx = centerX(w) - mc.player.getX();
		double dz = centerZ(w) - mc.player.getZ();
		double target = Math.toDegrees(Math.atan2(-dx, dz)); // Minecraft yaw of the direction to the waypoint
		double rel = ((target - mc.player.getYRot()) % 360 + 540) % 360 - 180; // -180..180, 0 = straight ahead
		String[] arrows = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
		int i = (int) Math.round(rel / 45.0);
		return arrows[((i % 8) + 8) % 8];
	}
}
