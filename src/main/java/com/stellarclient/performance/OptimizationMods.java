package com.stellarclient.performance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The performance mods the launcher's Optimizations tab offers (launcher/src/main/optimizations.js), and which of
 * them this game has loaded. The menu's Optimizations section names them in its heading.
 */
public final class OptimizationMods {
	private OptimizationMods() {
	}

	/** fabric.mod.json id -> name, in the launcher's order. */
	private static final Map<String, String> KNOWN = new LinkedHashMap<>();

	static {
		KNOWN.put("sodium", "Sodium");
		KNOWN.put("lithium", "Lithium");
		KNOWN.put("ferritecore", "FerriteCore");
		KNOWN.put("immediatelyfast", "ImmediatelyFast");
		KNOWN.put("entityculling", "Entity Culling");
		KNOWN.put("moreculling", "More Culling");
		KNOWN.put("dynamic_fps", "Dynamic FPS");
		KNOWN.put("sodium-extra", "Sodium Extra");
		KNOWN.put("fastipping", "Fast IP Ping");
		KNOWN.put("scalablelux", "ScalableLux");
	}

	private static List<String> loaded;

	/** Names of the optimization mods loaded in this game (worked out once: mods can't change while it runs). */
	public static List<String> loaded() {
		if (loaded == null) {
			List<String> out = new ArrayList<>();
			try {
				for (Map.Entry<String, String> e : KNOWN.entrySet()) if (FabricLoader.getInstance().isModLoaded(e.getKey())) out.add(e.getValue());
			} catch (Throwable t) {
				// no loader to ask: say nothing
			}
			loaded = List.copyOf(out);
		}
		return loaded;
	}

	/** One line for the Optimizations heading: "Sodium, Lithium + 3 more loaded", or where to get them. */
	public static String summary() {
		List<String> names = loaded();
		if (names.isEmpty()) return "No FPS mods loaded: add them in the launcher's Optimizations tab";
		if (names.size() <= 2) return String.join(", ", names) + " loaded";
		return names.get(0) + ", " + names.get(1) + " + " + (names.size() - 2) + " more loaded";
	}
}
