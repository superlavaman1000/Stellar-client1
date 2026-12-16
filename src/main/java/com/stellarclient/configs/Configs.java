package com.stellarclient.configs;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.StellarClient;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;

/**
 * Stellar Configs: snapshots of the parts of your setup you choose (keybinds, resource packs, Stellar mods,
 * game settings), saved by name, applied in one click and shared as a code. Public configs (see
 * {@link PublicConfigs}) use the same format, so downloading one just saves it here.
 *
 * <p>A config file holds one object per part it covers: {@code keybinds}, {@code packs}, {@code mods},
 * {@code game}. A part that is missing is left alone when the config is applied.
 */
public final class Configs {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("configs");
	/** Share codes start with this, then base64 of the gzipped JSON. */
	public static final String CODE_PREFIX = "stellar-config:";
	/** Saved before every apply, so a config you didn't like can be undone. */
	public static final String BACKUP = "Backup before last apply";

	/** What a config can hold. */
	public enum Part {
		KEYBINDS("keybinds", "Keybinds", "Keys", "keyboard"),
		PACKS("packs", "Resource packs", "Packs", "images"),
		MODS("mods", "Stellar mods", "Mods", "squares-four"),
		GAME("game", "Game settings", "Game", "sliders-horizontal");

		public final String id;
		public final String label;
		public final String shortLabel;
		public final String icon;

		Part(String id, String label, String shortLabel, String icon) {
			this.id = id;
			this.label = label;
			this.shortLabel = shortLabel;
			this.icon = icon;
		}
	}

	/** A saved config: its name, when it was saved, where it came from (a public config's creator), and its data. */
	public record Config(String name, long saved, String from, JsonObject data) {
		public Set<Part> parts() {
			Set<Part> parts = EnumSet.noneOf(Part.class);
			for (Part p : Part.values()) if (data.has(p.id)) parts.add(p);
			return parts;
		}
	}

	/** What applying did: packs it couldn't find (name, page) and how many things changed. */
	public record Result(List<PublicConfigs.PackLink> missingPacks, int keys, int settings) {
	}

	/**
	 * The game settings a config covers: the ones players actually tune for PvP. Anything else in options.txt
	 * (language, sound, accessibility, window mode) is personal to the PC and stays as it is.
	 */
	static final Map<String, Function<Options, OptionInstance<?>>> GAME = new LinkedHashMap<>();

	static {
		GAME.put("fov", Options::fov);
		GAME.put("fovEffectScale", Options::fovEffectScale);
		GAME.put("sensitivity", Options::sensitivity);
		GAME.put("mouseWheelSensitivity", Options::mouseWheelSensitivity);
		GAME.put("invertMouseY", Options::invertMouseY);
		GAME.put("guiScale", Options::guiScale);
		GAME.put("gamma", Options::gamma);
		GAME.put("renderDistance", Options::renderDistance);
		GAME.put("simulationDistance", Options::simulationDistance);
		GAME.put("framerateLimit", Options::framerateLimit);
		GAME.put("enableVsync", Options::enableVsync);
		GAME.put("bobView", Options::bobView);
		GAME.put("entityShadows", Options::entityShadows);
		GAME.put("screenEffectScale", Options::screenEffectScale);
		GAME.put("damageTiltStrength", Options::damageTiltStrength);
		GAME.put("hideLightningFlash", Options::hideLightningFlash);
		GAME.put("toggleSprint", Options::toggleSprint);
		GAME.put("toggleCrouch", Options::toggleCrouch);
		GAME.put("autoJump", Options::autoJump);
	}

	private Configs() {
	}

	// ------------------------------------------------------------------ files

	private static Path file(String name) {
		String safe = name.replaceAll("[^A-Za-z0-9 _.'-]", "_").trim();
		return DIR.resolve((safe.isEmpty() ? "config" : safe) + ".json");
	}

