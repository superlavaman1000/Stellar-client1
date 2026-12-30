package com.stellarclient.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.social.Notifications;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Keeps Stellar inside each server's rules. On a server whose rules forbid a feature (Freelook on Hypixel,
 * for example), that module is switched off while you're there and comes back when you leave.
 *
 * Also honours what servers say themselves: Xaero's fair-play codes in chat, the tab list or the MOTD
 * (no cave mode or radar; no minimap at all), and the reduced debug info flag (no coordinates on screen).
 */
public final class ServerRules {
	/** One server's rules. */
	public record Rule(String name, List<String> match, Set<String> off, String why) {
		boolean matches(String host) {
			for (String m : match) if (host.equals(m) || host.endsWith("." + m)) return true;
			return false;
		}
	}

	/** Features a rule can name besides whole modules. The launcher's server-rules test reads this list. */
	public static final Set<String> PARTS = Set.of("minimap_radar", "minimap_caves", "crystal_optimizer");

	private static List<Rule> rules = List.of();
	/** The rule for the server you're on, or null. */
	private static Rule current;
	/** Host we last applied rules for ("" for singleplayer), so we notice joins. */
	private static String appliedFor;
	/** Modules switched off by the current rule, with whether they were on before. */
	private static final Map<Module, Boolean> SUSPENDED = new LinkedHashMap<>();

	/** Xaero's "fair play" code: no cave mode and no players or mobs on the map. */
	public static final String FAIR_PLAY_CODE = "§f§a§i§r§x§a§e§r§o";
	/** Xaero's "no minimap" code: no minimap at all. */
	public static final String NO_MINIMAP_CODE = "§n§o§m§i§n§i§m§a§p";
	/** What the server you're on asked for with those codes; cleared when you leave or join another. */
	private static boolean fairPlay;
	private static boolean noMinimap;

	private ServerRules() {
	}

	public static void load() {
		StellarData.load("server-rules.json", ServerRules::read);
	}

