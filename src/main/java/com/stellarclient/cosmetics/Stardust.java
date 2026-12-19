package com.stellarclient.cosmetics;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stellarclient.StellarClient;
import com.stellarclient.hud.Theme;
import com.stellarclient.social.Notifications;
import com.stellarclient.social.SocialClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Stardust ✦, Stellar's currency, as the game sees it. The balance and what you own live on the Stellar
 * Social server (earned by playing and a daily bonus, spent in the wardrobe shop); this keeps the last copy,
 * also on disk so owned cosmetics still show when Social is offline.
 */
public final class Stardust {
	public static final String SYMBOL = "✦";
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("stardust.json");
	private static final Gson GSON = new Gson();

	/** Price by rarity before the server has said (kept in step with server/src/stardust.js). */
	private static final Map<Rarity, Integer> DEFAULT_PRICES = Map.of(Rarity.COMMON, 0, Rarity.UNCOMMON, 0, Rarity.RARE, 150, Rarity.EPIC, 300,
		Rarity.LEGENDARY, 500, Rarity.CELESTIAL, 800, Rarity.EXCLUSIVE, 0);

	private static int balance = -1;
	private static final Set<String> owned = new HashSet<>();
	private static final Map<String, Integer> prices = new HashMap<>();
	/** The server's note on each earned cosmetic you have, e.g. FIRST_100 -> "#7 of 100" (may be empty). */
	private static final Map<String, String> earnedNotes = new HashMap<>();
	private static int earnedToday;
	private static int dailyCap = 240;
	private static int perMinute = 2;
	private static int streak;
	private static boolean loaded;

	private Stardust() {
	}

	/** The balance, or -1 before Stellar Social has sent it. */
	public static int balance() {
		load();
		return balance;
	}

	public static int earnedToday() {
		return earnedToday;
	}

	public static int dailyCap() {
		return dailyCap;
	}

	public static int perMinute() {
		return perMinute;
	}

	public static int streak() {
		return streak;
	}

	public static int price(Cosmetic c) {
		if (c.earned != null) return 0; // never for sale
		Integer p = prices.get(c.name());
		return p != null ? p : DEFAULT_PRICES.getOrDefault(c.rarity, 0);
	}

	/**
	 * Started by a launcher in developer mode (-Dstellar.dev=true): every cosmetic counts as yours in this game,
	 * to try them all. Local only: Stellar Social keeps its own record of what you own, so other players still
	 * see only what the server allows.
	 */
	public static boolean devUnlocked() {
		return "true".equals(System.getProperty("stellar.dev"));
	}
	/** The label shown wherever the wallet is while {@link #devUnlocked()}. */
	public static final String DEV_LABEL = "Developer: all unlocked";

	public static boolean owns(Cosmetic c) {
		if (devUnlocked()) return true;
		load();
		// Earned cosmetics are yours only when Stellar Social says so; nothing else is free of charge and yours.
		if (c.earned != null) return owned.contains(c.name());
		return price(c) == 0 || owned.contains(c.name());
	}

	/** What the server adds about an earned cosmetic you have ("#7 of 100"), or null. */
	public static String earnedNote(Cosmetic c) {
		load();
		String note = earnedNotes.get(c.name());
		return note == null || note.isBlank() || !owned.contains(c.name()) ? null : note;
	}

	/**
	 * "Earned: given to the first 100 players to sign in to Stellar", with your note ("#7 of 100") when you
	 * have it; null for cosmetics that aren't earned.
	 */
	public static String earnedLine(Cosmetic c) {
		if (c.earned == null) return null;
		String how = c.earned.isEmpty() ? c.earned : Character.toLowerCase(c.earned.charAt(0)) + c.earned.substring(1);
		String note = earnedNote(c);
		return "Earned: " + how + (note != null ? " (yours is " + note + ")" : "");
	}

	/** Asks the server to buy it; the new wallet arrives when it's done. */
	public static boolean buy(Cosmetic c) {
		if (c.earned != null) {
			Notifications.toast(c.displayName + " can't be bought", earnedLine(c) + ".", Theme.BAD);
			return false;
		}
		if (!SocialClient.online()) {
			Notifications.toast("Stardust shop", SocialClient.unavailableText() + ".", Theme.BAD);
			return false;
		}
		int missing = price(c) - Math.max(0, balance);
		if (missing > 0) {
			Notifications.toast("Not enough Stardust", "You need " + missing + " more " + SYMBOL + ".", Theme.BAD);
			return false;
		}
		SocialClient.send("shop_buy", "id", c.name());
		return true;
	}

