package com.stellarclient.configs;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stellarclient.StellarClient;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Public configs catalogue: setups recreated from the settings well-known players have shared publicly
 * (videos, posts, settings pages), each with its sources. It ships inside the mod and is refreshed from the
 * repository on GitHub when a newer revision is there, so new configs appear without an update.
 */
public final class PublicConfigs {
	private static final String BUNDLED = "/assets/stellar/configs/public.json";
	private static final String REMOTE = "https://raw.githubusercontent.com/superlavaman1000/Stellar-client1/main/src/main/resources" + BUNDLED;

	/** A resource pack a config uses, and its official download page (null when there isn't one). */
	public record PackLink(String name, String url) {
		static PackLink fromJson(JsonObject o) {
			return new PackLink(str(o, "name", "Resource pack"), httpUrl(str(o, "url", null)));
		}
	}

	/** A source the settings were taken from. */
	public record Source(String label, String url) {
	}

	/** One public config. Game values are in Minecraft's own units (sensitivity 0..1, gamma 0..1, GUI scale 0 = auto). */
	public record PublicConfig(String id, String name, String mode, String client, String channel, String note,
		JsonObject game, JsonObject keybinds, List<PackLink> packs, List<Source> sources, String checked) {

		/** The config this downloads as: game settings, keybinds and packs (packs are matched by name to ones you have). */
		public Configs.Config toConfig(String saveAs) {
			JsonObject data = new JsonObject();
			if (game.size() > 0) data.add(Configs.Part.GAME.id, game.deepCopy());
			if (keybinds.size() > 0) {
				// Creators list the keys they changed: start from Minecraft's defaults so nothing left over from
				// your own binds clashes with theirs. Stellar's and other mods' keys stay as they are.
				JsonObject all = new JsonObject();
				for (net.minecraft.client.KeyMapping k : net.minecraft.client.Minecraft.getInstance().options.keyMappings) {
					//? if <1.21.2 {
					/*if (k.getCategory().startsWith("key.categories.")) all.addProperty(k.getName(), k.getDefaultKey().getName());
					*///?} else
					if ("minecraft".equals(k.getCategory().id().getNamespace())) all.addProperty(k.getName(), k.getDefaultKey().getName());
				}
				keybinds.entrySet().forEach(e -> all.add(e.getKey(), e.getValue()));
				JsonObject keys = new JsonObject();
				keys.add("minecraft", all);
				data.add(Configs.Part.KEYBINDS.id, keys);
			}
			if (!packs.isEmpty()) {
				JsonArray wanted = new JsonArray();
				for (PackLink p : packs) {
					JsonObject o = new JsonObject();
					o.addProperty("name", p.name());
					if (p.url() != null) o.addProperty("url", p.url());
					wanted.add(o);
				}
				JsonObject packsObj = new JsonObject();
				packsObj.add("wanted", wanted);
				data.add(Configs.Part.PACKS.id, packsObj);
			}
			return new Configs.Config(saveAs, System.currentTimeMillis(), name, data);
		}
	}

	private static List<PublicConfig> configs;
	private static int revision = -1;
	private static boolean fetching;
	/** Bumped whenever the list changes, so an open screen knows to rebuild. */
	public static int generation;

	private PublicConfigs() {
	}

	/** The catalogue: the bundled one at first, the one on GitHub once it has been fetched (if it's newer). */
	public static synchronized List<PublicConfig> all() {
		if (configs == null) {
			try (InputStream in = PublicConfigs.class.getResourceAsStream(BUNDLED)) {
				if (in != null) load(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
			} catch (Exception e) {
				StellarClient.LOGGER.error("Could not read the bundled public configs", e);
			}
			if (configs == null) configs = List.of();
		}
		return configs;
	}

	public static PublicConfig byId(String id) {
		for (PublicConfig c : all()) if (c.id().equals(id)) return c;
		return null;
	}

	/** Checks GitHub for a newer catalogue, once per game session. */
	public static synchronized void refresh() {
		all();
		if (fetching || Boolean.getBoolean("stellar.offline")) return;
		fetching = true;
		HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).followRedirects(HttpClient.Redirect.NORMAL).build();
		HttpRequest req = HttpRequest.newBuilder(URI.create(REMOTE)).timeout(Duration.ofSeconds(8)).header("User-Agent", "StellarClient").GET().build();
		client.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenAccept(res -> {
			if (res.statusCode() != 200 || res.body().length() > 1_000_000) return;
			try {
				JsonObject root = JsonParser.parseString(res.body()).getAsJsonObject();
				synchronized (PublicConfigs.class) {
					if (root.has("revision") && root.get("revision").getAsInt() > revision) load(root);
				}
			} catch (Exception e) {
				StellarClient.LOGGER.warn("Public configs on GitHub could not be read", e);
			}
		}).exceptionally(e -> null);
	}

