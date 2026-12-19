package com.stellarclient.practice.hub;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which Minecraft version first had each item, block, enchantment and component the hub uses that is newer than
 * 1.21, and what an older version builds instead. The one place to look when the hub runs on an older Minecraft:
 * the builder removes what the running version lacks (it also asks the running game's registries, so anything
 * missing from this table is still caught) and swaps missing blocks for the fallbacks below.
 *
 * Entries are "kind:id"; "*" matches any run of characters ("item:*_spear"). Kinds: item, block, enchantment,
 * component, potion. Ids without a namespace are "minecraft:". The table is also what a test uses to pretend an
 * older version (pretend), so keep it complete for everything the hub data holds.
 */
public final class HubVersions {
	private HubVersions() {
	}

	/** Version, then the things it added. Newest last. */
	private static final String[][] SINCE = {
		{"1.21.2", "item:*_bundle", "item:minecart_improvements"},
		{"1.21.4", "item:resin_brick", "item:resin_clump", "block:resin_*", "item:resin_*", "block:*resin_brick*", "item:*resin_brick*",
			"block:pale_*", "item:pale_*", "block:creaking_heart", "item:creaking_heart", "block:*eyeblossom", "item:*eyeblossom",
			"item:creaking_spawn_egg"},
		{"1.21.5", "item:blue_egg", "item:brown_egg", "block:leaf_litter", "item:leaf_litter", "block:wildflowers", "item:wildflowers",
			"block:bush", "item:bush", "block:firefly_bush", "item:firefly_bush", "block:*_dry_grass", "item:*_dry_grass",
			"block:cactus_flower", "item:cactus_flower", "block:test_*", "item:test_*"},
		{"1.21.6", "block:dried_ghast", "item:dried_ghast", "item:*_harness", "item:happy_ghast_spawn_egg", "item:music_disc_tears"},
		{"1.21.7", "item:music_disc_lava_chicken"},
		{"1.21.9", "item:copper_sword", "item:copper_axe", "item:copper_pickaxe", "item:copper_shovel", "item:copper_hoe",
			"item:copper_helmet", "item:copper_chestplate", "item:copper_leggings", "item:copper_boots", "item:copper_horse_armor",
			"item:copper_nugget", "item:copper_golem_spawn_egg", "block:*copper_chest", "item:*copper_chest",
			"block:*copper_golem_statue", "item:*copper_golem_statue", "block:*copper_bars", "item:*copper_bars",
			"block:*copper_chain", "item:*copper_chain", "block:*copper_lantern", "item:*copper_lantern", "block:copper_torch",
			"block:copper_wall_torch", "item:copper_torch", "block:*_shelf", "item:*_shelf", "block:*_lightning_rod",
			"item:*_lightning_rod", "block:iron_chain", "item:iron_chain"},
		{"1.21.11", "item:*_spear", "enchantment:lunge", "item:*_nautilus_armor", "item:nautilus_spawn_egg",
			"item:zombie_nautilus_spawn_egg", "item:camel_husk_spawn_egg", "item:parched_spawn_egg"},
	};

	/** Blocks an older version builds instead (same properties where they fit), by pattern, first match wins. */
	private static final String[][] FALLBACK = {
		{"iron_chain", "chain"},
		{"*copper_chain", "chain"},
		{"*copper_bars", "iron_bars"},
		{"*copper_lantern", "lantern"},
		{"copper_torch", "torch"},
		{"copper_wall_torch", "wall_torch"},
		{"*copper_chest", "chest"},
		{"*copper_golem_statue", "air"},
		{"*_lightning_rod", "lightning_rod"},
		{"*_shelf", "bookshelf"},
		{"pale_oak_*", "dark_oak_*"},
		{"pale_moss_block", "moss_block"},
		{"pale_moss_carpet", "moss_carpet"},
		{"pale_hanging_moss", "air"},
		{"creaking_heart", "dark_oak_log"},
		{"resin_block", "orange_terracotta"},
		{"chiseled_resin_bricks", "chiseled_red_sandstone"},
		{"resin_brick_*", "brick_*"},
		{"resin_bricks", "bricks"},
		{"resin_clump", "air"},
		{"*eyeblossom", "air"},
		{"leaf_litter", "air"},
		{"wildflowers", "air"},
		{"bush", "short_grass"},
		{"firefly_bush", "short_grass"},
		{"*_dry_grass", "short_grass"},
		{"cactus_flower", "air"},
		{"dried_ghast", "air"},
		{"test_*", "stone"},
	};

