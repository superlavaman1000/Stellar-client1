package com.stellarclient.emotes;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.Stardust;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The eight emotes on your emote wheel, saved at config/stellar/emotes.json. Chosen in the Wardrobe; a new
 * player starts with the free emotes on it.
 */
public final class EmoteWheel {
	public static final int SLOTS = 8;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("emotes.json");
	private static final Cosmetic[] WHEEL = new Cosmetic[SLOTS];
	private static boolean loaded;

	private EmoteWheel() {
	}

	/** The emote in a slot (0 is the top, going clockwise), or null if it's empty. */
	public static Cosmetic get(int slot) {
		load();
		return slot < 0 || slot >= SLOTS ? null : WHEEL[slot];
	}

	public static boolean contains(Cosmetic c) {
		return slotOf(c) >= 0;
	}

	public static int slotOf(Cosmetic c) {
		load();
		for (int i = 0; i < SLOTS; i++) if (WHEEL[i] == c && c != null) return i;
		return -1;
	}

	public static int count() {
		load();
		return (int) Arrays.stream(WHEEL).filter(c -> c != null).count();
	}

	public static boolean full() {
		return count() >= SLOTS;
	}

	/** Puts an emote in the first empty slot; false if the wheel is full, it's already there or it isn't an emote. */
	public static boolean add(Cosmetic c) {
		load();
		if (c == null || c.slot != Cosmetic.Slot.EMOTE || contains(c)) return false;
		for (int i = 0; i < SLOTS; i++) {
			if (WHEEL[i] != null) continue;
			WHEEL[i] = c;
			save();
			return true;
		}
		return false;
	}

	public static boolean remove(Cosmetic c) {
		int at = slotOf(c);
		if (at < 0) return false;
		WHEEL[at] = null;
		save();
		return true;
	}

	/** Puts an emote in a slot (null empties it); if it was in another slot the two swap places. */
	public static void set(int slot, Cosmetic c) {
		load();
		if (slot < 0 || slot >= SLOTS || c != null && c.slot != Cosmetic.Slot.EMOTE) return;
		int from = slotOf(c);
		if (from >= 0) WHEEL[from] = WHEEL[slot];
		WHEEL[slot] = c;
		save();
	}

	/** Takes emotes you don't own off the wheel (after the store tells us what you own). */
	public static void dropUnowned() {
		load();
		boolean changed = false;
		for (int i = 0; i < SLOTS; i++) {
			if (WHEEL[i] == null || Stardust.owns(WHEEL[i])) continue;
			WHEEL[i] = null;
			changed = true;
		}
		if (changed) save();
	}

	/** Reads the file again (Stellar Sync restored it). */
	public static void reload() {
		loaded = false;
		load();
	}

	/** Back to the starting wheel; used by the game test. */
	public static void reset() {
		loaded = true;
		starters();
		save();
	}

	private static void starters() {
		Arrays.fill(WHEEL, null);
		int i = 0;
		for (Cosmetic c : Cosmetic.values()) {
			if (c.slot == Cosmetic.Slot.EMOTE && Stardust.price(c) == 0 && i < SLOTS) WHEEL[i++] = c;
		}
	}

	private static void load() {
		if (loaded) return;
		loaded = true;
		starters();
		if (!Files.exists(FILE)) return;
		try (Reader reader = Files.newBufferedReader(FILE)) {
			JsonObject root = GSON.fromJson(reader, JsonObject.class);
			if (root == null || !root.has("wheel") || !root.get("wheel").isJsonArray()) return;
			Arrays.fill(WHEEL, null);
			JsonArray wheel = root.getAsJsonArray("wheel");
			for (int i = 0; i < SLOTS && i < wheel.size(); i++) {
				JsonElement e = wheel.get(i);
				if (!e.isJsonPrimitive()) continue;
				try {
					Cosmetic c = Cosmetic.valueOf(e.getAsString());
					if (c.slot == Cosmetic.Slot.EMOTE && slotOfLoaded(c) < 0) WHEEL[i] = c;
				} catch (IllegalArgumentException ignored) {
					// an emote this version doesn't have
				}
			}
		} catch (Exception e) {
			StellarClient.LOGGER.error("Could not read {}", FILE, e);
		}
	}

	private static int slotOfLoaded(Cosmetic c) {
		for (int i = 0; i < SLOTS; i++) if (WHEEL[i] == c) return i;
		return -1;
	}

	private static void save() {
		JsonObject root = new JsonObject();
		JsonArray wheel = new JsonArray();
		for (Cosmetic c : WHEEL) {
			if (c == null) wheel.add(com.google.gson.JsonNull.INSTANCE);
			else wheel.add(c.name());
		}
		root.add("wheel", wheel);
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(FILE)) {
				GSON.toJson(root, writer);
			}
		} catch (Exception e) {
			StellarClient.LOGGER.error("Could not save {}", FILE, e);
		}
	}
}
