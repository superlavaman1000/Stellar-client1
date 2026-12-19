package com.stellarclient.pvpstyles;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stellarclient.StellarClient;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.Setting;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/**
 * The PvP Styles catalogue: for each PvP mode (Crystal, Sword, Mace...) the Stellar modules worth turning on,
 * tips, the mods top players add, and popular mods whose job a Stellar module already does. It ships inside
 * the mod and is refreshed from the repository on GitHub when a newer revision is there, like
 * {@link com.stellarclient.configs.PublicConfigs}.
 */
public final class PvpStyles {
	private static final String BUNDLED = "/assets/stellar/pvp/styles.json";
	private static final String REMOTE = "https://raw.githubusercontent.com/superlavaman1000/Stellar-client1/main/src/main/resources" + BUNDLED;

	public enum Tier {
		ESSENTIAL("Essential"), RECOMMENDED("Recommended"), OPTIONAL("Optional");

		public final String label;

		Tier(String label) {
			this.label = label;
		}

		static Tier of(String s) {
			if (s == null) return OPTIONAL;
			return switch (s.toLowerCase(Locale.ROOT)) {
				case "essential" -> ESSENTIAL;
				case "recommended" -> RECOMMENDED;
				default -> OPTIONAL;
			};
		}
	}

	/** A Stellar module a style uses, and why. */
	public record StellarPick(String moduleId, Tier tier, String why) {
		/** The module, or null when this version of Stellar doesn't have it. */
		public Module module() {
			return Modules.byId(moduleId);
		}
	}

	/**
	 * A mod or resource pack top players use for a style. {@code specific} is true when it is made for this style (or its
	 * players use it far more than anyone else); false when it is just as good in other styles.
	 */
	public record ModPick(String slug, String projectId, String name, boolean resourcePack, String what, String why, Tier tier,
		boolean grey, String note, long downloads, boolean bundled, boolean specific) {

		/** Its Modrinth page (always https, the slug checked to be plain). */
		public String modrinthUrl() {
			return "https://modrinth.com/" + (resourcePack ? "resourcepack" : "mod") + "/" + slug;
		}
	}

	/** A popular mod whose job Stellar modules already do. */
	public record BuiltIn(String name, List<String> moduleIds) {
	}

	public record Style(String id, String name, String icon, String blurb, List<String> aliases, List<StellarPick> stellar,
		List<String> tips, List<ModPick> mods, List<BuiltIn> builtin) {

		/** True when the query (lower case, trimmed) is part of the name, id or an alias. */
		public boolean matches(String query) {
			if (query.isEmpty()) return true;
			if (name.toLowerCase(Locale.ROOT).contains(query) || id.contains(query)) return true;
			for (String a : aliases) if (a.toLowerCase(Locale.ROOT).contains(query)) return true;
			return false;
		}

		/** The modules this style uses that exist in this version of Stellar. */
		public List<StellarPick> available() {
			return stellar.stream().filter(p -> p.module() != null).toList();
		}
	}

	private static final Pattern SLUG = Pattern.compile("[a-z0-9][a-z0-9._-]*");
	private static List<Style> styles;
	private static String about = "";
	private static int revision = -1;
	private static boolean fetching;
	/** Bumped whenever the list changes, so an open screen knows to rebuild. */
	public static int generation;

	private PvpStyles() {
	}

	/** The catalogue: the bundled one at first, the one on GitHub once it has been fetched (if it's newer). */
	public static synchronized List<Style> all() {
		if (styles == null) {
			try (InputStream in = PvpStyles.class.getResourceAsStream(BUNDLED)) {
				if (in != null) load(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
			} catch (Exception e) {
				StellarClient.LOGGER.error("Could not read the bundled PvP styles", e);
			}
			if (styles == null) styles = List.of();
		}
		return styles;
	}

	public static synchronized String about() {
		all();
		return about;
	}

	public static synchronized int revision() {
		all();
		return revision;
	}

	public static Style byId(String id) {
		for (Style s : all()) if (s.id().equals(id)) return s;
		return null;
	}

	/** The styles whose name, id or aliases contain the query. */
	public static List<Style> search(String query) {
		String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
		return all().stream().filter(s -> s.matches(q)).toList();
	}

	/** Checks GitHub for a newer catalogue, once per game session. */
	public static synchronized void refresh() {
		all();
		if (fetching || Boolean.getBoolean("stellar.offline")) return;
		fetching = true;
		HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).followRedirects(HttpClient.Redirect.NORMAL).build();
		HttpRequest req = HttpRequest.newBuilder(URI.create(REMOTE)).timeout(Duration.ofSeconds(8)).header("User-Agent", "StellarClient").GET().build();
		client.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenAccept(res -> {
			if (res.statusCode() != 200 || res.body().length() > 2_000_000) return;
			try {
				JsonObject root = JsonParser.parseString(res.body()).getAsJsonObject();
				synchronized (PvpStyles.class) {
					if (root.has("revision") && root.get("revision").getAsInt() > revision) load(root);
				}
			} catch (Exception e) {
				StellarClient.LOGGER.warn("PvP styles on GitHub could not be read", e);
			}
		}).exceptionally(e -> null);
	}

