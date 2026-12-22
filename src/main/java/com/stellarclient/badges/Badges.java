package com.stellarclient.badges;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stellarclient.cosmetics.RemoteCosmetics;
import com.stellarclient.data.StellarData;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
//? if !=1.21.4 && !=1.21.6 {
import net.minecraft.network.chat.FontDescription;
//?}
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/**
 * Stellar badges: a star in front of the names of Stellar players, coloured by their rank, plus one special
 * badge (Founder, Developer, ...) for players who have one. Ranks and special badges come from data/badges.json.
 */
public final class Badges {
	public enum Rank {
		OWNER("Owner", 0xD12A2A),
		CO_OWNER("Co-Owner", 0xFF5555),
		ADMINISTRATOR("Administrator", 0xFF7B7B),
		DEVELOPER("Developer", 0x55FFFF),
		MANAGER("Manager", 0xFFAA00),
		MODERATOR("Moderator", 0x5B8CFF),
		HELPER("Helper", 0x55FF55),
		DESIGNER("Designer", 0xFF77CC),
		PARTNER("Partner", 0xFFD54A),
		CREATOR("Creator", 0xE36BFF),
		TESTER("Tester", 0xFFFF55),
		OG("OG", 0x55F2FF),
		STELLAR_PLUS("Stellar+", 0xB57BFF),
		MEMBER("Member", 0xA78BFA);

		public final String label;
		public final int color;

		Rank(String label, int color) {
			this.label = label;
			this.color = color;
		}
	}

	/** The order matches the glyphs drawn by tools/badges/BadgeFont.java (U+E000 onwards). */
	public enum Badge {
		STELLAR("Stellar"),
		FOUNDER("Founder"),
		DEVELOPER("Developer"),
		TESTER("Tester"),
		CREATOR("Creator"),
		BUG_HUNTER("Bug Hunter"),
		CONTRIBUTOR("Contributor"),
		CHAMPION("Tournament Champion"),
		STAFF("Staff"),
		OG("OG");

		public final String label;

		Badge(String label) {
			this.label = label;
		}

		public String glyph() {
			return String.valueOf((char) (0xE000 + ordinal()));
		}
	}

	public record Entry(Rank rank, List<Badge> badges) {
	}

	//? if !=1.21.4 && !=1.21.6 {
	public static final FontDescription FONT = new FontDescription.Resource(Identifier.fromNamespaceAndPath("stellar", "badges"));
	//?} else {
	/*public static final Identifier FONT = Identifier.fromNamespaceAndPath("stellar", "badges");
	*///?}
	private static final Entry MEMBER = new Entry(Rank.MEMBER, List.of());
	/** Keyed by lower-case UUID or player name. */
	private static Map<String, Entry> players = Map.of();

	private Badges() {
	}

	public static void load() {
		StellarData.load("badges.json", Badges::read);
	}

	public static void read(JsonObject json) {
		Map<String, Entry> map = new HashMap<>();
		if (json.has("players")) {
			for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("players").entrySet()) {
				JsonObject o = e.getValue().getAsJsonObject();
				Rank rank = Rank.MEMBER;
				try {
					if (o.has("rank")) rank = Rank.valueOf(o.get("rank").getAsString().toUpperCase(Locale.ROOT));
				} catch (IllegalArgumentException ignored) {
					// a rank this version doesn't know
				}
				List<Badge> badges = new ArrayList<>();
				if (o.has("badges")) {
					for (JsonElement b : o.getAsJsonArray("badges")) {
						try {
							badges.add(Badge.valueOf(b.getAsString().toUpperCase(Locale.ROOT)));
						} catch (IllegalArgumentException ignored) {
							// a badge this version doesn't have
						}
					}
				}
				map.put(e.getKey().toLowerCase(Locale.ROOT), new Entry(rank, List.copyOf(badges)));
			}
		}
		players = map;
	}

	/** The player's rank and badges, or null when they aren't listed. */
	public static Entry listed(UUID uuid, String name) {
		Entry e = uuid == null ? null : players.get(uuid.toString());
		if (e == null && name != null) e = players.get(name.toLowerCase(Locale.ROOT));
		return e;
	}

	/**
	 * Whether this player is playing with Stellar right now: you, or anyone Stellar Social says is in game
	 * with it. Being listed in badges.json only sets the rank and badges; a listed tester on another client
	 * gets no star.
	 */
	public static boolean usesStellar(UUID uuid, String name) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && uuid != null && uuid.equals(mc.player.getUUID())) return true;
		return uuid != null && RemoteCosmetics.isStellar(uuid);
	}

	/** Rank and badges for a Stellar player (Member with no badges if they aren't listed). */
	public static Entry of(UUID uuid, String name) {
		Entry e = listed(uuid, name);
		return e == null ? MEMBER : e;
	}

	/** The badge icons to put before a name, or null when there's nothing to show. */
	public static Component icons(UUID uuid, String name) {
		if (!Modules.BADGES.enabled || !usesStellar(uuid, name)) return null;
		Entry e = of(uuid, name);
		MutableComponent c = Component.empty();
		c.append(Component.literal(Badge.STELLAR.glyph()).withStyle(s -> s.withFont(FONT).withColor(e.rank().color)));
		if (Modules.BADGES.special.get() && !e.badges().isEmpty()) {
			c.append(Component.literal(e.badges().get(0).glyph()).withStyle(s -> s.withFont(FONT).withColor(0xFFFFFF)));
		}
		c.append(Component.literal(" ").withStyle(s -> s.withFont(FONT)));
		return c;
	}

	/**
	 * Some servers fill the tab list with made-up entries whose text holds the real name. Finds the Stellar
	 * player whose name appears in text as a whole word: you, or a Stellar player on this server.
	 */
	public static Component decorateByText(Component name) {
		if (name == null || !Modules.BADGES.enabled) return name;
		Minecraft mc = Minecraft.getInstance();
		String text = name.getString();
		if (text.isEmpty()) return name;
		String me = mc.getUser().getName();
		if (containsWord(text, me)) return decorate(name, mc.player != null ? mc.player.getUUID() : mc.getUser().getProfileId(), me);
		if (mc.getConnection() == null) return name;
		for (net.minecraft.client.multiplayer.PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
			UUID id = info.getProfile().id();
			String n = info.getProfile().name();
			if (n.length() < 3 || !RemoteCosmetics.isStellar(id)) continue;
			if (containsWord(text, n)) return decorate(name, id, n);
		}
		return name;
	}

	private static boolean containsWord(String text, String word) {
		if (word == null || word.isEmpty()) return false;
		int i = text.indexOf(word);
		while (i >= 0) {
			int end = i + word.length();
			boolean before = i == 0 || !isNameChar(text.charAt(i - 1));
			boolean after = end >= text.length() || !isNameChar(text.charAt(end));
			if (before && after) return true;
			i = text.indexOf(word, i + 1);
		}
		return false;
	}

	private static boolean isNameChar(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}

	/** name with the player's badges in front, or name unchanged. */
	public static Component decorate(Component name, UUID uuid, String plainName) {
		if (name == null) return null;
		Component icons = icons(uuid, plainName);
		return icons == null ? name : Component.empty().append(icons).append(name);
	}
}