	/** Every saved config, newest first. */
	public static List<Config> list() {
		List<Config> list = new ArrayList<>();
		if (!Files.isDirectory(DIR)) return list;
		try (Stream<Path> files = Files.list(DIR)) {
			files.filter(p -> p.toString().endsWith(".json")).forEach(p -> {
				Config c = read(p);
				if (c != null) list.add(c);
			});
		} catch (IOException e) {
			StellarClient.LOGGER.error("Could not list configs", e);
		}
		list.sort((a, b) -> Long.compare(b.saved(), a.saved()));
		return list;
	}

	public static Config get(String name) {
		Path p = file(name);
		return Files.exists(p) ? read(p) : null;
	}

	public static boolean exists(String name) {
		return Files.exists(file(name));
	}

	private static Config read(Path p) {
		try (Reader reader = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
			return fromJson(GSON.fromJson(reader, JsonObject.class));
		} catch (Exception e) {
			StellarClient.LOGGER.error("Could not read config {}", p, e);
			return null;
		}
	}

	private static Config fromJson(JsonObject root) {
		if (root == null || !root.has("name")) return null;
		JsonObject data = new JsonObject();
		for (Part part : Part.values()) {
			if (root.has(part.id) && root.get(part.id).isJsonObject()) data.add(part.id, root.getAsJsonObject(part.id));
		}
		String from = root.has("from") && root.get("from").isJsonPrimitive() ? root.get("from").getAsString() : null;
		long saved = root.has("saved") ? root.get("saved").getAsLong() : 0;
		return new Config(root.get("name").getAsString(), saved, from, data);
	}

	private static JsonObject toJson(Config c) {
		JsonObject root = new JsonObject();
		root.addProperty("version", 1);
		root.addProperty("name", c.name());
		root.addProperty("saved", c.saved());
		if (c.from() != null) root.addProperty("from", c.from());
		for (Part part : Part.values()) if (c.data().has(part.id)) root.add(part.id, c.data().get(part.id));
		return root;
	}

	public static boolean write(Config c) {
		try {
			Files.createDirectories(DIR);
			try (Writer writer = Files.newBufferedWriter(file(c.name()), StandardCharsets.UTF_8)) {
				GSON.toJson(toJson(c), writer);
			}
			return true;
		} catch (IOException e) {
			StellarClient.LOGGER.error("Could not save config {}", c.name(), e);
			return false;
		}
	}

	public static void delete(String name) {
		try {
			Files.deleteIfExists(file(name));
		} catch (IOException e) {
			StellarClient.LOGGER.error("Could not delete config {}", name, e);
		}
	}

	/** A name not used yet: {@code base}, then "base 2", "base 3"... */
	public static String freeName(String base) {
		String name = base;
		for (int i = 2; exists(name); i++) name = base + " " + i;
		return name;
	}

	// ------------------------------------------------------------------ capture

	/** Saves the chosen parts of your current setup under {@code name} (replacing a config with that name). */
	public static Config saveCurrent(String name, Set<Part> parts) {
		Config c = new Config(name, System.currentTimeMillis(), null, capture(Minecraft.getInstance(), parts));
		write(c);
		return c;
	}

	public static JsonObject capture(Minecraft mc, Set<Part> parts) {
		JsonObject data = new JsonObject();
		if (parts.contains(Part.KEYBINDS)) data.add(Part.KEYBINDS.id, captureKeys(mc));
		if (parts.contains(Part.PACKS)) data.add(Part.PACKS.id, capturePacks(mc));
		if (parts.contains(Part.MODS)) data.add(Part.MODS.id, StellarConfig.modulesToJson());
		if (parts.contains(Part.GAME)) data.add(Part.GAME.id, captureGame(mc.options));
		return data;
	}

	private static JsonObject captureKeys(Minecraft mc) {
		JsonObject minecraft = new JsonObject();
		for (KeyMapping k : mc.options.keyMappings) minecraft.addProperty(k.getName(), k.saveString());
		JsonObject keys = new JsonObject();
		keys.add("minecraft", minecraft);
		keys.add("modes", Keybinds.toJson());
		return keys;
	}

	private static JsonObject capturePacks(Minecraft mc) {
		JsonArray ids = new JsonArray();
		JsonArray titles = new JsonArray();
		for (Pack pack : mc.getResourcePackRepository().getSelectedPacks()) {
			if (pack.isFixedPosition() || pack.isRequired()) continue; // vanilla and mod resources are always on
			ids.add(pack.getId());
			titles.add(pack.getTitle().getString());
		}
		JsonObject packs = new JsonObject();
		packs.add("ids", ids);
		packs.add("titles", titles);
		return packs;
	}

