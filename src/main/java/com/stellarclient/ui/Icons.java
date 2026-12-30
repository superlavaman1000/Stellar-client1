package com.stellarclient.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stellarclient.StellarClient;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import org.joml.Matrix3x2f;

/**
 * Phosphor icons (MIT, licence in textures/gui/icons/license_phosphor.txt), white shapes tinted at draw
 * time. Names are Phosphor names ("gear", "magnifying-glass"); see tools/ui/icons/svg/ for the 115 shipped.
 * They live in atlases at 32/64/128 px; the smallest one at least as big as the on-screen size in physical
 * pixels is picked, so icons stay sharp at every GUI scale.
 *
 * <p>Weights: {@link Weight#FILL} for mod cards and big glyphs, {@link Weight#REGULAR} for toolbar and
 * controls, {@link Weight#BOLD} for chrome icons at 12 GUI px or less.
 *
 * <pre>{@code
 * Icons.draw(g, Icons.module(m.id()), Icons.Weight.FILL, x, y, 30, Tokens.TEXT);
 * Icons.drawCentered(g, Icons.SEARCH, Icons.Weight.BOLD, cx, cy, Tokens.ICON_MD, Tokens.TEXT_MUTED);
 * }</pre>
 * To add an icon: put its SVGs in tools/ui/icons/svg/{fill,regular,bold}/ and run
 * {@code python tools/ui/make_ui_assets.py icons}.
 */
public final class Icons {
	public enum Weight {
		FILL("fill", new int[] {32, 64, 128}),
		REGULAR("regular", new int[] {32, 64}),
		BOLD("bold", new int[] {32, 64});

		final String id;
		final int[] sizes;

		Weight(String id, int[] sizes) {
			this.id = id;
			this.sizes = sizes;
		}
	}

	// ---- chrome icons (D-icons-fonts.md, "Menu chrome")
	public static final String GRID = "squares-four";
	public static final String SETTINGS = "gear-six";
	public static final String GEAR = "gear";
	public static final String SEARCH = "magnifying-glass";
	public static final String CLOSE = "x";
	public static final String BACK = "caret-left";
	public static final String ARROW_LEFT = "arrow-left";
	public static final String CHEVRON_UP = "caret-up";
	public static final String CHEVRON_DOWN = "caret-down";
	public static final String HEART = "heart";
	public static final String STAR = "star";
	public static final String EDIT_HUD = "layout";
	public static final String MOVE = "arrows-out-cardinal";
	public static final String COSMETICS = "coat-hanger";
	public static final String FRIENDS = "users-three";
	public static final String FRIEND_ADD = "user-plus";
	public static final String MESSAGES = "chats-circle";
	public static final String PROFILES = "user-circle";
	public static final String KEYBOARD = "keyboard";
	/** Keybinds (a key, so it isn't mistaken for the Keystrokes HUD's keyboard). */
	public static final String KEYBINDS = "key";
	public static final String DISCORD = "discord-logo";
	public static final String SHOW_ALL = "dots-nine";
	public static final String SHOW_FEWER = "dots-three";
	public static final String RESET = "arrow-counter-clockwise";
	public static final String INFO = "info";
	public static final String WARNING = "warning";
	public static final String LOCK = "lock";
	public static final String CHECK = "check";
	public static final String EXTERNAL = "arrow-square-out";
	public static final String BELL = "bell";
	public static final String SPARKLE = "sparkle";
	public static final String CAMERA = "camera";
	public static final String STORE = "storefront";

	private static final Map<String, String> MODULES = new HashMap<>();
	private static final Map<String, String> GROUPS = new HashMap<>();
	private static final Map<String, String> CATEGORIES = new HashMap<>();
	private static final Map<String, String> SECTIONS = new HashMap<>();

