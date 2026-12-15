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

/**
 * Keeps Stellar inside each server's rules. On a server whose rules forbid a feature (Freelook on Hypixel,
 * for example), that module is switched off while you're there and comes back when you leave.
 */
public final class ServerRules {
	/** One server's rules. */
	public record Rule(String name, List<String> match, Set<String> off, String why) {
		boolean matches(String host) {
			for (String m : match) if (host.equals(m) || host.endsWith("." + m)) return true;
			return false;
		}
	}

	private static List<Rule> rules = List.of();
	/** The rule for the server you're on, or null. */
	private static Rule current;
	/** Host we last applied rules for ("" for singleplayer), so we notice joins. */
	private static String appliedFor;
	/** Modules switched off by the current rule, with whether they were on before. */
	private static final Map<Module, Boolean> SUSPENDED = new LinkedHashMap<>();

	private ServerRules() {
	}

	public static void load() {
		StellarData.load("server-rules.json", ServerRules::read);
	}

	public static void read(JsonObject json) {
		List<Rule> list = new ArrayList<>();
		if (json.has("servers")) {
			for (JsonElement e : json.getAsJsonArray("servers")) {
				JsonObject o = e.getAsJsonObject();
				List<String> match = new ArrayList<>();
				o.getAsJsonArray("match").forEach(m -> match.add(m.getAsString().toLowerCase(Locale.ROOT)));
				Set<String> off = new java.util.HashSet<>();
				o.getAsJsonArray("off").forEach(m -> off.add(m.getAsString()));
				list.add(new Rule(o.get("name").getAsString(), match, off, o.has("why") ? o.get("why").getAsString() : ""));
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
		// Put back what the last server's rules switched off.
		current = null;
		for (Map.Entry<Module, Boolean> e : SUSPENDED.entrySet()) if (e.getValue()) e.getKey().setEnabled(true);
		SUSPENDED.clear();

		Rule rule = null;
		for (Rule r : rules) if (!host.isEmpty() && r.matches(host)) rule = r;
		if (rule == null) return;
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
		if (announce && !turnedOff.isEmpty()) {
			Notifications.toast(rule.name() + " rules", join(turnedOff) + (turnedOff.size() == 1 ? " is" : " are") + " off on this server.", 0xFFFACC15);
		}
	}

	/** False when the server you're on forbids this feature (a module id, or minimap_radar). */
	public static boolean allows(String feature) {
		return current == null || !current.off().contains(feature);
	}

	/** Why a module can't be switched on here, or null when it can. */
	public static String blockedNote(Module m) {
		return allows(m.id()) ? null : "Off on " + current.name() + ": its rules don't allow it.";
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