	/** Anything else a version lacks becomes this. */
	public static final String LAST_RESORT = "minecraft:stone";

	/**
	 * Game rules were renamed to these ids in 1.21.11; before that they had the camelCase names on the right
	 * (the builder sets rules with /gamerule, so this is all an older version needs). Rules a version doesn't
	 * have are skipped.
	 */
	private static final String[][] RULE_NAMES = {
		{"advance_time", "doDaylightCycle"}, {"advance_weather", "doWeatherCycle"}, {"allow_entering_nether_using_portals", "allowEnteringNetherUsingPortals"},
		{"block_drops", "doTileDrops"}, {"block_explosion_drop_decay", "blockExplosionDropDecay"}, {"command_block_output", "commandBlockOutput"},
		{"command_blocks_work", "commandBlocksEnabled"}, {"drowning_damage", "drowningDamage"}, {"elytra_movement_check", "!disableElytraMovementCheck"},
		{"ender_pearls_vanish_on_death", "enderPearlsVanishOnDeath"}, {"entity_drops", "doEntityDrops"}, {"fall_damage", "fallDamage"},
		{"fire_damage", "fireDamage"}, {"fire_spread_radius_around_player", "doFireTick"}, {"forgive_dead_players", "forgiveDeadPlayers"},
		{"freeze_damage", "freezeDamage"}, {"global_sound_events", "globalSoundEvents"}, {"immediate_respawn", "doImmediateRespawn"},
		{"keep_inventory", "keepInventory"}, {"lava_source_conversion", "lavaSourceConversion"}, {"limited_crafting", "doLimitedCrafting"},
		{"locator_bar", "locatorBar"}, {"log_admin_commands", "logAdminCommands"}, {"max_block_modifications", "commandModificationBlockLimit"},
		{"max_command_forks", "maxCommandForkCount"}, {"max_command_sequence_length", "maxCommandChainLength"}, {"max_entity_cramming", "maxEntityCramming"},
		{"max_snow_accumulation_height", "snowAccumulationHeight"}, {"mob_drops", "doMobLoot"}, {"mob_explosion_drop_decay", "mobExplosionDropDecay"},
		{"mob_griefing", "mobGriefing"}, {"natural_health_regeneration", "naturalRegeneration"}, {"player_movement_check", "!disablePlayerMovementCheck"},
		{"players_nether_portal_creative_delay", "playersNetherPortalCreativeDelay"}, {"players_nether_portal_default_delay", "playersNetherPortalDefaultDelay"},
		{"players_sleeping_percentage", "playersSleepingPercentage"}, {"projectiles_can_break_blocks", "projectilesCanBreakBlocks"}, {"pvp", "pvp"},
		{"raids", "!disableRaids"}, {"random_tick_speed", "randomTickSpeed"}, {"reduced_debug_info", "reducedDebugInfo"}, {"respawn_radius", "spawnRadius"},
		{"send_command_feedback", "sendCommandFeedback"}, {"show_advancement_messages", "announceAdvancements"}, {"show_death_messages", "showDeathMessages"},
		{"spawn_mobs", "doMobSpawning"}, {"spawn_monsters", "spawnMonsters"}, {"spawn_patrols", "doPatrolSpawning"}, {"spawn_phantoms", "doInsomnia"},
		{"spawn_wandering_traders", "doTraderSpawning"}, {"spawn_wardens", "doWardenSpawning"}, {"spawner_blocks_work", "spawnerBlocksEnabled"},
		{"spectators_generate_chunks", "spectatorsGenerateChunks"}, {"spread_vines", "doVinesSpread"}, {"tnt_explodes", "tntExplodes"},
		{"tnt_explosion_drop_decay", "tntExplosionDropDecay"}, {"universal_anger", "universalAnger"}, {"water_source_conversion", "waterSourceConversion"},
	};