	static {
		Map<String, String> m = MODULES;
		m.put("boost", "rocket-launch");
		m.put("background_fps", "moon-stars");
		m.put("performance_tweaks", "sliders-horizontal");
		m.put("frame_time", "chart-line");
		m.put("memory", "memory");
		m.put("cpu", "cpu");
		m.put("fps", "gauge");
		m.put("focus", "eye");
		m.put("crosshair", "crosshair");
		m.put("pvp_optimizer", "lightning");
		m.put("lower_shield", "shield");
		m.put("pvp_engine", "sword");
		m.put("hit_color", "palette");
		m.put("hit_effects", "sparkle");
		m.put("damage_indicators", "number-circle-nine");
		m.put("kill_effects", "skull");
		m.put("potion_alerts", "bell-ringing");
		m.put("nametag_pops", "tag");
		m.put("combo", "hand-fist");
		m.put("reach", "ruler");
		m.put("kill_streak", "fire");
		m.put("fight_timer", "timer");
		m.put("totem_pops", "heart-break");
		m.put("attack_cooldown", "hourglass-medium");
		m.put("cooldowns", "clock-countdown");
		m.put("low_health", "heartbeat");
		m.put("durability_warning", "shield-warning");
		m.put("practice", "target");
		m.put("zoom", "magnifying-glass-plus");
		m.put("auto_text", "keyboard");
		m.put("auto_reconnect", "arrow-counter-clockwise");
		m.put("smart_disconnect", "shield-warning");
		m.put("server_version", "arrows-left-right");
		m.put("freelook", "arrows-out-cardinal");
		m.put("camera", "camera");
		m.put("fullbright", "lightbulb");
		m.put("no_fog", "cloud-slash");
		m.put("world_look", "moon-stars");
		m.put("clear_water", "drop");
		m.put("clear_lava", "fire");
		m.put("overlays", "eye-slash");
		m.put("item_view", "hand-grabbing");
		m.put("hunger_overlay", "fork-knife");
		m.put("cps", "cursor-click");
		m.put("coordinates", "map-pin");
		m.put("keystrokes", "keyboard");
		m.put("potion_effects", "flask");
		m.put("armor_status", "shield");
		m.put("direction", "compass");
		m.put("inventory_hud", "squares-four");
		m.put("mouse_movement", "mouse");
		m.put("ping", "cell-signal-high");
		m.put("speed", "speedometer");
		m.put("clock", "clock");
		m.put("session", "hourglass-simple");
		m.put("stopwatch", "timer");
		m.put("custom_text", "chat-centered-text");
		m.put("biome", "tree-evergreen");
		m.put("xp", "star");
		m.put("resource_packs", "stack");
		m.put("music", "music-notes");
		m.put("elytra", "airplane-tilt");
		m.put("item_counter", "hash");
		m.put("held_item", "hand");
		m.put("totem_counter", "shield-plus");
		m.put("pearl_counter", "circle-half");
		m.put("arrow_counter", "arrow-up-right");
		m.put("gapple_counter", "orange");
		m.put("potion_counter", "flask");
		m.put("minimap", "map-trifold");
		m.put("waypoints", "flag");
		m.put("waypoint_markers", "map-pin-area");
		m.put("death_waypoints", "skull");
		m.put("day", "sun-horizon");
		m.put("nether_coords", "arrows-left-right");
		m.put("light_level", "sun-dim");
		m.put("chunk_borders", "squares-four");
		m.put("toggle_sprint", "person-simple-run");
		m.put("toggle_sneak", "person-simple-walk");
		m.put("keybinds", KEYBINDS);
		m.put("inventory_tools", "package");
		m.put("hotbar", "lock");
		m.put("scrollable_tooltips", "mouse");
		m.put("cosmetics", "coat-hanger");
		m.put("emotes", "person-arms-spread");
		m.put("badges", "seal-check");
		m.put("chat", "chat-centered-text");
		m.put("social", "users-three");
		m.put("server", "hard-drives");
		m.put("players", "users");
		m.put("tps", "pulse");
		m.put("connection", "wifi-high");
		m.put("streamer", "broadcast");
		m.put("studio", "images");
		m.put("statistics", "chart-bar");
		m.put("insights", "presentation-chart");
		m.put("workshop", "storefront");
		m.put("sync", "cloud-arrow-up");
		m.put("stellar_settings", "gear-six");
		m.put("sounds", "bell");
		m.put("look_at", "eye");
		m.put("item_pickups", "package");
		m.put("death_timer", "skull");
		m.put("inventory_full", "backpack");
		m.put("server_lag", "wifi-high");
		m.put("air_timer", "drop");
		m.put("sky_clock", "sun-horizon");
		m.put("light_overlay", "lightbulb");
		m.put("auto_walk", "person-simple-walk");
		m.put("copy_coordinates", "map-pin");
		m.put("break_reminder", "hourglass-medium");
		m.put("background_volume", "moon-stars");
		m = GROUPS;
		m.put("info", "info");
		m.put("counters", "stack-simple");
		m.put("combat_stats", "chart-bar-horizontal");
		m.put("hit_effects", "sparkle");
		m.put("alerts", "warning");
		m.put("movement", "person-simple-run");
		m.put("chat_macros", "chat-centered-text");
		m.put("reconnect", "wifi-high");
		m = CATEGORIES;
		m.put("HUD", "monitor");
		m.put("PVP", "sword");
		m.put("PRACTICE", "target");
		m.put("PERFORMANCE", "lightning");
		m.put("VISUALS", "eye");
		m.put("MOVEMENT", "sneaker-move");
		m.put("INVENTORY", "backpack");
		m.put("CHAT", "chat-centered-text");
		m.put("WORLD", "globe-hemisphere-west");
		m.put("MULTIPLAYER", "users-three");
		m.put("COSMETICS", "coat-hanger");
		m.put("ACCESSIBILITY", "person-arms-spread");
		m.put("RECORDING", "video-camera");
		m.put("STATISTICS", "chart-bar");
		m.put("PROFILES", "user-circle");
		m.put("SETTINGS", "gear-six");
		m = SECTIONS;
		m.put("all", "squares-four");
		m.put("favorites", "heart");
		m.put("hud", "monitor");
		m.put("pvp", "sword");
		m.put("visuals", "eye");
		m.put("performance", "lightning");
		m.put("utility", "wrench");
		m.put("more", "dots-three-circle");
	}

