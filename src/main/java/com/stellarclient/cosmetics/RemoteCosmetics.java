package com.stellarclient.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stellarclient.social.SocialClient;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Cosmetics other Stellar players are wearing, fetched from Stellar Social for players near you. */
public final class RemoteCosmetics {
	private static final Map<UUID, Map<Cosmetic.Slot, Cosmetic>> WORN = new HashMap<>();
	private static final Map<UUID, com.stellarclient.cosmetics.trim.TrimColor> TRIM_COLORS = new HashMap<>();
	private static final Map<UUID, Long> ASKED = new HashMap<>();
	private static int ticks;

	private RemoteCosmetics() {
	}

	/** What a player wears: your own Wardrobe for you, what Stellar Social told us for anyone else. */
	public static Cosmetic equipped(Entity entity, Cosmetic.Slot slot) {
		Minecraft mc = Minecraft.getInstance();
		if (entity == null) return null;
		if (mc.player != null && entity.getId() == mc.player.getId()) return Wardrobe.equipped(slot);
		Map<Cosmetic.Slot, Cosmetic> worn = WORN.get(entity.getUUID());
		return worn == null ? null : worn.get(slot);
	}

	/** The colour another player picked for their armor trim, or null. */
	public static com.stellarclient.cosmetics.trim.TrimColor trimColor(Entity entity) {
		return entity == null ? null : TRIM_COLORS.get(entity.getUUID());
	}

	/** True for players Stellar Social told us about: they run Stellar. */
	public static boolean isStellar(UUID uuid) {
		return WORN.containsKey(uuid);
	}

	public static void clear() {
		WORN.clear();
		TRIM_COLORS.clear();
		ASKED.clear();
	}

	/** Every two seconds, asks about players we haven't asked about in the last minute. */
	public static void tick(Minecraft mc) {
		if (mc.level == null || !SocialClient.online() || ++ticks % 40 != 0) return;
		long now = System.currentTimeMillis();
		Set<String> ask = new HashSet<>();
		for (Player p : mc.level.players()) {
			if (p == mc.player) continue;
			Long last = ASKED.get(p.getUUID());
			if (last != null && now - last < 60_000) continue;
			ASKED.put(p.getUUID(), now);
			ask.add(p.getUUID().toString());
			if (ask.size() >= 100) break;
		}
		SocialClient.requestCosmetics(ask);
	}

	/** Players Stellar Social says aren't playing with Stellar right now: no badge, no cosmetics. */
	public static void forget(com.google.gson.JsonArray gone) {
		for (JsonElement e : gone) {
			try {
				UUID uuid = UUID.fromString(e.getAsString());
				WORN.remove(uuid);
				TRIM_COLORS.remove(uuid);
			} catch (RuntimeException ignored) {
				// not a uuid
			}
		}
	}

	public static void receive(JsonObject players) {
		for (Map.Entry<String, JsonElement> e : players.entrySet()) {
			Map<Cosmetic.Slot, Cosmetic> worn = new EnumMap<>(Cosmetic.Slot.class);
			com.stellarclient.cosmetics.trim.TrimColor color = null;
			for (Map.Entry<String, JsonElement> s : e.getValue().getAsJsonObject().entrySet()) {
				if (s.getKey().equals("trim_color")) {
					color = com.stellarclient.cosmetics.trim.TrimColor.byName(s.getValue().getAsString());
					continue;
				}
				try {
					Cosmetic c = Cosmetic.valueOf(s.getValue().getAsString());
					if (c.slot.name().equalsIgnoreCase(s.getKey())) worn.put(c.slot, c);
				} catch (IllegalArgumentException ignored) {
					// a cosmetic this version doesn't have
				}
			}
			try {
				UUID uuid = UUID.fromString(e.getKey());
				WORN.put(uuid, worn);
				if (color != null) TRIM_COLORS.put(uuid, color);
				else TRIM_COLORS.remove(uuid);
			} catch (IllegalArgumentException ignored) {
				// not a uuid
			}
		}
	}
}