	/** A version to pretend to be (tests): newer things in the table count as missing. Null: the running version. */
	public static volatile String pretend = System.getProperty("stellar.hub.pretend");

	/** The Minecraft version the hub is built for: the pretend version, else the running game's. */
	public static String target() {
		String p = pretend;
		return p != null && !p.isBlank() ? p : running();
	}

	/** The running game's version, as Fabric reports it ("1.21.10", "26.3"). */
	public static String running() {
		try {
			return net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
		} catch (Throwable t) {
			return "0";
		}
	}

	/** Compares "1.21.10" style versions by their numbers; anything after the numbers is ignored. */
	public static int compare(String a, String b) {
		int[] x = numbers(a), y = numbers(b);
		for (int i = 0; i < Math.max(x.length, y.length); i++) {
			int p = i < x.length ? x[i] : 0, q = i < y.length ? y[i] : 0;
			if (p != q) return Integer.compare(p, q);
		}
		return 0;
	}

	private static int[] numbers(String v) {
		List<Integer> out = new ArrayList<>();
		for (String part : v.split("[.]")) {
			int n = 0, k = 0;
			while (k < part.length() && Character.isDigit(part.charAt(k))) n = n * 10 + (part.charAt(k++) - '0');
			if (k == 0) break;
			out.add(n);
			if (k < part.length()) break;
		}
		return out.stream().mapToInt(Integer::intValue).toArray();
	}

	static String bare(String id) {
		return id.startsWith("minecraft:") ? id.substring(10) : id;
	}

	static boolean matches(String pattern, String id) {
		if (!pattern.contains("*")) return pattern.equals(id);
		String[] parts = pattern.split("\\*", -1);
		if (!id.startsWith(parts[0])) return false;
		int at = parts[0].length();
		for (int i = 1; i < parts.length - 1; i++) {
			int j = id.indexOf(parts[i], at);
			if (j < 0) return false;
			at = j + parts[i].length();
		}
		String last = parts[parts.length - 1];
		return id.length() - at >= last.length() && id.endsWith(last);
	}

	/** The version that added kind:id, or null when it is in 1.21 (or not in the table). */
	public static String since(String kind, String id) {
		if (id.contains(":") && !id.startsWith("minecraft:")) return null;
		String bare = bare(id);
		for (String[] row : SINCE) {
			for (int i = 1; i < row.length; i++) {
				String e = row[i];
				int c = e.indexOf(':');
				if (e.substring(0, c).equals(kind) && matches(e.substring(c + 1), bare)) return row[0];
			}
		}
		return null;
	}

	/** False when the table says kind:id is newer than the target version. The registries still have the last word. */
	public static boolean allowed(String kind, String id) {
		String s = since(kind, id);
		return s == null || compare(s, target()) <= 0;
	}

	/** The fallback block id for a block the target version lacks, or null. */
	public static String fallback(String id) {
		String bare = bare(id);
		for (String[] f : FALLBACK) {
			if (!matches(f[0], bare)) continue;
			String to = f[1];
			if (to.contains("*")) {
				String[] p = f[0].split("\\*", -1);
				to = to.replace("*", bare.substring(p[0].length(), bare.length() - p[p.length - 1].length()));
			}
			return "minecraft:" + to;
		}
		return null;
	}

	/** The /gamerule name of a 26.x rule id in the target version: "!name" means the old rule is the inverse. */
	public static String ruleName(String id) {
		String bare = bare(id);
		if (compare(target(), "1.21.11") >= 0) return bare;
		for (String[] r : RULE_NAMES) if (r[0].equals(bare)) return r[1];
		return bare;
	}

	/** Every table row, for docs and tests: version, then entries. */
	public static Map<String, List<String>> table() {
		Map<String, List<String>> out = new LinkedHashMap<>();
		for (String[] row : SINCE) out.put(row[0], List.of(row).subList(1, row.length));
		return out;
	}
}
