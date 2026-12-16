package com.stellarclient.module;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * How the Right Shift menu stays uncluttered.
 *
 * Related small modules share one card (a group) that opens to list them; each one still works,
 * and sits on the HUD, on its own. Rarely used modules only appear with "Show all" (or in search).
 * The menu's sidebar folds the categories into a few sections.
 */
public final class ModuleGroups {
	private ModuleGroups() {
	}

	public record Group(String id, String name, String description, List<String> memberIds) {
		public List<Module> members() {
			return memberIds.stream().map(Modules::byId).filter(Objects::nonNull).toList();
		}

		public long enabledCount() {
			return members().stream().filter(m -> m.enabled).count();
		}
	}

	public record Section(String id, String name, Set<Category> categories) {
	}

	public static final List<Group> GROUPS = List.of(
		new Group("info", "Info Displays", "Ping, speed, clock, biome, TPS, memory and other readouts.",
			List.of("ping", "connection", "speed", "clock", "session", "biome", "direction", "nether_coords", "light_level", "day", "xp",
				"server", "players", "tps", "memory", "cpu", "frame_time", "resource_packs", "music", "mouse_movement")),
		new Group("counters", "Item Counters", "Totems, pearls, arrows, gapples, potions and your held item.",
			List.of("totem_counter", "pearl_counter", "arrow_counter", "gapple_counter", "potion_counter", "item_counter",
				"held_item", "elytra", "inventory_hud")),
		new Group("combat_stats", "Combat Stats", "Combo, reach, kill streak, fight timer, totem pops and cooldowns.",
			List.of("combo", "reach", "kill_streak", "fight_timer", "totem_pops", "nametag_pops", "attack_cooldown", "cooldowns")),
		new Group("hit_effects", "Hit & Kill Effects", "Hit color, hit particles and sounds, damage numbers and kill effects.",
			List.of("hit_color", "hit_effects", "damage_indicators", "kill_effects")),
		new Group("alerts", "Alerts", "Warnings for low health, breaking gear and running-out potions.",
			List.of("low_health", "durability_warning", "potion_alerts")),
		new Group("movement", "Toggle Sprint & Sneak", "Sprint and sneak without holding the keys.",
			List.of("toggle_sprint", "toggle_sneak")));

	/** Shown only with "Show all" or when searching: rarely changed, or reachable from a sidebar button. */
	public static final Set<String> ADVANCED = Set.of("cosmetics", "social", "sync", "workshop", "statistics", "insights",
		"keybinds", "death_waypoints", "overlays", "streamer", "focus", "background_fps", "performance_tweaks");

	public static final List<Section> SECTIONS = List.of(
		new Section("hud", "HUD", Set.of(Category.HUD)),
		new Section("pvp", "PvP", Set.of(Category.PVP, Category.PRACTICE)),
		new Section("visuals", "Visuals", Set.of(Category.VISUALS, Category.COSMETICS)),
		new Section("performance", "Performance", Set.of(Category.PERFORMANCE)),
		new Section("utility", "Utility", Set.of(Category.MOVEMENT, Category.INVENTORY, Category.CHAT, Category.WORLD,
			Category.ACCESSIBILITY)),
		new Section("more", "Social & more", Set.of(Category.MULTIPLAYER, Category.RECORDING, Category.STATISTICS,
			Category.PROFILES, Category.SETTINGS)));

	public static Group groupOf(Module m) {
		for (Group g : GROUPS) if (g.memberIds().contains(m.id())) return g;
		return null;
	}

	public static boolean advanced(Module m) {
		return ADVANCED.contains(m.id());
	}
}
