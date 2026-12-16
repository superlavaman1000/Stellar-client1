package com.stellarclient.map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.stellarclient.StellarClient;
import com.stellarclient.config.Profiles;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;

/**
 * Slime chunks: chunks where slimes spawn underground below y 40, in the Overworld. Which chunks they are
 * depends on the world seed. In singleplayer Stellar reads the seed itself; for a server you can type it
 * in (it's saved per server in config/stellar/seeds.json).
 */
public final class SlimeChunks {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("seeds.json");
	private static final long MULTIPLIER = 0x5DEECE66DL, ADDEND = 0xBL, MASK = (1L << 48) - 1;
	private static Map<String, Long> seeds;

	private SlimeChunks() {
	}

	/** The seed for the world you're in, or null when it isn't known (a server you haven't entered it for). */
	public static Long seed(Minecraft mc) {
		IntegratedServer server = mc.getSingleplayerServer();
		if (server != null) return server.overworld().getSeed();
		String key = Profiles.currentKey(mc);
		return key == null ? null : seeds().get(key);
	}

	/** Whether the seed comes from the world itself (singleplayer) rather than being typed in. */
	public static boolean automatic(Minecraft mc) {
		return mc.getSingleplayerServer() != null;
	}

	/** Saves a seed for this server; null forgets it. */
	public static void setSeed(Minecraft mc, Long seed) {
		String key = Profiles.currentKey(mc);
		if (key == null) return;
		if (seed == null) seeds().remove(key);
		else seeds().put(key, seed);
		save();
	}

	/** A seed as Minecraft reads it: a number, or any other text hashed like the "Seed" box does. */
	public static Long parse(String text) {
		String s = text == null ? "" : text.trim();
		if (s.isEmpty()) return null;
		try {
			return Long.parseLong(s);
		} catch (NumberFormatException e) {
			return (long) s.hashCode();
		}
	}

	/**
	 * Minecraft's slime chunk test (WorldgenRandom.seedSlimeChunk(...).nextInt(10) == 0), written out so the
	 * minimap can check thousands of pixels a frame without making a random generator for each.
	 */
	public static boolean isSlime(long seed, int chunkX, int chunkZ) {
		long s = seed + chunkX * chunkX * 4987142 + chunkX * 5947611 + chunkZ * chunkZ * 4392871L + chunkZ * 389711 ^ 987234911L;
		s = (s ^ MULTIPLIER) & MASK;
		int bits, val;
		do {
			s = (s * MULTIPLIER + ADDEND) & MASK;
			bits = (int) (s >>> 17);
			val = bits % 10;
		} while (bits - val + 9 < 0);
		return val == 0;
	}

	private static Map<String, Long> seeds() {
		if (seeds != null) return seeds;
		seeds = new LinkedHashMap<>();
		if (Files.exists(FILE)) {
			try (Reader r = Files.newBufferedReader(FILE)) {
				Map<String, Long> read = GSON.fromJson(r, new TypeToken<LinkedHashMap<String, Long>>() { }.getType());
				if (read != null) seeds.putAll(read);
			} catch (Exception e) {
				StellarClient.LOGGER.error("Could not read {}", FILE, e);
			}
		}
		return seeds;
	}

	private static void save() {
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer w = Files.newBufferedWriter(FILE)) {
				GSON.toJson(seeds, w);
			}
		} catch (Exception e) {
			StellarClient.LOGGER.error("Could not save {}", FILE, e);
		}
	}
}
