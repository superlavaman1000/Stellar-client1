package com.stellarclient.cosmetics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.stellarclient.StellarClient;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/**
 * What you're wearing, saved at config/stellar/wardrobe.json. Cosmetics show on your own player for now;
 * other Stellar players will see them once the Stellar cosmetics server is online.
 */
public final class Wardrobe {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("wardrobe.json");
	private static final Map<Cosmetic.Slot, Cosmetic> EQUIPPED = new EnumMap<>(Cosmetic.Slot.class);

	/** The colour cosmetic armor trims are worn in, or null for each trim's own colour. */
	private static com.stellarclient.cosmetics.trim.TrimColor trimColor;

	private Wardrobe() {
	}

	public static Cosmetic equipped(Cosmetic.Slot slot) {
		return EQUIPPED.get(slot);
	}

	/** Worn, or for an emote, on the emote wheel. */
	public static boolean isEquipped(Cosmetic c) {
		if (c.slot == Cosmetic.Slot.EMOTE) return com.stellarclient.emotes.EmoteWheel.contains(c);
		return EQUIPPED.get(c.slot) == c;
	}

	/** Wears the cosmetic, or takes it off if it's already on. */
	public static void toggle(Cosmetic c) {
		if (c.slot == Cosmetic.Slot.EMOTE) {
			// Emotes aren't worn: they go on (or come off) the emote wheel, which has its own file.
			if (!com.stellarclient.emotes.EmoteWheel.remove(c)) com.stellarclient.emotes.EmoteWheel.add(c);
			return;
		}
		if (isEquipped(c)) EQUIPPED.remove(c.slot);
		else EQUIPPED.put(c.slot, c);
		save();
	}

	public static com.stellarclient.cosmetics.trim.TrimColor trimColor() {
		return trimColor;
	}

	public static void setTrimColor(com.stellarclient.cosmetics.trim.TrimColor color) {
		trimColor = color;
		save();
	}

	public static void clear() {
		EQUIPPED.clear();
		trimColor = null;
		save();
	}

	public static void load() {
		if (!Files.exists(FILE)) return;
		try (Reader reader = Files.newBufferedReader(FILE)) {
			JsonObject root = GSON.fromJson(reader, JsonObject.class);
			for (Cosmetic.Slot slot : Cosmetic.Slot.values()) {
				if (slot == Cosmetic.Slot.EMOTE || !root.has(slot.name().toLowerCase())) continue;
				try {
					EQUIPPED.put(slot, Cosmetic.valueOf(root.get(slot.name().toLowerCase()).getAsString()));
				} catch (IllegalArgumentException ignored) {
					// a cosmetic that no longer exists
				}
			}
			if (root.has("trim_color")) trimColor = com.stellarclient.cosmetics.trim.TrimColor.byName(root.get("trim_color").getAsString());
		} catch (Exception e) {
			StellarClient.LOGGER.error("Could not read {}", FILE, e);
		}
	}

	public static void save() {
		JsonObject root = new JsonObject();
		EQUIPPED.forEach((slot, c) -> root.addProperty(slot.name().toLowerCase(), c.name()));
		if (trimColor != null) root.addProperty("trim_color", trimColor.name());
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(FILE)) {
				GSON.toJson(root, writer);
			}
		} catch (Exception e) {
			StellarClient.LOGGER.error("Could not save {}", FILE, e);
		}
		com.stellarclient.social.SocialClient.syncCosmetics();
	}
}
