package com.stellarclient.sync;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stellarclient.StellarClient;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Modules;
import com.stellarclient.social.Notifications;
import com.stellarclient.social.SocialClient;
import com.stellarclient.stats.StellarStats;
import com.stellarclient.waypoints.Waypoints;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Stellar Sync: backs your Stellar settings up to your Stellar Social account and restores them on another PC.
 * Covers every module's settings and HUD layout, profiles, waypoints, the wardrobe and statistics.
 */
public final class StellarSync {
	private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("stellar");
	/** Files Stellar Sync carries, relative to config/stellar. Profiles are added by name. */
	private static final List<String> FILES = List.of("wardrobe.json", "waypoints.json", "statistics.json", "emotes.json");
	private static final Pattern PROFILE = Pattern.compile("profiles/[A-Za-z0-9 _.-]{1,40}\\.json");
	private static final int AUTO_EVERY_TICKS = 20 * 60 * 5;

	/** When the cloud copy was saved, from the server (0 = none or unknown). */
	public static long cloudAt;
	/** When we last heard from the server about Sync. */
	public static long lastReplyAt;
	public static String status = "";
	private static boolean restoreRequested;
	private static String lastPushed = "";
	private static int ticks;

	private StellarSync() {
	}

	/** Everything to back up, as one JSON object. */
	public static JsonObject collect() {
		StellarConfig.save();
		Wardrobe.save();
		StellarStats.save();
		JsonObject data = new JsonObject();
		data.addProperty("version", 1);
		data.add("modules", StellarConfig.modulesToJson());
		JsonObject files = new JsonObject();
		for (String name : FILES) read(name, files);
		try (Stream<Path> profiles = Files.list(DIR.resolve("profiles"))) {
			profiles.filter(p -> p.getFileName().toString().endsWith(".json"))
				.forEach(p -> read("profiles/" + p.getFileName(), files));
		} catch (IOException ignored) {
			// no profiles yet
		}
		data.add("files", files);
		return data;
	}

	private static void read(String name, JsonObject into) {
		Path file = DIR.resolve(name);
		try {
			if (Files.isRegularFile(file)) into.addProperty(name, Files.readString(file));
		} catch (IOException e) {
			StellarClient.LOGGER.warn("Stellar Sync couldn't read {}", name, e);
		}
	}

	public static void push(boolean announce) {
		if (!SocialClient.online()) {
			status = SocialClient.unavailableText() + ".";
			return;
		}
		JsonObject data = collect();
		lastPushed = data.toString();
		SocialClient.send("sync_push", "data", data);
		status = "Backing up…";
		if (announce) Notifications.toast("Stellar Sync", "Backing up your settings…", 0xFF22D3EE);
	}

	/** Asks for the cloud copy and applies it when it arrives. */
	public static void restore() {
		if (!SocialClient.online()) {
			status = SocialClient.unavailableText() + ".";
			return;
		}
		restoreRequested = true;
		status = "Restoring…";
		SocialClient.send("sync_pull");
	}

	/** Asks when the cloud copy was saved, without applying it. */
	public static void refresh() {
		if (SocialClient.online()) SocialClient.send("sync_pull");
	}

	// ---- replies from Stellar Social (on the client thread) ----

	public static void onSaved(long at) {
		cloudAt = at;
		lastReplyAt = System.currentTimeMillis();
		status = "Backed up.";
	}

	public static void onData(JsonElement data, long at) {
		cloudAt = at;
		lastReplyAt = System.currentTimeMillis();
		if (!restoreRequested) return;
		restoreRequested = false;
		if (data == null || !data.isJsonObject()) {
			status = "Nothing backed up yet.";
			Notifications.toast("Stellar Sync", "There's no backup on this account yet.", 0xFFFACC15);
			return;
		}
		apply(data.getAsJsonObject());
		status = "Restored.";
		Notifications.toast("Stellar Sync", "Your settings were restored from the cloud.", 0xFF4ADE80);
	}

	/** Writes the backed-up files and settings over the local ones. */
	static void apply(JsonObject data) {
		if (data.has("files") && data.get("files").isJsonObject()) {
			for (var e : data.getAsJsonObject("files").entrySet()) {
				String name = e.getKey();
				if (!FILES.contains(name) && !PROFILE.matcher(name).matches()) continue; // only files Stellar owns
				try {
					Path file = DIR.resolve(name).normalize();
					if (!file.startsWith(DIR)) continue;
					Files.createDirectories(file.getParent());
					Files.writeString(file, e.getValue().getAsString());
				} catch (IOException | RuntimeException ex) {
					StellarClient.LOGGER.warn("Stellar Sync couldn't restore {}", name, ex);
				}
			}
		}
		if (data.has("modules") && data.get("modules").isJsonObject()) {
			StellarConfig.applyModules(data.getAsJsonObject("modules"));
			StellarConfig.save();
		}
		Wardrobe.load();
		com.stellarclient.emotes.EmoteWheel.reload();
		Waypoints.reload();
		StellarStats.reload();
		SocialClient.syncCosmetics();
	}

	/** Automatic backups every few minutes while something changed. */
	public static void tick(Minecraft mc) {
		if (!Modules.SYNC.auto.get() || !SocialClient.online()) return;
		if (++ticks < AUTO_EVERY_TICKS) return;
		ticks = 0;
		JsonObject data = collect();
		String text = data.toString();
		if (text.equals(lastPushed)) return;
		lastPushed = text;
		SocialClient.send("sync_push", "data", data);
	}
}