	private static void load(JsonObject root) {
		List<PublicConfig> list = new ArrayList<>();
		for (JsonElement e : root.getAsJsonArray("configs")) {
			try {
				JsonObject o = e.getAsJsonObject();
				List<PackLink> packs = new ArrayList<>();
				if (o.has("packs")) for (JsonElement p : o.getAsJsonArray("packs")) packs.add(PackLink.fromJson(p.getAsJsonObject()));
				List<Source> sources = new ArrayList<>();
				if (o.has("sources")) {
					for (JsonElement s : o.getAsJsonArray("sources")) {
						JsonObject so = s.getAsJsonObject();
						String url = httpUrl(str(so, "url", null));
						if (url != null) sources.add(new Source(str(so, "label", "Source"), url));
					}
				}
				list.add(new PublicConfig(str(o, "id", "config").toLowerCase(Locale.ROOT), str(o, "name", "Player"), str(o, "mode", ""),
					str(o, "client", null), httpUrl(str(o, "channel", null)), str(o, "note", null),
					o.has("game") ? o.getAsJsonObject("game") : new JsonObject(), o.has("keybinds") ? o.getAsJsonObject("keybinds") : new JsonObject(),
					List.copyOf(packs), List.copyOf(sources), str(o, "checked", null)));
			} catch (Exception ex) {
				StellarClient.LOGGER.warn("Skipping a public config that could not be read", ex);
			}
		}
		configs = List.copyOf(list);
		revision = root.has("revision") ? root.get("revision").getAsInt() : 0;
		generation++;
	}

	private static String str(JsonObject o, String key, String fallback) {
		return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : fallback;
	}

	/** Only plain https links are opened from the catalogue. */
	private static String httpUrl(String url) {
		if (url == null) return null;
		return url.startsWith("https://") ? url : null;
	}

	// ------------------------------------------------------------------ how values read

	/** "90", "100%", "Auto"... for a game setting in Minecraft's units, as the Options screen would show it. */
	public static String display(String id, JsonElement v) {
		if (v == null || !v.isJsonPrimitive()) return "-";
		if (v.getAsJsonPrimitive().isBoolean()) return v.getAsBoolean() ? "On" : "Off";
		double d = v.getAsDouble();
		return switch (id) {
			case "fov" -> (int) d == 70 ? "70 (Normal)" : (int) d == 110 ? "110 (Quake Pro)" : String.valueOf((int) d);
			case "sensitivity" -> Math.round(d * 200) + "%";
			case "gamma" -> d >= 1 ? "Bright (100%)" : d <= 0 ? "Moody (0%)" : Math.round(d * 100) + "%";
			case "guiScale" -> d == 0 ? "Auto" : String.valueOf((int) d);
			case "renderDistance", "simulationDistance" -> (int) d + " chunks";
			case "framerateLimit" -> d >= 260 ? "Unlimited" : (int) d + " fps";
			case "fovEffectScale", "screenEffectScale", "damageTiltStrength", "mouseWheelSensitivity" -> Math.round(d * 100) + "%";
			default -> d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
		};
	}

	/** Friendly name of a game setting id. */
	public static String settingName(String id) {
		return switch (id) {
			case "fov" -> "FOV";
			case "fovEffectScale" -> "FOV effects";
			case "sensitivity" -> "Sensitivity";
			case "mouseWheelSensitivity" -> "Scroll sensitivity";
			case "invertMouseY" -> "Invert mouse";
			case "guiScale" -> "GUI scale";
			case "gamma" -> "Brightness";
			case "renderDistance" -> "Render distance";
			case "simulationDistance" -> "Simulation distance";
			case "framerateLimit" -> "Max framerate";
			case "enableVsync" -> "VSync";
			case "bobView" -> "View bobbing";
			case "entityShadows" -> "Entity shadows";
			case "screenEffectScale" -> "Distortion effects";
			case "damageTiltStrength" -> "Damage tilt";
			case "hideLightningFlash" -> "Hide lightning flashes";
			case "toggleSprint" -> "Toggle sprint";
			case "toggleCrouch" -> "Toggle sneak";
			case "autoJump" -> "Auto-jump";
			default -> id;
		};
	}

	/** Friendly name of a key ("key.keyboard.left.shift" -> "Left Shift", "key.mouse.4" -> "Mouse 4"). */
	public static String keyName(String key) {
		try {
			return com.mojang.blaze3d.platform.InputConstants.getKey(key).getDisplayName().getString();
		} catch (Exception e) {
			return key;
		}
	}

	/** Friendly name of a key mapping ("key.drop" -> "Drop Selected Item"). */
	public static String actionName(String mapping) {
		return net.minecraft.network.chat.Component.translatable(mapping).getString();
	}
}