	private static JsonObject captureGame(Options o) {
		JsonObject game = new JsonObject();
		GAME.forEach((id, getter) -> {
			Object v = getter.apply(o).get();
			if (v instanceof Boolean b) game.addProperty(id, b);
			else if (v instanceof Number n) game.addProperty(id, n);
		});
		return game;
	}

	// ------------------------------------------------------------------ apply

	/**
	 * Applies a config: each part it has replaces that part of your setup. Your setup is saved as
	 * {@link #BACKUP} first (all four parts), so the apply can be undone. Social and privacy modules
	 * never change from a config.
	 */
	public static Result apply(Config c) {
		Minecraft mc = Minecraft.getInstance();
		if (!c.name().equals(BACKUP)) write(new Config(BACKUP, System.currentTimeMillis(), null, capture(mc, EnumSet.allOf(Part.class))));
		JsonObject d = c.data();
		int keys = 0;
		int settings = 0;
		List<PublicConfigs.PackLink> missing = new ArrayList<>();
		if (d.has(Part.KEYBINDS.id)) keys = applyKeys(mc, d.getAsJsonObject(Part.KEYBINDS.id));
		if (d.has(Part.GAME.id)) settings = applyGame(mc.options, d.getAsJsonObject(Part.GAME.id));
		if (d.has(Part.MODS.id)) {
			StellarConfig.applyModules(safeModules(d.getAsJsonObject(Part.MODS.id)));
			StellarConfig.save();
		}
		mc.options.save();
		if (d.has(Part.PACKS.id)) missing = applyPacks(mc, d.getAsJsonObject(Part.PACKS.id));
		return new Result(missing, keys, settings);
	}

	private static int applyKeys(Minecraft mc, JsonObject keys) {
		int changed = 0;
		if (keys.has("minecraft")) {
			JsonObject map = keys.getAsJsonObject("minecraft");
			for (KeyMapping k : mc.options.keyMappings) {
				JsonElement v = map.get(k.getName());
				if (v == null || !v.isJsonPrimitive()) continue;
				InputConstants.Key key;
				try {
					key = InputConstants.getKey(v.getAsString());
				} catch (Exception e) {
					continue;
				}
				if (!key.equals(currentKey(k))) {
					k.setKey(key);
					changed++;
				}
			}
			KeyMapping.resetMapping();
		}
		if (keys.has("modes")) Keybinds.fromJson(keys.getAsJsonObject("modes"));
		return changed;
	}

