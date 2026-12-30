package com.stellarclient.module;

import java.util.List;
import java.util.Map;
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

	/**
	 * A sidebar section: its categories, plus (alsoIds) modules from other categories that belong here too when
	 * the section is shown on its own. An unfolded section lists every module as its own card: no group cards,
	 * nothing waiting behind "Show more".
	 */
	public record Section(String id, String name, Set<Category> categories, Set<String> alsoIds, boolean unfolded) {
		public Section(String id, String name, Set<Category> categories) {
			this(id, name, categories, Set.of(), false);
		}
	}

	/** The Optimizations section's id ("performance": kept, since the menu saves the last section by id). */
	public static final String OPTIMIZATIONS = "performance";

	public static final List<Group> GROUPS = List.of(
		new Group("info", "Info Displays", "Ping, speed, clock, biome, TPS, memory and other readouts.",
			List.of("ping", "connection", "speed", "clock", "session", "biome", "direction", "nether_coords", "light_level", "day", "sky_clock", "xp",
				"server", "players", "tps", "memory", "cpu", "frame_time", "resource_packs", "music", "mouse_movement", "stopwatch", "custom_text")),
		new Group("counters", "Item Counters", "Totems, pearls, arrows, gapples, potions and your held item.",
			List.of("totem_counter", "pearl_counter", "arrow_counter", "gapple_counter", "potion_counter", "item_counter",
				"held_item", "elytra", "inventory_hud")),
		new Group("combat_stats", "Combat Stats", "Combo, reach, kill streak, fight timer, totem pops and cooldowns.",
			List.of("combo", "reach", "kill_streak", "fight_timer", "totem_pops", "nametag_pops", "attack_cooldown", "cooldowns")),
		new Group("hit_effects", "Hit & Kill Effects", "Hit markers, hit color, hit particles and sounds, damage numbers and kill effects.",
			List.of("crosshair_indicators", "hit_color", "hit_effects", "damage_indicators", "kill_effects")),
		new Group("alerts", "Alerts", "Warnings for low health, breaking gear, running-out potions and air, a full inventory, server lag, and items you left behind.",
			List.of("low_health", "durability_warning", "potion_alerts", "inventory_full", "death_timer", "air_timer", "server_lag")),
		new Group("chat_macros", "Auto Text", "Hotkeys that send one message each.",
			List.of("auto_text")),
		new Group("reconnect", "Reconnect & Disconnect", "Reconnect after losing connection, and a check before you disconnect.",
			List.of("auto_reconnect", "smart_disconnect")),
		new Group("server_hud", "Server HUD", "The scoreboard, boss bars, titles, Tab list and toasts servers show.",
			List.of("scoreboard", "boss_bar", "titles", "tab_list", "toasts")),
		new Group("movement", "Toggle Sprint, Sneak & Walk", "Sprint, sneak and walk without holding the keys.",
			List.of("toggle_sprint", "toggle_sneak", "auto_walk")));

	/** Shown only with "Show all" or when searching: rarely changed, or reachable from a sidebar button. */
	public static final Set<String> ADVANCED = Set.of("cosmetics", "social", "sync", "workshop", "statistics", "insights",
		"keybinds", "death_waypoints", "overlays", "streamer", "focus", "background_fps", "performance_tweaks");

	/** Recently added modules: their cards wear a NEW! badge and the menu's "New" filter lists them. */
	public static final Set<String> NEW = Set.of("pvp_engine", "connection", "waypoint_markers", "no_fog", "clear_water", "crosshair_indicators", "bow_charge", "tier_tagger",
		"auto_text", "auto_reconnect", "smart_disconnect", "scoreboard", "boss_bar", "titles", "tab_list", "toasts",
		"hitboxes", "block_outline", "hurt_camera", "tnt_timer", "jump_reset",
		"kits", "emotes", "sounds", "clear_lava", "locator_heads",
		"shield_fixes", "lower_shield", "shield_colors", "ability_keys",
		"server_version", "custom_music", "visual_audio",
		"world_look", "chunk_borders", "stopwatch", "custom_text", "hotbar", "scrollable_tooltips",
		"look_at", "item_pickups", "death_timer", "inventory_full", "server_lag", "air_timer", "sky_clock", "light_overlay",
		"auto_walk", "copy_coordinates", "break_reminder", "background_volume");

	public static boolean isNew(Module m) {
		return NEW.contains(m.id());
	}

	public static final List<Section> SECTIONS = List.of(
		new Section("hud", "HUD", Set.of(Category.HUD)),
		new Section("pvp", "PvP", Set.of(Category.PVP, Category.PRACTICE)),
		new Section("visuals", "Visuals", Set.of(Category.VISUALS, Category.COSMETICS)),
		// Everything for FPS in one place: Boost, Borderless, Background FPS Limit, Performance Tweaks, and the
		// FPS, frame time, memory and CPU readouts (those also sit in HUD and Info Displays).
		new Section(OPTIMIZATIONS, "Optimizations", Set.of(Category.PERFORMANCE), Set.of("fps"), true),
		new Section("utility", "Utility", Set.of(Category.MOVEMENT, Category.INVENTORY, Category.CHAT, Category.WORLD,
			Category.ACCESSIBILITY)),
		new Section("more", "Social & more", Set.of(Category.MULTIPLAYER, Category.RECORDING, Category.STATISTICS,
			Category.PROFILES, Category.SETTINGS)));

	/**
	 * Other words players search for, by module id: common PvP slang and names other clients use, so the
	 * menu search finds the module anyway.
	 */
	public static final Map<String, String> ALIASES = Map.ofEntries(
		Map.entry("toggle_sprint", "togglesprint auto sprint ts"),
		Map.entry("sounds", "sound audio volume hit sounds click ui sound pack mute notification"),
		Map.entry("custom_music", "music songs mp3 ogg wav playlist background soundtrack player audio own tracks"),
		Map.entry("visual_audio", "visualize sound effects visual sound subtitles accessibility deaf hearing footsteps radar audio indicators"),
		Map.entry("toggle_sneak", "togglesneak auto sneak crouch shift"),
		Map.entry("fullbright", "gamma brightness night vision light"),
		Map.entry("zoom", "optifine zoom spyglass"),
		Map.entry("freelook", "perspective 360 snaplook look around"),
		Map.entry("crosshair", "reticle aim dot"),
		Map.entry("crosshair_indicators", "hitmarker hit marker kill marker attack indicator cooldown damage direction target hud reach square range"),
		Map.entry("bow_charge", "bow indicator draw arrow power crossbow charge pull overlay"),
		Map.entry("hitboxes", "hitbox hit box f3 b entity boxes outline esp bounding box"),
		Map.entry("keystrokes", "wasd keys key display"),
		Map.entry("cps", "clicks per second click counter"),
		Map.entry("fps", "frames framerate frame rate"),
		Map.entry("boost", "fps boost optimize optimization optimizations lag performance benchmark"),
		Map.entry("performance_tweaks", "fps lag optimize optimization optimizations particles entity distance"),
		Map.entry("background_fps", "fps limit tabbed out minimized unfocused power battery optimization optimizations"),
		Map.entry("borderless_fullscreen", "borderless fullscreen windowed alt tab optimization"),
		Map.entry("armor_status", "armour hud gear"),
		Map.entry("coordinates", "coords xyz position location"),
		Map.entry("potion_effects", "potions status effects buffs"),
		Map.entry("hit_color", "hurt color damage tint red"),
		Map.entry("hit_effects", "hit particles crit sharpness"),
		Map.entry("damage_indicators", "damage numbers"),
		Map.entry("block_outline", "block overlay selection box highlight outline"),
		Map.entry("hurt_camera", "no hurt cam hurtcam damage tilt screen shake"),
		Map.entry("tnt_timer", "tnt countdown fuse timer explosion"),
		Map.entry("jump_reset", "jump reset jumpreset knockback kb velocity"),
		Map.entry("no_fog", "fog render distance"),
		Map.entry("world_look", "time changer weather changer day night clear rain snow thunder sun moon sky"),
		Map.entry("look_at", "waila jade hwyla what am i looking at block info tooltip mob health horse speed jump tool harvest crop"),
		Map.entry("item_pickups", "pickup notifier loot log picked up items collected"),
		Map.entry("death_timer", "despawn timer items grave corpse death countdown recover"),
		Map.entry("inventory_full", "full inventory warning slots free"),
		Map.entry("server_lag", "lag notifier server frozen timeout not responding"),
		Map.entry("air_timer", "oxygen breath bubbles underwater drowning"),
		Map.entry("sky_clock", "world time day night clock moon phase sleep bed ingame time"),
		Map.entry("light_overlay", "light level overlay mob spawn spawnable torch f7 nei dark"),
		Map.entry("auto_walk", "autowalk auto run hold forward w walk"),
		Map.entry("copy_coordinates", "copy coords clipboard position share location"),
		Map.entry("break_reminder", "rest stretch water playtime health reminder"),
		Map.entry("background_volume", "mute background tabbed out quiet sound unfocused"),
		Map.entry("chunk_borders", "f3 g chunk grid border lines"),
		Map.entry("stopwatch", "timer speedrun chronometer clock"),
		Map.entry("custom_text", "own text label watermark placeholder"),
		Map.entry("hotbar", "scroll wheel slot lock locked slots item lock drop wrap reverse"),
		Map.entry("scrollable_tooltips", "tooltip scroll lore long item description"),
		Map.entry("locator_heads", "locator bar heads faces players dots waypoints"),
		Map.entry("clear_water", "underwater fog water"),
		Map.entry("clear_lava", "lava fog see in lava nether dark"),
		Map.entry("minimap", "map radar"),
		Map.entry("waypoints", "markers points"),
		Map.entry("low_health", "health hp warning"),
		Map.entry("streamer", "hide names privacy stream"),
		Map.entry("ping", "latency ms"),
		Map.entry("scoreboard", "sidebar score numbers objective server hud"),
		Map.entry("boss_bar", "bossbar boss health wither dragon server hud"),
		Map.entry("titles", "title subtitle server hud"),
		Map.entry("tab_list", "tab tablist player list ping heads server hud"),
		Map.entry("toasts", "advancements recipes tutorial popups notifications"),
		Map.entry("totem_counter", "totems"),
		Map.entry("pearl_counter", "pearls ender"),
		Map.entry("pvp_optimizer", "1.8 hit delay"),
		Map.entry("lower_shield", "low shield lowered shield smaller shield offhand position"),
		Map.entry("shield_colors", "shieldstatus shield status colour color red green disabled cooldown axe ready blocking raising tint"),
		Map.entry("shield_fixes", "shieldfixes shield fix block blocking animation raised shield sound axe break disable desync"),
		Map.entry("item_view", "held item size item position"),
		Map.entry("overlays", "fire overlay pumpkin"),
		Map.entry("ability_keys", "ability abilities command keys commandkeys hotkey macro bind key spell power smp cycle combo"),
		Map.entry("auto_text", "autotext hotkey macro chat key bind message command rq requeue duel"),
		Map.entry("auto_reconnect", "reconnect rejoin disconnected kicked timed out"),
		Map.entry("smart_disconnect", "confirm disconnect quit leave server"),
		Map.entry("camera", "fov bobbing shake"),
		Map.entry("customize", "theme themes colors colours accent dark light skin style look appearance ui scale gui size density compact layout hud style personalize"),
		Map.entry("emotes", "emote wheel dance wave sit clap gg salute bow animation"),
		Map.entry("tier_tagger", "mctiers tiers tier list tiertagger ranks ht1 lt3 nametag tab"),
		Map.entry("server_version", "viafabricplus via version versions protocol 1.21 old server older multiversion multi version join any version"),
		Map.entry("kits", "kit loadout creative inventory save load hotbar preset gear"));

	public static String aliases(Module m) {
		return ALIASES.getOrDefault(m.id(), "");
	}

	public static Group groupOf(Module m) {
		for (Group g : GROUPS) if (g.memberIds().contains(m.id())) return g;
		return null;
	}

	public static boolean advanced(Module m) {
		return ADVANCED.contains(m.id());
	}
}