	private static void load(JsonObject root) {
		List<Style> list = new ArrayList<>();
		for (JsonElement e : root.getAsJsonArray("styles")) {
			try {
				list.add(style(e.getAsJsonObject()));
			} catch (Exception ex) {
				StellarClient.LOGGER.warn("Skipping a PvP style that could not be read", ex);
			}
		}
		styles = List.copyOf(list);
		about = str(root, "about", "");
		revision = root.has("revision") ? root.get("revision").getAsInt() : 0;
		generation++;
	}

	private static Style style(JsonObject o) {
		List<StellarPick> stellar = new ArrayList<>();
		for (JsonObject p : objects(o, "stellar")) {
			String id = str(p, "id", null);
			if (id != null) stellar.add(new StellarPick(id, Tier.of(str(p, "tier", null)), str(p, "why", "")));
		}
		List<ModPick> mods = new ArrayList<>();
		for (JsonObject p : objects(o, "mods")) {
			String slug = str(p, "slug", "").toLowerCase(Locale.ROOT);
			if (!SLUG.matcher(slug).matches()) continue; // never build a link from anything but a plain slug
			mods.add(new ModPick(slug, str(p, "id", ""), str(p, "name", slug), "resourcepack".equals(str(p, "type", "mod")),
				str(p, "what", ""), str(p, "why", ""), Tier.of(str(p, "tier", null)), "grey".equals(str(p, "legal", "allowed")),
				str(p, "note", ""), p.has("downloads") && p.get("downloads").isJsonPrimitive() ? p.get("downloads").getAsLong() : 0,
				p.has("bundled") && p.get("bundled").isJsonPrimitive() && p.get("bundled").getAsBoolean(),
				!p.has("specific") || !p.get("specific").isJsonPrimitive() || p.get("specific").getAsBoolean()));
		}
		// Made for this style first; then essential, recommended, optional; the catalogue's order within a tier.
		List<ModPick> sorted = new ArrayList<>(mods);
		sorted.sort((a, b) -> a.specific() != b.specific() ? (a.specific() ? -1 : 1) : Integer.compare(a.tier().ordinal(), b.tier().ordinal()));
		List<StellarPick> sortedStellar = new ArrayList<>(stellar);
		sortedStellar.sort((a, b) -> Integer.compare(a.tier().ordinal(), b.tier().ordinal()));
		List<BuiltIn> builtin = new ArrayList<>();
		for (JsonObject p : objects(o, "builtin")) builtin.add(new BuiltIn(str(p, "name", "Mod"), strings(p, "modules")));
		return new Style(str(o, "id", "style").toLowerCase(Locale.ROOT), str(o, "name", "Style"), str(o, "icon", "sword"),
			str(o, "blurb", ""), strings(o, "aliases"), List.copyOf(sortedStellar), strings(o, "tips"), List.copyOf(sorted), List.copyOf(builtin));
	}

	private static List<JsonObject> objects(JsonObject o, String key) {
		List<JsonObject> out = new ArrayList<>();
		if (o.has(key) && o.get(key).isJsonArray()) for (JsonElement e : o.getAsJsonArray(key)) if (e.isJsonObject()) out.add(e.getAsJsonObject());
		return out;
	}

	private static List<String> strings(JsonObject o, String key) {
		List<String> out = new ArrayList<>();
		if (o.has(key) && o.get(key).isJsonArray()) {
			JsonArray a = o.getAsJsonArray(key);
			for (JsonElement e : a) if (e.isJsonPrimitive()) out.add(e.getAsString());
		}
		return List.copyOf(out);
	}

	private static String str(JsonObject o, String key, String fallback) {
		return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : fallback;
	}

	// ------------------------------------------------------------------ reading

	/** The real Minecraft item each style is drawn as (by the game's item renderer); the pixel art below is the fallback. */
	private static final java.util.Map<String, ItemStack> ITEMS = new java.util.HashMap<>();