	/** A "wallet" message from Stellar Social. */
	public static void receive(JsonObject msg) {
		load();
		int before = balance;
		Set<String> ownedBefore = new HashSet<>(owned);
		balance = msg.get("stardust").getAsInt();
		owned.clear();
		for (JsonElement e : msg.getAsJsonArray("owned")) owned.add(e.getAsString());
		prices.clear();
		if (msg.has("prices")) for (Map.Entry<String, JsonElement> e : msg.getAsJsonObject("prices").entrySet()) prices.put(e.getKey(), e.getValue().getAsInt());
		earnedNotes.clear();
		if (msg.has("earned") && msg.get("earned").isJsonObject()) {
			for (Map.Entry<String, JsonElement> e : msg.getAsJsonObject("earned").entrySet()) {
				JsonElement note = e.getValue().isJsonObject() ? e.getValue().getAsJsonObject().get("note") : null;
				earnedNotes.put(e.getKey(), note != null && note.isJsonPrimitive() ? note.getAsString() : "");
			}
		}
		earnedToday = msg.has("earnedToday") ? msg.get("earnedToday").getAsInt() : 0;
		dailyCap = msg.has("dailyCap") ? msg.get("dailyCap").getAsInt() : dailyCap;
		perMinute = msg.has("perMinute") ? msg.get("perMinute").getAsInt() : perMinute;
		streak = msg.has("streak") ? msg.get("streak").getAsInt() : 0;
		// A new purchase: wear it straight away. Something newly earned: say so (it's in the wardrobe to put on).
		for (String id : owned) {
			if (ownedBefore.contains(id)) continue;
			try {
				Cosmetic c = Cosmetic.valueOf(id);
				if (c.earned != null) {
					String note = earnedNote(c);
					Notifications.toast("You earned the " + c.displayName + " cape", (note != null ? note + ". " : "") + "It's in your wardrobe.", c.rarity.color());
					continue;
				}
				if (before < 0) continue;
				if (c.slot == Cosmetic.Slot.EMOTE) {
					// A new emote goes on the wheel if there's room.
					if (price(c) > 0 && !Wardrobe.isEquipped(c)) {
						boolean added = com.stellarclient.emotes.EmoteWheel.add(c);
						Notifications.toast("Unlocked " + c.displayName, added ? "It's yours, and on your emote wheel." : "It's yours. Your wheel is full: swap it in from the Wardrobe.", c.rarity.color());
					}
				} else if (price(c) > 0 && !Wardrobe.isEquipped(c)) {
					Wardrobe.toggle(c);
					SocialClient.syncCosmetics();
					Notifications.toast("Unlocked " + c.displayName, "It's yours, and you're wearing it.", c.rarity.color());
				}
			} catch (IllegalArgumentException ignored) {
			}
		}
		// Take off anything worn that isn't owned (others wouldn't see it anyway).
		for (Cosmetic.Slot slot : Cosmetic.Slot.values()) {
			Cosmetic worn = Wardrobe.equipped(slot);
			if (worn != null && !owns(worn)) Wardrobe.toggle(worn);
		}
		com.stellarclient.emotes.EmoteWheel.dropUnowned();
		save();
	}

	/** The daily login bonus notice. */
	public static void onDaily(JsonObject msg) {
		int amount = msg.get("amount").getAsInt();
		int days = msg.has("streak") ? msg.get("streak").getAsInt() : 1;
		Notifications.toast("Daily Stardust +" + amount + " " + SYMBOL, days > 1 ? days + "-day streak, come back tomorrow for more" : "Come back tomorrow to start a streak", 0xFFA78BFA);
	}

	private static void load() {
		if (loaded) return;
		loaded = true;
		try {
			if (!Files.exists(FILE)) return;
			JsonObject json = GSON.fromJson(Files.readString(FILE), JsonObject.class);
			if (json == null) return;
			if (json.has("owned")) for (JsonElement e : json.getAsJsonArray("owned")) owned.add(e.getAsString());
			if (json.has("balance")) balance = json.get("balance").getAsInt();
			if (json.has("earned")) for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("earned").entrySet()) earnedNotes.put(e.getKey(), e.getValue().getAsString());
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Couldn't read stardust.json: {}", e.toString());
		}
	}

	private static void save() {
		try {
			JsonObject json = new JsonObject();
			json.addProperty("balance", balance);
			JsonArray list = new JsonArray();
			owned.forEach(list::add);
			json.add("owned", list);
			JsonObject notes = new JsonObject();
			earnedNotes.forEach(notes::addProperty);
			json.add("earned", notes);
			Files.createDirectories(FILE.getParent());
			Files.writeString(FILE, GSON.toJson(json));
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Couldn't save stardust.json: {}", e.toString());
		}
	}

	/** For tests: pretend the server sent this wallet. */
	public static void receiveForTest(String json) {
		receive(GSON.fromJson(json, JsonObject.class));
	}
}