	/** Listens for Xaero's fair-play codes in chat and system messages, and forgets them on leaving. */
	public static void register() {
		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> onServerText(message));
		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.CHAT.register((message, signed, sender, bound, received) -> onServerText(message));
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(ServerRules::resetServerSignals));
	}

	public static void read(JsonObject json) {
		List<Rule> list = new ArrayList<>();
		if (json.has("servers")) {
			for (JsonElement e : json.getAsJsonArray("servers")) {
				// Fields this version doesn't know (source, read, note) are for people; a broken entry is left out.
				try {
					JsonObject o = e.getAsJsonObject();
					List<String> match = new ArrayList<>();
					o.getAsJsonArray("match").forEach(m -> match.add(m.getAsString().toLowerCase(Locale.ROOT)));
					Set<String> off = new java.util.HashSet<>();
					o.getAsJsonArray("off").forEach(m -> off.add(m.getAsString()));
					list.add(new Rule(o.get("name").getAsString(), match, off, o.has("why") ? o.get("why").getAsString() : ""));
				} catch (RuntimeException ex) {
					com.stellarclient.StellarClient.LOGGER.warn("Skipped a server rule that couldn't be read: {}", ex.toString());
				}
			}
		}
		rules = list;
		appliedFor = null; // re-apply on the next tick
	}

	/** The server's host name without port, lower case; "" in singleplayer or the menus. */
	public static String host(Minecraft mc) {
		if (mc.getCurrentServer() == null || mc.hasSingleplayerServer()) return "";
		String ip = mc.getCurrentServer().ip.toLowerCase(Locale.ROOT).trim();
		int colon = ip.lastIndexOf(':');
		if (colon > 0 && ip.indexOf(':') == colon) ip = ip.substring(0, colon); // drop the port
		while (ip.endsWith(".")) ip = ip.substring(0, ip.length() - 1);
		return ip;
	}

	public static void tick(Minecraft mc) {
		String host = mc.level == null ? "" : host(mc);
		if (host.equals(appliedFor)) return;
		appliedFor = host;
		apply(host, true);
	}

	/** Switches to the rules for host ("" = none). Public for the game tests. */
	public static void apply(String host, boolean announce) {
		lift();
		Rule rule = null;
		for (Rule r : rules) if (!host.isEmpty() && r.matches(host)) rule = r;
		if (rule != null) enforce(rule, announce);
	}

	/** Puts back what the server's rules switched off. */
	private static void lift() {
		current = null;
		for (Map.Entry<Module, Boolean> e : SUSPENDED.entrySet()) if (e.getValue()) e.getKey().setEnabled(true);
		SUSPENDED.clear();
	}

	/** Runs {@code load}, which sets modules from a profile or config, so it can't switch on what this server forbids. */
	public static void whileLoading(Runnable load) {
		whileLoading(load, true);
	}

	/** The same; {@code announce}: say again what is off here. */
	public static void whileLoading(Runnable load, boolean announce) {
		Rule rule = current;
		lift();
		try {
			load.run();
		} finally {
			if (rule != null) enforce(rule, announce);
		}
	}

	private static void enforce(Rule rule, boolean announce) {
		current = rule;
		List<String> turnedOff = new ArrayList<>();
		for (Module m : Modules.all()) {
			if (!rule.off().contains(m.id())) continue;
			SUSPENDED.put(m, m.enabled);
			if (m.enabled) {
				m.setEnabled(false);
				turnedOff.add(m.name());
			}
		}
		boolean minimapOn = Modules.all().stream().anyMatch(m -> m.id().equals("minimap") && m.enabled);
		if (rule.off().contains("minimap_radar") && minimapOn) turnedOff.add("the minimap radar");
		if (rule.off().contains("minimap_caves") && !rule.off().contains("minimap") && minimapOn && cavesOn()) turnedOff.add("the minimap's cave mode");
		if (rule.off().contains("clear_lava") && Modules.NO_FOG.enabled && Modules.NO_FOG.lava.get()) turnedOff.add("No Fog in lava");
		if (rule.off().contains("crystal_optimizer") && Modules.PVP_ENGINE.enabled && Modules.PVP_ENGINE.crystalOptimizer.get()) turnedOff.add("the Crystal Optimizer");
		if (announce && !turnedOff.isEmpty()) {
			Notifications.toast(rule.name() + " rules", join(turnedOff) + (turnedOff.size() == 1 ? " is" : " are") + " off on this server.", 0xFFFACC15);
		}
	}

	/** False when the server you're on forbids this feature (a module id, or one of {@link #PARTS}). */
	public static boolean allows(String feature) {
		if (fairPlay && (feature.equals("minimap_radar") || feature.equals("minimap_caves"))) return false;
		return current == null || !current.off().contains(feature);
	}

	// ---- what the server says itself ----

	/** False while the server sent Xaero's "no minimap" code. */
	public static boolean minimapAllowed() {
		return !noMinimap;
	}

	/** True when the server set reduced debug info: Stellar then shows no coordinates (or biome) either. */
	public static boolean hidesCoordinates(Minecraft mc) {
		return mc.player != null && mc.player.isReducedDebugInfo();
	}

	/** A new server connection (or leaving one): forget the last server's fair-play codes. */
	public static void resetServerSignals() {
		fairPlay = false;
		noMinimap = false;
	}

	/** Chat and system messages, the tab list header and footer, and the MOTD: looks for Xaero's codes. */
	public static void onServerText(Component text) {
		if (text == null) return;
		String s = text.getString();
		if (s.indexOf('§') < 0) return;
		if (!fairPlay && s.contains(FAIR_PLAY_CODE)) {
			fairPlay = true;
			if (minimapOn() && (radarOn() || cavesOn())) {
				Notifications.toast("Server rules", "Cave mode and players and mobs on the map are off on this server.", 0xFFFACC15);
			}
		}
		if (!noMinimap && s.contains(NO_MINIMAP_CODE)) {
			noMinimap = true;
			if (minimapOn()) Notifications.toast("Server rules", "The minimap is off on this server.", 0xFFFACC15);
		}
	}

	private static boolean minimapOn() {
		return Modules.byId("minimap") instanceof com.stellarclient.map.MinimapModule m && m.enabled;
	}

	private static boolean radarOn() {
		return Modules.byId("minimap") instanceof com.stellarclient.map.MinimapModule m && (m.players.get() || m.mobs.get());
	}

	private static boolean cavesOn() {
		return Modules.byId("minimap") instanceof com.stellarclient.map.MinimapModule m && !m.caves.is("Off");
	}

	/** Why a module can't be switched on here, or null when it can. */
	public static String blockedNote(Module m) {
		return allows(m.id()) ? null : "Off on " + current.name() + ": its rules don't allow it.";
	}

	// ---- "may not be allowed on some servers" ----

	/** The tag the Stellar menu shows on modules and settings that many servers' rules forbid. */
	public static final String CAUTION = "May not be allowed on some servers";

	/** Whole modules that many servers forbid: they show what you couldn't otherwise see or change the camera. */
	private static java.util.Set<Module> cautionModules;
	/** Single settings that many servers forbid (the rest of their module is fine). */
	private static java.util.Set<com.stellarclient.setting.Setting<?>> cautionSettings;

	private static void cautionLists() {
		if (cautionModules != null) return;
		java.util.Set<Module> mods = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
		mods.add(Modules.FREELOOK);           // looking around without turning
		mods.add(Modules.DAMAGE_INDICATORS);  // other players' health changes
		mods.add(Modules.CLEAR_LAVA);         // seeing through lava
		mods.add(Modules.AUTO_WALK);          // moving without a key held
		java.util.Set<com.stellarclient.setting.Setting<?>> settings = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
		settings.add(Modules.PVP_ENGINE.crystalOptimizer);      // removes crystals before the server confirms
		settings.add(Modules.CROSSHAIR_INDICATORS.reachSquare); // tells you when a target is in reach
		settings.add(Modules.CROSSHAIR_INDICATORS.targetInfo);  // the enemy's health
		settings.add(Modules.SHIELD_COLORS.others);           // works out other players' shield cooldowns
		settings.add(Modules.NO_FOG.lava);                      // seeing through lava
		if (Modules.byId("minimap") instanceof com.stellarclient.map.MinimapModule map) {
			settings.add(map.players);                          // radar
			settings.add(map.mobs);
			settings.add(map.caves);                            // seeing caves through the ground
		}
		cautionSettings = settings;
		cautionModules = mods;
	}

	/** Whether a whole module is commonly disallowed (the menu tags it {@link #CAUTION}). */
	public static boolean caution(Module m) {
		cautionLists();
		return cautionModules.contains(m);
	}

	/** Whether one setting is commonly disallowed (the menu tags its row {@link #CAUTION}). */
	public static boolean caution(com.stellarclient.setting.Setting<?> s) {
		cautionLists();
		return cautionSettings.contains(s);
	}

	/** Module states as they were before this server's rules, for saving the config. */
	public static Boolean savedState(Module m) {
		return SUSPENDED.get(m);
	}

	/** True (and tells the player why) when a module may not be switched on here. */
	public static boolean blockEnable(Module m) {
		if (allows(m.id())) return false;
		Notifications.toast(m.name(), blockedNote(m), 0xFFFACC15);
		return true;
	}

	public static String currentName() {
		return current == null ? null : current.name();
	}

	private static String join(List<String> names) {
		if (names.size() == 1) return names.get(0);
		return String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
	}
}