	/** The style's item icon, or null for a style without one. */
	public static ItemStack iconItem(Style s) {
		if (ITEMS.isEmpty()) {
			ITEMS.put("crystal", new ItemStack(Items.END_CRYSTAL));
			ITEMS.put("sword", new ItemStack(Items.NETHERITE_SWORD));
			ITEMS.put("axe", new ItemStack(Items.NETHERITE_AXE));
			ITEMS.put("mace", new ItemStack(Items.MACE));
			//? if =1.21.4 {
			/*ITEMS.put("spear", new ItemStack(Items.TRIDENT)); // no spears before 1.21.11
			*///?}
			//? if >=1.21.11
			ITEMS.put("spear", new ItemStack(Items.NETHERITE_SPEAR));
			ITEMS.put("pot", PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HEALING));
			ITEMS.put("nethpot", new ItemStack(Items.NETHERITE_CHESTPLATE));
			ITEMS.put("uhc", new ItemStack(Items.GOLDEN_APPLE));
			ITEMS.put("smp", new ItemStack(Items.GRASS_BLOCK));
			ITEMS.put("cart", new ItemStack(Items.TNT_MINECART));
			ITEMS.put("hypixel", new ItemStack(Items.DIAMOND_SWORD));
			ITEMS.put("general", new ItemStack(Items.TOTEM_OF_UNDYING));
		}
		return ITEMS.get(s.id());
	}

	/** Styles with their own pixel-art icon (textures/gui/pvp/<id>.png, drawn by tools/pvp-icons/make-pvp-icons.js). */
	private static final java.util.Set<String> ART = java.util.Set.of("crystal", "sword", "axe", "mace", "spear", "pot", "nethpot", "uhc",
		"smp", "cart", "hypixel", "general");

	/** The style's 16x16 pixel-art icon, or null for a style without one (then use {@link #icon}). */
	public static net.minecraft.resources.Identifier iconArt(Style s) {
		return ART.contains(s.id()) ? net.minecraft.resources.Identifier.fromNamespaceAndPath("stellar", "textures/gui/pvp/" + s.id() + ".png") : null;
	}

	/** The style's icon hint as one of Stellar's icons. */
	public static String icon(Style s) {
		String i = switch (s.icon()) {
			case "gem" -> "diamond";
			case "spear" -> "arrow-up-right";
			case "globe" -> "globe-hemisphere-west";
			case "train" -> "train-simple";
			case "swords" -> "trophy";
			default -> s.icon();
		};
		return com.stellarclient.ui.Icons.exists(i) ? i : "sword";
	}

	private static final Pattern ID = Pattern.compile("\\b[a-z][a-z0-9]*(?:_[a-z0-9]+)+\\b");
	private static Map<String, String> names;

	/** The catalogue's text with Stellar's internal ids ("pvp_engine", "fire_lower") swapped for their names. */
	public static String readable(String text) {
		if (text == null || text.indexOf('_') < 0) return text;
		if (names == null) {
			Map<String, String> m = new HashMap<>();
			for (Module mod : Modules.all()) {
				for (Setting<?> s : mod.settings()) m.putIfAbsent(s.id(), shortName(s.name()));
			}
			for (Module mod : Modules.all()) m.put(mod.id(), mod.name());
			names = m;
		}
		Matcher mt = ID.matcher(text);
		StringBuilder sb = new StringBuilder();
		while (mt.find()) {
			String n = names.get(mt.group());
			mt.appendReplacement(sb, Matcher.quoteReplacement(n != null ? n : mt.group().replace('_', ' ')));
		}
		mt.appendTail(sb);
		return sb.toString();
	}

	/** A setting's name as it reads inside a sentence: "Crystal Optimizer: crystals vanish..." is "Crystal Optimizer". */
	private static String shortName(String name) {
		String s = name;
		int cut = s.length();
		for (char ch : new char[] {':', '('}) {
			int i = s.indexOf(ch);
			if (i > 0) cut = Math.min(cut, i);
		}
		s = s.substring(0, cut).trim();
		if (s.endsWith(" by")) s = s.substring(0, s.length() - 3);
		return s;
	}

	/** "4.8M", "312K", "950". */
	public static String downloads(long n) {
		if (n >= 1_000_000) return String.format(Locale.ROOT, n >= 10_000_000 ? "%.0fM" : "%.1fM", n / 1_000_000.0);
		if (n >= 1_000) return String.format(Locale.ROOT, "%.0fK", n / 1_000.0);
		return Long.toString(n);
	}

	// ------------------------------------------------------------------ installed in this game

	private static final Map<String, Boolean> installed = new HashMap<>();

	/**
	 * True when this mod is loaded in the running game. Fabric knows mods by their mod id, not their Modrinth
	 * slug, so this matches the Modrinth link in a mod's contact info, its id against the slug, or its name.
	 */
	public static boolean installed(ModPick p) {
		if (p.resourcePack()) return false;
		return installed.computeIfAbsent(p.slug(), k -> {
			String slug = p.slug();
			String slugId = slug.replace('-', '_');
			String name = squash(p.name());
			for (ModContainer c : FabricLoader.getInstance().getAllMods()) {
				ModMetadata meta = c.getMetadata();
				String id = meta.getId();
				if (id.equals(slug) || id.equals(slugId) || id.equals(slug.replace("-", ""))) return true;
				if (!name.isEmpty() && squash(meta.getName()).equals(name)) return true;
				for (String v : meta.getContact().asMap().values()) {
					String u = v.toLowerCase(Locale.ROOT);
					if (u.contains("modrinth.com/mod/" + slug) || u.contains("modrinth.com/project/" + slug)
						|| (!p.projectId().isEmpty() && u.contains("modrinth.com/mod/" + p.projectId().toLowerCase(Locale.ROOT)))) {
						return true;
					}
				}
			}
			return false;
		});
	}

	/** True when this resource pack is in the resource packs folder. */
	public static boolean packInstalled(ModPick p) {
		if (!p.resourcePack()) return false;
		try {
			return com.stellarclient.configs.Configs.findPack(net.minecraft.client.Minecraft.getInstance().getResourcePackRepository(), p.name()) != null;
		} catch (Exception e) {
			return false;
		}
	}

	private static String squash(String s) {
		return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
	}
}
