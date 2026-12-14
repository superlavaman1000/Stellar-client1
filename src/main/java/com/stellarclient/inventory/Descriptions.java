package com.stellarclient.inventory;

import java.util.HashMap;
import java.util.Map;

/** Short plain-English descriptions of vanilla enchantments and effects, shown in tooltips. */
public final class Descriptions {
	private static final Map<String, String> ENCHANTMENTS = new HashMap<>();
	private static final Map<String, String> EFFECTS = new HashMap<>();

	static {
		String[][] enchantments = {
			{"protection", "Less damage from most sources"},
			{"fire_protection", "Less fire damage and shorter burning"},
			{"feather_falling", "Less fall damage"},
			{"blast_protection", "Less explosion damage and knockback"},
			{"projectile_protection", "Less damage from arrows and other projectiles"},
			{"respiration", "Breathe longer underwater"},
			{"aqua_affinity", "Mine at normal speed underwater"},
			{"thorns", "Hurts attackers who hit you"},
			{"depth_strider", "Walk faster underwater"},
			{"frost_walker", "Freezes water under your feet"},
			{"binding_curse", "Can't be taken off once worn"},
			{"soul_speed", "Walk faster on soul sand and soul soil"},
			{"swift_sneak", "Walk faster while sneaking"},
			{"sharpness", "More melee damage"},
			{"smite", "More damage to undead mobs"},
			{"bane_of_arthropods", "More damage to spiders, bees and other arthropods"},
			{"knockback", "Knocks targets further back"},
			{"fire_aspect", "Sets targets on fire"},
			{"looting", "Mobs drop more loot"},
			{"sweeping_edge", "Sweep attacks hit harder"},
			{"efficiency", "Mines faster"},
			{"silk_touch", "Blocks drop themselves"},
			{"unbreaking", "Loses durability more slowly"},
			{"fortune", "More drops from ores and crops"},
			{"power", "Arrows deal more damage"},
			{"punch", "Arrows knock targets back"},
			{"flame", "Arrows set targets on fire"},
			{"infinity", "Shooting doesn't use up normal arrows"},
			{"luck_of_the_sea", "Better fishing loot"},
			{"lure", "Fish bite sooner"},
			{"loyalty", "The trident returns after being thrown"},
			{"impaling", "More trident damage to sea creatures"},
			{"riptide", "Launches you with the trident in water or rain"},
			{"channeling", "Strikes lightning on hit during thunderstorms"},
			{"multishot", "Fires three arrows at once"},
			{"quick_charge", "Loads the crossbow faster"},
			{"piercing", "Arrows go through several targets"},
			{"density", "Smash attacks deal more damage per block fallen"},
			{"breach", "Hits ignore part of the target's armor"},
			{"wind_burst", "Launches you upward after a smash attack"},
			{"lunge", "Spear jabs push you forward"},
			{"mending", "Collected XP repairs the item"},
			{"vanishing_curse", "Disappears when you die"},
		};
		for (String[] e : enchantments) ENCHANTMENTS.put("minecraft:" + e[0], e[1]);

		String[][] effects = {
			{"speed", "Move faster"},
			{"slowness", "Move slower"},
			{"haste", "Mine and attack faster"},
			{"mining_fatigue", "Mine and attack slower"},
			{"strength", "Melee attacks deal more damage"},
			{"instant_health", "Heals at once"},
			{"instant_damage", "Hurts at once"},
			{"jump_boost", "Jump higher, take less fall damage"},
			{"nausea", "The screen wobbles"},
			{"regeneration", "Heals over time"},
			{"resistance", "Take less damage"},
			{"fire_resistance", "Immune to fire and lava"},
			{"water_breathing", "Breathe underwater"},
			{"invisibility", "Others can't see you (armor still shows)"},
			{"blindness", "You can barely see and can't sprint"},
			{"night_vision", "See in the dark"},
			{"hunger", "Hunger drains faster"},
			{"weakness", "Melee attacks deal less damage"},
			{"poison", "Hurts over time, but won't kill"},
			{"wither", "Hurts over time, and can kill"},
			{"health_boost", "Extra maximum health"},
			{"absorption", "Golden hearts that soak up damage"},
			{"saturation", "Refills hunger"},
			{"glowing", "Outlined through walls"},
			{"levitation", "Float upward"},
			{"luck", "Better loot from chests and fishing"},
			{"unluck", "Worse loot from chests and fishing"},
			{"slow_falling", "Fall slowly, no fall damage"},
			{"conduit_power", "Breathe, see and mine faster underwater"},
			{"dolphins_grace", "Swim much faster"},
			{"bad_omen", "Starts a raid or trial omen"},
			{"hero_of_the_village", "Villagers give discounts"},
			{"darkness", "The light pulses dark"},
			{"trial_omen", "Trial spawners become ominous"},
			{"raid_omen", "A raid is about to start"},
			{"wind_charged", "Bursts out wind when you die"},
			{"weaving", "Leaves cobwebs when you die"},
			{"oozing", "Leaves slimes when you die"},
			{"infested", "Sometimes spawns silverfish when hurt"},
		};
		for (String[] e : effects) EFFECTS.put("minecraft:" + e[0], e[1]);
	}

	private Descriptions() {
	}

	/** The description of an enchantment by its id, like "minecraft:sharpness", or null. */
	public static String enchantment(String id) {
		return ENCHANTMENTS.get(id);
	}

	/** The description of an effect by its id, like "minecraft:speed", or null. */
	public static String effect(String id) {
		return EFFECTS.get(id);
	}
}