	private static final Map<String, Integer> INDEX = new HashMap<>();
	private static int columns = 16;
	private static int rows = 8;

	private Icons() {
	}

	/** Icon for a module id (explicit table from research D); falls back to its category's icon. */
	public static String module(Module module) {
		String name = MODULES.get(module.id());
		return name != null ? name : category(module.category());
	}

	/** Icon for a module id, or null when the table has none. */
	public static String module(String moduleId) {
		return MODULES.get(moduleId);
	}

	/** Icon for a ModuleGroups group id ("info", "counters"...). */
	public static String group(String groupId) {
		return GROUPS.getOrDefault(groupId, GRID);
	}

	public static String category(Category category) {
		return CATEGORIES.getOrDefault(category.name(), GRID);
	}

	/** Icon for a mod-menu section / filter chip id ("all", "favorites", "hud"...). */
	public static String section(String sectionId) {
		return SECTIONS.getOrDefault(sectionId, GRID);
	}

	/** True when the icon exists in the atlases. */
	public static boolean exists(String name) {
		return INDEX.containsKey(name);
	}

	private static final Identifier[][] ATLAS_IDS = new Identifier[Weight.values().length][];

	static {
		for (Weight w : Weight.values()) {
			ATLAS_IDS[w.ordinal()] = new Identifier[w.sizes.length];
			for (int i = 0; i < w.sizes.length; i++) {
				ATLAS_IDS[w.ordinal()][i] = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/icons/" + w.id + "_" + w.sizes[i] + ".png");
			}
		}
	}

	/** Draws an icon with its top-left at (x, y), {@code size} GUI px square, tinted argb. */
	public static void draw(GuiGraphicsExtractor g, String name, Weight weight, float x, float y, float size, int argb) {
		Integer index = INDEX.get(name);
		if (index == null) return;
		int color = Paint.fade(argb);
		if (ARGB.alpha(color) == 0) return;
		int scale = Text.guiScale();
		int need = (int) Math.ceil(size * scale);
		int si = weight.sizes.length - 1;
		for (int i = 0; i < weight.sizes.length; i++) {
			if (weight.sizes[i] >= need) {
				si = i;
				break;
			}
		}
		int px = weight.sizes[si];
		int pad = Math.max(2, px / 16);
		int cell = px + 2 * pad;
		int col = index % columns;
		int row = index / columns;
		Identifier atlas = ATLAS_IDS[weight.ordinal()][si];
		//? if !=1.21.5
		Matrix3x2f m = g.pose();
		//? if =1.21.5
		/*Matrix3x2f m = com.stellarclient.compat.GuiPose.of(g);*/
		if (m.m00() == 1f && m.m11() == 1f && m.m01() == 0f && m.m10() == 0f) {
			x = Math.round((m.m20() + x) * scale) / (float) scale - m.m20();
			y = Math.round((m.m21() + y) * scale) / (float) scale - m.m21();
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		float k = size / px;
		g.pose().scale(k, k);
		g.blit(RenderPipelines.GUI_TEXTURED, atlas, 0, 0, col * cell + pad, row * cell + pad, px, px, px, px,
			columns * cell, rows * cell, color);
		g.pose().popMatrix();
	}

	/** Draws an icon centred on (cx, cy). */
	public static void drawCentered(GuiGraphicsExtractor g, String name, Weight weight, float cx, float cy, float size, int argb) {
		draw(g, name, weight, cx - size / 2f, cy - size / 2f, size, argb);
	}

	/** Reads textures/gui/icons/icons.json (atlas layout). Called on every resource reload. */
	public static void reload(ResourceManager manager) {
		Identifier id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/icons/icons.json");
		Resource res = manager.getResource(id).orElse(null);
		if (res == null) {
			StellarClient.LOGGER.warn("Stellar icons.json is missing");
			return;
		}
		try (Reader reader = res.openAsReader()) {
			JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
			JsonArray names = json.getAsJsonArray("names");
			columns = json.get("columns").getAsInt();
			rows = (names.size() + columns - 1) / columns;
			INDEX.clear();
			int i = 0;
			for (JsonElement e : names) INDEX.put(e.getAsString(), i++);
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Couldn't read Stellar icons.json", e);
		}
	}
}
