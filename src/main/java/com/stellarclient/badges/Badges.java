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
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
//? if !=1.21.4 && !=1.21.6 {
import net.minecraft.network.chat.FontDescription;
//?}
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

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

	/** A player's icons, with what they were made from. */
	private record Icons(Map<String, Entry> players, boolean special, String name, Component icons) {
	}

	private static final Map<UUID, Icons> ICONS = new HashMap<>();

	/** The badge icons to put before a name, or null when there's nothing to show. The same object until a rank, badge or setting changes. */
	public static Component icons(UUID uuid, String name) {
		if (uuid == null || !Modules.BADGES.enabled || !usesStellar(uuid, name)) return null;
		Map<String, Entry> list = players;
		boolean special = Modules.BADGES.special.get();
		Icons known = ICONS.get(uuid);
		if (known == null || known.players != list || known.special != special || !Objects.equals(known.name, name)) {
			if (ICONS.size() >= 1000) ICONS.clear();
			ICONS.put(uuid, known = new Icons(list, special, name, makeIcons(of(uuid, name), special)));
		}
		return known.icons;
	}

	private static Component makeIcons(Entry e, boolean special) {
		MutableComponent c = Component.empty();
		c.append(Component.literal(Badge.STELLAR.glyph()).withStyle(s -> s.withFont(FONT).withColor(e.rank().color)));
		if (special && !e.badges().isEmpty()) {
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
		Named who = find(name.getString(), stellarHere(Minecraft.getInstance()));
		return who == NOBODY ? name : decorate(name, who.id, who.name);
	}

	/** The same for a row of the tab list: whose name the row holds is remembered until its text or the players change. */
	public static Component decorateByText(Component name, UUID row) {
		if (name == null || !Modules.BADGES.enabled) return name;
		List<Named> online = stellarHere(Minecraft.getInstance());
		Named who = ROWS.get(row, name, online);
		if (who == null) ROWS.put(row, name, online, who = find(name.getString(), online));
		return who == NOBODY ? name : decorate(name, who.id, who.name);
	}

	/** A Stellar player on this server. */
	private record Named(UUID id, String name) {
	}

	private static final Named NOBODY = new Named(null, "");
	private static final NameCache<Named> ROWS = new NameCache<>();
	private static List<Named> here = List.of();
	private static long hereAt;

	private static Named find(String text, List<Named> online) {
		if (text.isEmpty()) return NOBODY;
		for (Named n : online) if (containsWord(text, n.name)) return n;
		return NOBODY;
	}

	/** You, then the Stellar players on this server. Looked up at most once a tick; the same list as long as nobody changed. */
	private static List<Named> stellarHere(Minecraft mc) {
		long now = System.nanoTime();
		if (!here.isEmpty() && now - hereAt < 50_000_000L) return here;
		hereAt = now;
		List<Named> list = new ArrayList<>();
		list.add(new Named(mc.player != null ? mc.player.getUUID() : mc.getUser().getProfileId(), mc.getUser().getName()));
		if (mc.getConnection() != null) {
			for (net.minecraft.client.multiplayer.PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
				UUID id = info.getProfile().id();
				if (!RemoteCosmetics.isStellar(id)) continue;
				String n = info.getProfile().name();
				if (n.length() >= 3) list.add(new Named(id, n));
			}
		}
		if (!list.equals(here)) here = list;
		return here;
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

	private static final NameCache<Component> DECORATED = new NameCache<>();

	/** name with the player's badges in front, or name unchanged. */
	public static Component decorate(Component name, UUID uuid, String plainName) {
		if (name == null) return null;
		Component icons = icons(uuid, plainName);
		if (icons == null) return name;
		Component out = DECORATED.get(uuid, name, icons);
		if (out == null) DECORATED.put(uuid, name, icons, out = Component.empty().append(icons).append(name));
		return out;
	}

	/** The same for a name tag (null when none shows). Most players aren't on Stellar, so that is asked first. */
	public static Component decorate(Component name, Entity entity) {
		if (name == null || !Modules.BADGES.enabled || !usesStellar(entity.getUUID(), null)) return name;
		return decorate(name, entity.getUUID(), entity.getName().getString());
	}
}