	private static InputConstants.Key currentKey(KeyMapping k) {
		try {
			return InputConstants.getKey(k.saveString());
		} catch (Exception e) {
			return null;
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static int applyGame(Options o, JsonObject game) {
		int changed = 0;
		for (Map.Entry<String, Function<Options, OptionInstance<?>>> e : GAME.entrySet()) {
			JsonElement v = game.get(e.getKey());
			if (v == null || !v.isJsonPrimitive()) continue;
			OptionInstance opt = e.getValue().apply(o);
			Object cur = opt.get();
			Object next;
			try {
				if (cur instanceof Boolean) next = v.getAsBoolean();
				else if (cur instanceof Integer) next = (int) Math.round(v.getAsDouble());
				else if (cur instanceof Double) next = v.getAsDouble();
				else continue;
			} catch (Exception ex) {
				continue;
			}
			if (!next.equals(cur)) {
				opt.set(next); // OptionInstance checks the range itself and ignores values it can't take
				if (!cur.equals(opt.get())) changed++;
			}
		}
		return changed;
	}

	/** Selects the config's packs (in its order), or for a public config the packs it names that you have. */
	private static List<PublicConfigs.PackLink> applyPacks(Minecraft mc, JsonObject packs) {
		PackRepository repo = mc.getResourcePackRepository();
		repo.reload();
		List<String> want = new ArrayList<>();
		List<PublicConfigs.PackLink> missing = new ArrayList<>();
		if (packs.has("ids")) {
			JsonArray ids = packs.getAsJsonArray("ids");
			JsonArray titles = packs.has("titles") ? packs.getAsJsonArray("titles") : new JsonArray();
			for (int i = 0; i < ids.size(); i++) {
				String id = ids.get(i).getAsString();
				if (repo.getAvailableIds().contains(id)) want.add(id);
				else missing.add(new PublicConfigs.PackLink(i < titles.size() ? titles.get(i).getAsString() : id.replaceFirst("^file/", ""), null));
			}
		}
		boolean replace = packs.has("ids");
		if (packs.has("wanted")) {
			for (JsonElement e : packs.getAsJsonArray("wanted")) {
				PublicConfigs.PackLink link = PublicConfigs.PackLink.fromJson(e.getAsJsonObject());
				String id = findPack(repo, link.name());
				if (id != null) {
					if (!want.contains(id)) want.add(id);
				} else {
					missing.add(link);
				}
			}
		}
		List<String> selected = new ArrayList<>();
		for (Pack pack : repo.getSelectedPacks()) {
			// Keep what is always on (vanilla, mod resources); a saved config replaces the rest, a public one adds on top.
			if (pack.isFixedPosition() || pack.isRequired() || !replace && !want.contains(pack.getId())) selected.add(pack.getId());
		}
		for (String id : want) if (!selected.contains(id)) selected.add(id);
		List<String> before = new ArrayList<>(repo.getSelectedIds());
		repo.setSelected(selected);
		// Reloading resources takes seconds: only when the packs really change.
		if (!before.equals(new ArrayList<>(repo.getSelectedIds()))) mc.options.updateResourcePacks(repo);
		return missing;
	}

	/** An installed pack whose id or title contains {@code name} (letters and digits only, any case). */
	public static String findPack(PackRepository repo, String name) {
		String want = squash(name);
		if (want.isEmpty()) return null;
		for (Pack pack : repo.getAvailablePacks()) {
			if (pack.isRequired() || pack.isFixedPosition()) continue;
			if (squash(pack.getId()).contains(want) || squash(pack.getTitle().getString()).contains(want)) return pack.getId();
		}
		return null;
	}

	private static String squash(String s) {
		return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
	}

	/** A config may set every module except social, streamer privacy, sync and statistics. */
	private static JsonObject safeModules(JsonObject mods) {
		JsonObject out = new JsonObject();
		for (Module m : Modules.all()) {
			if (m == Modules.SOCIAL || m == Modules.STREAMER || m == Modules.SYNC || m == Modules.STATISTICS) continue;
			if (mods.has(m.id()) && mods.get(m.id()).isJsonObject()) out.add(m.id(), mods.get(m.id()));
		}
		return out;
	}

	// ------------------------------------------------------------------ share codes

	public static String exportCode(Config c) {
		JsonObject root = toJson(c);
		root.remove("saved");
		try {
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			try (GZIPOutputStream gz = new GZIPOutputStream(bytes)) {
				gz.write(new Gson().toJson(root).getBytes(StandardCharsets.UTF_8));
			}
			return CODE_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Reads a share code and saves it as a new config (renamed if the name is taken). Null if it isn't a code. */
	public static Config importCode(String code) {
		if (code == null) return null;
		code = code.trim();
		if (!code.startsWith(CODE_PREFIX) || code.length() > 2_000_000) return null;
		try {
			byte[] zipped = Base64.getUrlDecoder().decode(code.substring(CODE_PREFIX.length()));
			byte[] json;
			try (GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(zipped))) {
				json = gz.readNBytes(4_000_000);
			}
			Config c = fromJson(JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject());
			if (c == null || c.parts().isEmpty()) return null;
			String base = c.name().isBlank() || c.name().equals(BACKUP) ? "Imported config" : c.name().trim();
			if (base.length() > 32) base = base.substring(0, 32).trim();
			Config saved = new Config(freeName(base), System.currentTimeMillis(), c.from(), c.data());
			write(saved);
			return saved;
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Not a Stellar config code", e);
			return null;
		}
	}
}
