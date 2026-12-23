package com.stellarclient.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import com.stellarclient.data.ServerRules;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.HudText;
import com.stellarclient.hud.Quads;
import com.stellarclient.hud.Theme;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.setting.Setting;
import com.stellarclient.waypoints.WaypointIcon;
import com.stellarclient.waypoints.Waypoints;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/**
 * A minimap in the corner: relief-shaded terrain coloured by block and biome, turning with you (or north up),
 * cave mode underground, and only as much on top as you ask for. Three presets set how busy it is (Minimal,
 * Standard, Everything); every part can also be switched on its own. Markers are kept in check: the nearest
 * few, fading towards the edge, overlapping ones merged, far waypoints as small pointers on the rim.
 */
public class MinimapModule extends HudModule {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "minimap");
	private static final double[] ZOOMS = {0.125, 0.25, 0.5, 1, 2, 3, 4, 6, 8};
	private static final int BACK = 0xE60B0C11;

	/** Sets the switches below to a tidy, a balanced or a full minimap; becomes Custom once you change one yourself. */
	public final ModeSetting preset = add(new ModeSetting("preset", "Preset", "Standard", "Minimal", "Standard", "Everything", "Custom") {
		@Override
		public void set(String value) {
			super.set(value);
			applyPreset(get());
		}
	});
	public final NumberSetting size = add(new NumberSetting("size", "Size", 100, 60, 200, 5, ""));
	// Saved as map_zoom (was zoom) so everyone starts from the new, closer default.
	public final NumberSetting zoom = add(new NumberSetting("map_zoom", "Zoom (1x = one pixel per block)", 2, 0.125, 8, 0.125, "x"));
	public final BooleanSetting rotate = add(new BooleanSetting("rotate", "Turn with you (off: north up)", true));
	public final ModeSetting shape = add(new ModeSetting("shape", "Shape", "Square", "Square", "Circle"));
	public final BooleanSetting frame = add(new BooleanSetting("frame", "Frame", true));
	public final ModeSetting compass = add(new ModeSetting("compass", "Compass letters", "North", "Off", "North", "All"));
	public final ModeSetting caves = add(new ModeSetting("caves", "Cave mode", "Off", "Auto", "Always", "Off"));
	public final BooleanSetting players = add(new BooleanSetting("players", "Show players", false));
	public final BooleanSetting faces = add(new BooleanSetting("faces", "Players as their faces", true));
	public final BooleanSetting mobs = add(new BooleanSetting("mobs", "Show hostile mobs", false));
	public final BooleanSetting animals = add(new BooleanSetting("animals", "Show animals", false));
	public final NumberSetting entityLimit = add(new NumberSetting("entity_limit", "Most players and mobs shown", 24, 4, 64, 1, ""));
	/** Glow outlines round players and mobs in the world while the player list key is held: singleplayer only (see EntityOutlines). */
	public final BooleanSetting tabOutlines = add(new BooleanSetting("tab_outlines", "Glow outlines on players and mobs while you hold the player list key (singleplayer only)", true));
	public final BooleanSetting waypoints = add(new BooleanSetting("waypoints", "Show waypoints", true));
	public final NumberSetting waypointLimit = add(new NumberSetting("waypoint_limit", "Most waypoints shown", 8, 1, 24, 1, ""));
	public final ModeSetting waypointNames = add(new ModeSetting("waypoint_names", "Waypoint names", "Nearest", "Off", "Nearest", "All"));
	public final BooleanSetting edgePointers = add(new BooleanSetting("edge_pointers", "Point to waypoints off the map", true));
	public final BooleanSetting grid = add(new BooleanSetting("grid", "Chunk grid", false));
	public final BooleanSetting slimeChunks = add(new BooleanSetting("slime_chunks", "Slime chunks (needs the seed)", false));
	// The line under the map. New ids, so everyone starts from the tidy default (coordinates only).
	public final BooleanSetting coordinates = add(new BooleanSetting("info_coordinates", "Coordinates", true));
	public final BooleanSetting facing = add(new BooleanSetting("info_facing", "Facing direction", false));
	public final BooleanSetting biome = add(new BooleanSetting("info_biome", "Biome", false));
	public final BooleanSetting time = add(new BooleanSetting("info_time", "Time of day", false));
	public final NumberSetting relief = add(new NumberSetting("relief", "Terrain relief (hill shading)", 100, 0, 150, 10, "%"));
	public final BooleanSetting contours = add(new BooleanSetting("contours", "Contour lines", true));
	public final BooleanSetting dayNight = add(new BooleanSetting("day_night", "Darker at night", false));
	public final BooleanSetting worldMapPanel = add(new BooleanSetting("world_map_panel", "World map: waypoint list open", false));
	public final ModeSetting worldMapNames = add(new ModeSetting("world_map_names", "World map: waypoint names", "Auto", "Auto", "Always", "On hover"));
	public final BooleanSetting alwaysRecord = add(new BooleanSetting("always_record", "Keep mapping while the minimap is hidden", true));

	private DynamicTexture texture;
	private int textureSize;
	private int[] pixels = new int[0];
	/** What the texture was last drawn for (where you are and look, and everything else); it is only redrawn when this changes. */
	private long drawnPlace, drawnLook;
	private int drawnVersion = -1;
	/** When it was last drawn. Moving and turning redraw it about 160 times a second at most, however many frames there are. */
	private long drawnAt;
	private static final long REDRAW_NANOS = 6_000_000L;
	/** The line under the map for the drawing going on, and what it was last worked out for. */
	private List<String> info;
	private boolean infoFresh;
	private long infoKey;
	private String infoBiome;
	/** When the zoom last changed, to show the new zoom for a moment. */
	private long zoomShownAt;
	private boolean applying;

	public MinimapModule() {
		super("minimap", "Minimap", "A map in the corner with caves, players, mobs and waypoints.",
			Category.WORLD, false, 4, 4, true, false);
	}

	@Override
	public String description() {
		String k = boundKey(StellarClient.OPEN_MAP);
		return super.description() + (k == null ? " The world map key is unbound (Controls)." : " " + k + " opens the world map.");
	}

	/** The minimap module, or null before modules exist. */
	public static MinimapModule instance() {
		return Modules.byId("minimap") instanceof MinimapModule mm ? mm : null;
	}

	/** Whether "Show players" is on (the world map follows it too). */
	public static boolean showsPlayers() {
		MinimapModule mm = instance();
		return mm != null && mm.players.get();
	}

	public static boolean recordAlways() {
		Module m = Modules.byId("minimap");
		return m instanceof MinimapModule mm && mm.alwaysRecord.get();
	}

	// ---------- presets ----------

	/** What each preset sets. Size, zoom, shape and the server-limited radar stay yours (Everything turns the radar on). */
	private Map<Setting<?>, Object> presetValues(String name) {
		Map<Setting<?>, Object> v = new LinkedHashMap<>();
		boolean minimal = name.equals("Minimal"), all = name.equals("Everything");
		v.put(frame, true);
		v.put(compass, minimal ? "Off" : all ? "All" : "North");
		v.put(coordinates, !minimal);
		v.put(facing, all);
		v.put(biome, all);
		v.put(time, all);
		v.put(waypointNames, minimal ? "Off" : all ? "All" : "Nearest");
		v.put(waypointLimit, minimal ? 4.0 : all ? 16.0 : 8.0);
		v.put(entityLimit, minimal ? 12.0 : all ? 48.0 : 24.0);
		v.put(edgePointers, true);
		v.put(grid, false);
		if (all) {
			v.put(players, true);
			v.put(mobs, true);
			v.put(animals, true);
		}
		return v;
	}

	@SuppressWarnings("unchecked")
	private void applyPreset(String name) {
		// While the module is being built the settings below don't exist yet.
		if (applying || name.equals("Custom") || alwaysRecord == null) return;
		applying = true;
		for (Map.Entry<Setting<?>, Object> e : presetValues(name).entrySet()) ((Setting<Object>) e.getKey()).set(e.getValue());
		applying = false;
	}

	private boolean matchesPreset(String name) {
		for (Map.Entry<Setting<?>, Object> e : presetValues(name).entrySet()) if (!e.getKey().get().equals(e.getValue())) return false;
		return true;
	}

	private int mapSize() {
		return size.get().intValue();
	}

	/** Whether the map shows the cave layer right now. */
	public boolean showingCaves(Minecraft mc) {
		if (caves.is("Off") || !ServerRules.allows("minimap_caves")) return false;
		return caves.is("Always") || CaveMap.underground(mc);
	}

	@Override
	public void tick(Minecraft mc) {
		int in = 0, out = 0;
		while (Keybinds.MINIMAP_ZOOM_IN.consumeClick()) in++;
		while (Keybinds.MINIMAP_ZOOM_OUT.consumeClick()) out++;
		if (enabled && mc.gui.screen() == null && in + out > 0) {
			stepZoom(in - out);
		}
		if (enabled && mc.player != null && showingCaves(mc)) CaveMap.tick(mc);
		// A switch changed by hand: the preset is now your own.
		if (!preset.is("Custom") && !matchesPreset(preset.get())) {
			applying = true;
			preset.set("Custom");
			applying = false;
		}
		// The shading settings are baked into the map's pictures: redraw them when one changes.
		float r = relief.get().floatValue() / 100f;
		if (MapShader.relief != r || MapShader.contours != contours.get()) {
			MapShader.relief = r;
			MapShader.contours = contours.get();
			MapStore.restyleAll();
		}
	}

	/** Zooms in (positive) or out (negative) by whole steps: 0.125x up to 8x. */
	public void stepZoom(int steps) {
		double z = zoom.get();
		int i = 0;
		for (int k = 0; k < ZOOMS.length; k++) if (Math.abs(ZOOMS[k] - z) < Math.abs(ZOOMS[i] - z)) i = k;
		i = Math.max(0, Math.min(ZOOMS.length - 1, i + steps));
		zoom.set(ZOOMS[i]);
		zoomShownAt = System.currentTimeMillis();
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		// Servers can switch the minimap off with Xaero's "no minimap" code.
		return mc.player != null && mc.level != null && ServerRules.minimapAllowed();
	}

	@Override
	public int width(Minecraft mc) {
		return mapSize() + 2;
	}

	@Override
	public int height(Minecraft mc) {
		int lines = mc.player == null ? 0 : info(mc, mapSize()).size();
		return mapSize() + 2 + (lines > 0 ? lines * 10 + 3 : 0);
	}

	private static final String[] LETTERS = {"N", "E", "S", "W"};
	private static final double[][] LETTER_DIRS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

	private boolean circle() {
		return shape.is("Circle");
	}

	/** Screen right and up directions as world (x, z) vectors. */
	private double[] axes(Minecraft mc) {
		if (!rotate.get()) return new double[] {1, 0, 0, -1};
		double yaw = Math.toRadians(mc.player.getYRot());
		double fx = -Math.sin(yaw), fz = Math.cos(yaw); // facing
		return new double[] {-fz, fx, fx, fz};          // right = facing turned 90° clockwise
	}

	/** World offset to minimap pixels (dx right, dy down). */
	private static double[] toScreen(double[] a, double wx, double wz, double zoom) {
		double sx = (wx * a[0] + wz * a[1]) * zoom;
		double sy = -(wx * a[2] + wz * a[3]) * zoom;
		return new double[] {sx, sy};
	}

	private static final String[] FACINGS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

	/** Which of FACINGS you look at. */
	private static int direction(Minecraft mc) {
		return (int) Math.floor((yaw(mc) + 22.5) / 45) % 8;
	}

	/** 0 to 360, 0 = south. */
	private static float yaw(Minecraft mc) {
		return ((mc.player.getYRot() % 360) + 360) % 360;
	}

	/** Compass bearing: 0 = north. */
	private static int bearing(Minecraft mc) {
		return Math.round((yaw(mc) + 180) % 360);
	}

	/** Minutes since midnight. */
	private static int minutes(Minecraft mc) {
		long t = (mc.level.getOverworldClockTime() + 6000) % 24000;
		return (int) (t / 1000) * 60 + (int) (t % 1000 * 60 / 1000);
	}

	@Override
	protected void forget() {
		infoFresh = false;
	}

	/** {@link #infoLines}, looked at once per drawing and only put together again when something in it changed. */
	private List<String> info(Minecraft mc, int room) {
		if (infoFresh && holding()) return info;
		boolean hidden = ServerRules.hidesCoordinates(mc);
		long key = room * 31L + HudText.generation();
		key = key * 31 + (coordinates.get() ? 1 : 0) + (facing.get() ? 2 : 0) + (biome.get() ? 4 : 0) + (time.get() ? 8 : 0) + (hidden ? 16 : 0);
		if (coordinates.get() && !hidden) key = ((key * 1_000_003 + mc.player.getBlockX()) * 1_000_003 + mc.player.getBlockY()) * 1_000_003 + mc.player.getBlockZ();
		if (facing.get() && !hidden) key = key * 1_000_003 + bearing(mc) * 8 + direction(mc);
		if (time.get() && mc.level != null) key = key * 1_000_003 + minutes(mc);
		String in = null;
		if (biome.get() && mc.level != null && !hidden) {
			in = mc.level.getBiome(mc.player.blockPosition()).unwrapKey().map(k -> k.identifier().toLanguageKey("biome")).orElse(null);
		}
		if (info == null || key != infoKey || !java.util.Objects.equals(in, infoBiome)) {
			infoKey = key;
			infoBiome = in;
			info = infoLines(mc, room, in);
		}
		infoFresh = holding();
		return info;
	}

	/** What goes under the map (coordinates, facing, biome, time), joined into one line; a second only when it doesn't fit. */
	private List<String> infoLines(Minecraft mc, int room, String biomeKey) {
		List<String> items = new ArrayList<>();
		// Reduced debug info from the server: no coordinates, facing or biome (like F3).
		boolean hidden = ServerRules.hidesCoordinates(mc);
		if (coordinates.get()) items.add(hidden ? "Hidden by server" : mc.player.getBlockX() + ", " + mc.player.getBlockY() + ", " + mc.player.getBlockZ());
		if (facing.get() && !hidden) {
			items.add(FACINGS[direction(mc)] + " " + bearing(mc) + "°");
		}
		if (biomeKey != null) items.add(Component.translatable(biomeKey).getString());
		if (time.get() && mc.level != null) {
			int hours = minutes(mc) / 60, minutes = minutes(mc) % 60;
			items.add((hours < 10 ? "0" : "") + hours + (minutes < 10 ? ":0" : ":") + minutes);
		}
		List<String> lines = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String item : items) {
			if (line.length() > 0 && mc.font.width(line + "  ·  " + item) > room) {
				lines.add(line.toString());
				line.setLength(0);
			}
			if (line.length() > 0) line.append("  ·  ");
			line.append(item);
		}
		if (line.length() > 0) lines.add(line.toString());
		return lines;
	}

	/** How much to darken the map for the time of day (white = not at all). */
	static int nightTint(Minecraft mc) {
		MinimapModule mm = instance();
		if (mm == null || !mm.dayNight.get() || mc.level == null || !mc.level.dimensionType().hasSkyLight()) return -1;
		long t = mc.level.getOverworldClockTime() % 24000;
		float night = t < 12000 ? 0 : t < 13800 ? (t - 12000) / 1800f : t < 22200 ? 1 : (24000 - t) / 1800f;
		int r = 255 - Math.round(night * 130), g = 255 - Math.round(night * 115), b = 255 - Math.round(night * 60);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		int n = mapSize();
		boolean cave = showingCaves(mc);
		MapStore store = cave ? CaveMap.store() : MapStore.get(mc);
		if (store == null) return;
		long perfStart = System.nanoTime();
		// The map is drawn at the screen's real resolution (HUD scale included), so at 1x one block is one screen pixel.
		double scale = Math.max(1, mc.getWindow().getGuiScale()) * Math.max(0.25, Math.abs(g.pose().m00()));
		int tn = (int) Math.min(Math.round(n * scale), 1024);
		double ppg = tn / (double) n; // texture pixels per GUI pixel
		if (texture == null || textureSize != tn) {
			if (texture != null) mc.getTextureManager().release(TEXTURE);
			texture = new DynamicTexture(() -> "Stellar minimap", new NativeImage(tn, tn, true));
			textureSize = tn;
			pixels = new int[tn * tn];
			mc.getTextureManager().register(TEXTURE, texture);
			drawnVersion = -1;
		}

		double z = zoom.get() / ppg; // GUI pixels per block, used by markers and the grid
		double[] a = axes(mc);
		double px = mc.player.getX(), pz = mc.player.getZ();
		double half = n / 2.0;
		List<Waypoints.Waypoint> nearby = waypoints.get() ? Waypoints.nearby(mc) : List.of();
		drawTerrain(mc, store, cave, tn, a, px, pz, nearby);

		// Frame.
		int mx = left + 1, my = top + 1;
		int cx = mx + n / 2, cy = my + n / 2;
		boolean framed = frame.get();
		int rim = Theme.withAlpha(accent(), 0x8C);
		if (circle()) {
			if (framed) disc(g, left + (n + 2) / 2.0, top + (n + 2) / 2.0, (n + 2) / 2.0, rim);
			disc(g, left + (n + 2) / 2.0, top + (n + 2) / 2.0, n / 2.0, BACK);
		} else {
			g.fill(mx, my, mx + n, my + n, BACK);
		}
		int tint = cave ? -1 : nightTint(mc);
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, mx, my, 0, 0, n, n, tn, tn, tn, tn, tint);
		if (!circle() && framed) g.outline(left, top, n + 2, n + 2, rim);

		drawEntities(g, mc, a, z, half, cx, cy);
		if (waypoints.get()) drawWaypoints(g, mc, nearby, a, z, half, cx, cy);

		// You: one arrow in the middle.
		g.pose().pushMatrix();
		g.pose().translate(cx + 0.5f, cy + 0.5f);
		if (!rotate.get()) g.pose().rotate((float) Math.toRadians(mc.player.getYRot() + 180));
		arrow(g, 0xFFFFFFFF, 0xF0101014);
		g.pose().popMatrix();

		// Compass letters at the edge: north only, unless you ask for all four.
		if (!compass.is("Off")) {
			for (int i = 0; i < (compass.is("All") ? 4 : 1); i++) {
				double[] s = toScreen(a, LETTER_DIRS[i][0], LETTER_DIRS[i][1], 1);
				double d = half - 6;
				// On a square map the letter slides along the edge instead of cutting the corner.
				double k = circle() ? d : d / Math.max(Math.abs(s[0]), Math.abs(s[1]));
				int lx = cx + (int) Math.round(s[0] * k), ly = cy + (int) Math.round(s[1] * k);
				int lw = HudText.width(mc.font, LETTERS[i]);
				HudText.draw(g, mc.font, LETTERS[i], lx - lw / 2, ly - 4, i == 0 ? 0xFFFF8A80 : 0xD0E4E4F0, true);
			}
		}

		// Corner badges: cave mode, and the zoom for a moment after it changes.
		int inset = circle() ? n / 6 : 3; // clear of the round edge
		if (System.currentTimeMillis() - zoomShownAt < 1500) {
			// The zoom you chose (1x = one screen pixel per block), not the GUI-pixel scale used for drawing.
			String zt = zoomLabel(zoom.get());
			HudText.draw(g, mc.font, zt, mx + n - HudText.width(mc.font, zt) - inset, my + inset, 0xFFFFFFFF, true);
		}

		// One line of information under the map.
		int ly = top + n + 5;
		for (String line : info(mc, n)) {
			int tw = HudText.width(mc.font, line);
			HudText.draw(g, mc.font, line, left + (n + 2 - tw) / 2, ly, text(), true);
			ly += 10;
		}
		MapPerf.MINIMAP_FRAME.add(System.nanoTime() - perfStart);
	}

	/**
	 * Fills the minimap's texture from the map's finished pictures. Only when something changed: you moved or
	 * turned, the zoom or shape changed, or new terrain was shaded.
	 */
	private void drawTerrain(Minecraft mc, MapStore store, boolean cave, int tn, double[] a, double px, double pz, List<Waypoints.Waypoint> nearby) {
		double zp = zoom.get(); // texture pixels per block
		int level = 0;
		for (double s = zp; s <= 0.5 && level < MapStore.LEVELS - 1; s *= 2) level++;
		boolean lines = grid.get() && zp >= 0.25;
		Long slimeSeed = slimeChunks.get() && !cave && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD ? SlimeChunks.seed(mc) : null;
		// Marked areas (traps, farms, zones) tint their blocks in the waypoint's colour.
		List<Waypoints.Waypoint> areas = new ArrayList<>();
		long areaKey = 0;
		for (Waypoints.Waypoint w : nearby) {
			if (!Waypoints.isArea(w)) continue;
			areas.add(w);
			areaKey = areaKey * 31 + w.x * 7L + w.z * 13L + w.sizeX * 17L + w.sizeZ * 19L + w.color;
		}
		boolean round = circle();
		// Snap to whole texture pixels, so standing still (or a tiny sway) redraws nothing.
		long qx = Math.round(px * zp * 2), qz = Math.round(pz * zp * 2);
		// Turning counts in steps of about half a texture pixel at the corners, where it moves the picture most.
		double turn = tn * 1.42;
		long place = (qx * 1_000_003 + qz) * 1_000_003 + Math.round(a[0] * turn) * 8191 + Math.round(a[1] * turn);
		long look = Double.doubleToLongBits(zp) * 31
			^ (round ? 5 : 0) ^ (cave ? 11 : 0) ^ (lines ? 23 : 0) ^ (slimeSeed == null ? 0 : slimeSeed * 41 + 1) ^ areaKey * 131 ^ store.hashCode() * 7919L;
		int version = MapStore.pictureVersion;
		long now = System.nanoTime();
		if (look == drawnLook && drawnVersion != -1) {
			if (place == drawnPlace && version == drawnVersion) return;
			// Not yet: the next frame asks again, so the last movement always gets drawn.
			if (now - drawnAt < REDRAW_NANOS) return;
		}
		drawnPlace = place;
		drawnLook = look;
		drawnVersion = version;
		drawnAt = now;

		// The regions the map can reach, looked up once.
		double reach = tn / zp * 0.7072 + 2;
		int minRx = Math.floorDiv((int) Math.floor(px - reach), MapStore.REGION), maxRx = Math.floorDiv((int) Math.floor(px + reach), MapStore.REGION);
		int minRz = Math.floorDiv((int) Math.floor(pz - reach), MapStore.REGION), maxRz = Math.floorDiv((int) Math.floor(pz + reach), MapStore.REGION);
		int rw = maxRx - minRx + 1, rh = maxRz - minRz + 1;
		int[][] pictures = new int[rw * rh][];
		for (int rz = 0; rz < rh; rz++) {
			for (int rx = 0; rx < rw; rx++) {
				MapStore.Region r = store.want(minRx + rx, minRz + rz, level);
				pictures[rz * rw + rx] = r == null ? null : r.shaded[level];
			}
		}
		int shift = 9 - level, mask = (MapStore.REGION >> level) - 1;
		int originX = minRx * MapStore.REGION, originZ = minRz * MapStore.REGION;
		double inv = 1 / zp;
		double th = tn / 2.0, r2 = th * th, r2in = (th - 1.5) * (th - 1.5);
		// Screen right is a[0..1]; screen up is a[2..3].
		double dxx = a[0] * inv, dzx = a[1] * inv, dxy = -a[2] * inv, dzy = -a[3] * inv;
		int[] out = pixels;
		boolean plain = !lines && slimeSeed == null && areas.isEmpty();
		for (int j = 0; j < tn; j++) {
			double sy = j - th + 0.5;
			double wx = px - originX + (0.5 - th) * dxx + sy * dxy, wz = pz - originZ + (0.5 - th) * dzx + sy * dzy;
			int row = j * tn;
			for (int i = 0; i < tn; i++, wx += dxx, wz += dzx) {
				int edge = 255;
				if (round) {
					double sx = i - th + 0.5, d2 = sx * sx + sy * sy;
					if (d2 > r2) {
						out[row + i] = 0;
						continue;
					}
					// A soft edge one pixel wide.
					if (d2 > r2in) edge = (int) (255 * Math.min(1, (th - Math.sqrt(d2)) / 1.5));
				}
				int bx = (int) Math.floor(wx), bz = (int) Math.floor(wz);
				int rxi = bx >> 9, rzi = bz >> 9;
				int[] pic = rxi >= 0 && rxi < rw && rzi >= 0 && rzi < rh ? pictures[rzi * rw + rxi] : null;
				int c = pic == null ? 0 : pic[((bz >> level) & mask) << shift | ((bx >> level) & mask)];
				if (!plain && c != 0) {
					int ax = bx + originX, az = bz + originZ;
					if (slimeSeed != null && SlimeChunks.isSlime(slimeSeed, ax >> 4, az >> 4)) c = slimeTint(c);
					if (lines && ((ax & 15) == 0 || (az & 15) == 0)) c = lighten(c, 26);
					for (int k = 0; k < areas.size(); k++) {
						Waypoints.Waypoint w = areas.get(k);
						if (!Waypoints.covers(w, ax, az)) continue;
						boolean border = ax == w.x || az == w.z || ax == w.x + Waypoints.width(w) - 1 || az == w.z + Waypoints.length(w) - 1;
						c = blendAbgr(c, w.color, border ? 0.75f : 0.5f);
					}
				}
				if (edge < 255) c = ((c >>> 24) * edge / 255) << 24 | c & 0xFFFFFF;
				out[row + i] = c;
			}
		}
		//? if =26.1 {
		/*org.lwjgl.system.MemoryUtil.memIntBuffer(texture.getPixels().getPointer(), texture.getPixels().getWidth() * texture.getPixels().getHeight()).put(out, 0, tn * tn);
		*///?} elif !=1.21.4 {
		texture.getPixels().getPixelBytes().order(ByteOrder.nativeOrder()).asIntBuffer().put(out, 0, tn * tn);
		//?} else {
		/*com.mojang.blaze3d.platform.NativeImage pixels = texture.getPixels();
		for (int p = 0; p < tn * tn; p++) pixels.setPixel(p % tn, p / tn, net.minecraft.util.ARGB.fromABGR(out[p]));
		*///?}
		texture.upload();
	}

	/** Half widths of the arrow's rows from the tip down; the tail is notched. */
	private static final int[] ARROW_ROWS = {0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6};

	/** A pointed arrow (tip up) centred on the pose, drawn in half pixels so its edges are fine. */
	static void arrow(GuiGraphicsExtractor g, int fill, int rim) {
		g.pose().pushMatrix();
		g.pose().scale(0.5f, 0.5f);
		Quads q = new Quads(g, 36);
		for (int pass = 0; pass < 2; pass++) {
			int grow = pass == 0 ? 2 : 0, color = pass == 0 ? rim : fill;
			for (int row = 0; row < ARROW_ROWS.length; row++) {
				int y = row - 7, w = ARROW_ROWS[row] + grow;
				int notch = row >= 10 ? (row - 9) * 2 - (pass == 0 ? 2 : 0) : 0;
				if (notch > 0) {
					q.fill(-w - 1, y, -notch, y + 1, color);
					q.fill(notch + 1, y, w + 2, y + 1, color);
				} else {
					q.fill(-w - 1, y, w + 2, y + 1, color);
				}
			}
			if (pass == 0) {
				q.fill(-1, -9, 2, -7, rim);
				q.fill(-8, 6, -2, 8, rim);
				q.fill(3, 6, 9, 8, rim);
			}
		}
		q.draw();
		g.pose().popMatrix();
	}

	private record Dot(double sx, double sy, double d2, int kind, boolean level, AbstractClientPlayer player) {
	}

	/** Players and mobs: the nearest few, fading towards the edge of the map. */
	private void drawEntities(GuiGraphicsExtractor g, Minecraft mc, double[] a, double z, double half, int cx, int cy) {
		// Servers like Hypixel forbid showing players and mobs on a map ("radar").
		if (!ServerRules.allows("minimap_radar")) return;
		if (!players.get() && !mobs.get() && !animals.get()) return;
		double range = half / z;
		double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
		List<Dot> dots = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e == mc.player || !(e instanceof LivingEntity) || !e.isAlive()) continue;
			int kind = e instanceof Player ? 0 : e instanceof Enemy ? 1 : 2;
			if (kind == 0 ? !players.get() : kind == 1 ? !mobs.get() : !animals.get()) continue;
			double dx = e.getX() - px, dz = e.getZ() - pz;
			if (Math.abs(dx) > range * 1.5 || Math.abs(dz) > range * 1.5) continue;
			double[] s = toScreen(a, dx, dz, z);
			if (!inside(s[0], s[1], half - 3)) continue;
			// Players first, then by distance.
			dots.add(new Dot(s[0], s[1], dx * dx + dz * dz + (kind == 0 ? 0 : 1e9), kind, Math.abs(e.getY() - py) < 6,
				kind == 0 && faces.get() && e instanceof AbstractClientPlayer p ? p : null));
		}
		dots.sort(Comparator.comparingDouble(Dot::d2));
		int limit = entityLimit.get().intValue();
		// The dots between two faces go out together.
		Quads q = null;
		for (int i = Math.min(limit, dots.size()) - 1; i >= 0; i--) {
			Dot d = dots.get(i);
			int ex = cx + (int) Math.round(d.sx), ey = cy + (int) Math.round(d.sy);
			// Far above or below you: dimmer, so you can tell who's on your level. Near the edge: fading out.
			double far = Math.min(1, Math.hypot(d.sx, d.sy) / half);
			int alpha = (int) ((d.level ? 255 : 140) * (far < 0.7 ? 1 : 1 - (far - 0.7) / 0.3 * 0.55));
			if (d.player != null) {
				if (q != null) q.draw();
				q = null;
				g.fill(ex - 4, ey - 4, ex + 4, ey + 4, (alpha * 7 / 8) << 24);
				PlayerFaceExtractor.extractRenderState(g, d.player.getSkin(), ex - 3, ey - 3, 6, alpha << 24 | 0xFFFFFF);
			} else {
				if (q == null) q = new Quads(g, 2 * (i + 1));
				dot(q, ex, ey, d.kind == 0 ? 3 : 2, alpha << 24 | (d.kind == 0 ? 0xFFFFFF : d.kind == 1 ? 0xF87171 : 0xFACC15));
			}
		}
		if (q != null) q.draw();
	}

	private static void dot(Quads q, int x, int y, int size, int color) {
		int alpha = color >>> 24;
		q.fill(x - size / 2 - 1, y - size / 2 - 1, x - size / 2 + size + 1, y - size / 2 + size + 1, (alpha * 3 / 4) << 24);
		q.fill(x - size / 2, y - size / 2, x - size / 2 + size, y - size / 2 + size, color);
	}

	private static final class Marker {
		final Waypoints.Waypoint w;
		final int x, y;
		int more;

		Marker(Waypoints.Waypoint w, int x, int y) {
			this.w = w;
			this.x = x;
			this.y = y;
		}
	}

	/**
	 * Waypoints: the nearest few on the map (ones that would overlap become one marker with a count), a name for
	 * the nearest only, and small pointers on the rim for the ones off the map.
	 */
	private void drawWaypoints(GuiGraphicsExtractor g, Minecraft mc, List<Waypoints.Waypoint> nearby, double[] a, double z, double half, int cx, int cy) {
		double px = mc.player.getX(), pz = mc.player.getZ();
		int limit = waypointLimit.get().intValue();
		List<Marker> markers = new ArrayList<>();
		int pointers = 0, shown = 0;
		for (Waypoints.Waypoint w : nearby) { // nearest first
			double wx = Waypoints.centerX(w) - px, wz = Waypoints.centerZ(w) - pz;
			double[] s = toScreen(a, wx, wz, z);
			double sx = s[0], sy = s[1];
			boolean death = Waypoints.isDeath(w);
			if (!inside(sx, sy, half - 5)) {
				if (!edgePointers.get() || !death && pointers >= Math.max(3, limit / 2)) continue;
				pointers++;
				double k = circle() ? (half - 3) / Math.hypot(sx, sy) : (half - 3) / Math.max(Math.abs(sx), Math.abs(sy));
				double dist = Math.hypot(wx, wz);
				int alpha = (int) (255 * (dist < 300 ? 1 : Math.max(0.45, 1 - (dist - 300) / 4000)));
				g.pose().pushMatrix();
				g.pose().translate(cx + (float) (sx * k) + 0.5f, cy + (float) (sy * k) + 0.5f);
				g.pose().rotate((float) Math.atan2(sx, -sy));
				// A small triangle pointing out, in the waypoint's colour.
				Quads q = new Quads(g, 7);
				for (int row = 0; row < 4; row++) q.fill(-row - 1, row - 2, row + 2, row - 1, (alpha * 3 / 4) << 24);
				for (int row = 0; row < 3; row++) q.fill(-row, row - 1, row + 1, row, alpha << 24 | w.color & 0xFFFFFF);
				q.draw();
				g.pose().popMatrix();
				continue;
			}
			int x = cx + (int) Math.round(sx), y = cy + (int) Math.round(sy);
			Marker over = null;
			for (Marker m : markers) if (Math.abs(m.x - x) <= 7 && Math.abs(m.y - y) <= 7) over = m;
			if (over != null) {
				over.more++;
				continue;
			}
			if (shown >= limit && !death) continue;
			shown++;
			markers.add(new Marker(w, x, y));
		}
		int names = waypointNames.is("Off") ? 0 : waypointNames.is("Nearest") ? 1 : 3;
		for (int i = markers.size() - 1; i >= 0; i--) {
			Marker m = markers.get(i);
			g.pose().pushMatrix();
			g.pose().translate(m.x, m.y);
			WaypointIcon.draw(g, mc.font, m.w, m.w.icon == null && !Waypoints.isDeath(m.w) ? 3 : 4, 0xFF);
			g.pose().popMatrix();
			if (m.more > 0) {
				// How many more are under this one.
				String count = "+" + m.more;
				g.pose().pushMatrix();
				g.pose().translate(m.x + 4, m.y + 2);
				g.pose().scale(0.5f, 0.5f);
				int cw = HudText.width(mc.font, count);
				g.fill(-2, -2, cw + 2, 10, 0xE0101014);
				HudText.draw(g, mc.font, count, 0, 0, 0xFFFFFFFF, false);
				g.pose().popMatrix();
			}
		}
		// Names: the nearest (or nearest three), small, under the marker.
		for (int i = 0; i < markers.size() && names > 0; i++) {
			Marker m = markers.get(i);
			if (Waypoints.isDeath(m.w) || m.w.name.isEmpty()) continue;
			names--;
			String name = m.w.name.length() > 14 ? m.w.name.substring(0, 13) + "…" : m.w.name;
			int tw = HudText.width(mc.font, name);
			g.pose().pushMatrix();
			double lx = Math.max(cx - half + 2 + tw * 0.375, Math.min(cx + half - 2 - tw * 0.375, m.x + 0.5));
			g.pose().translate((float) lx, m.y + 6);
			g.pose().scale(0.75f, 0.75f);
			g.fill(-tw / 2 - 2, -1, tw / 2 + 3, 9, 0xB00B0C11);
			HudText.draw(g, mc.font, name, -tw / 2, 0, 0xFFF1F1F6, false);
			g.pose().popMatrix();
		}
	}

	/** A zoom for the corner badge: "2x", "½x", "¼x", "0.125x", "1.5x". */
	static String zoomLabel(double zoom) {
		if (zoom == Math.rint(zoom)) return (int) zoom + "x";
		if (zoom == 0.5) return "½x";
		if (zoom == 0.25) return "¼x";
		return new java.math.BigDecimal(zoom).stripTrailingZeros().toPlainString() + "x";
	}

	/** A slime chunk pixel (ABGR): the map colour pulled towards green. */
	private static int slimeTint(int c) {
		int a = c & 0xFF000000;
		int b = (c >> 16) & 255, gr = (c >> 8) & 255, r = c & 255;
		r = r * 6 / 10 + 0x20;
		gr = gr * 6 / 10 + 0x60;
		b = b * 6 / 10 + 0x20;
		return a | b << 16 | gr << 8 | r;
	}

	private static int lighten(int c, int by) {
		int b = Math.min(255, ((c >> 16) & 255) + by), gr = Math.min(255, ((c >> 8) & 255) + by), r = Math.min(255, (c & 255) + by);
		return c & 0xFF000000 | b << 16 | gr << 8 | r;
	}

	/** Mixes an ARGB colour into an ABGR pixel. */
	private static int blendAbgr(int c, int argb, float t) {
		int b = Math.round(((c >> 16) & 255) * (1 - t) + (argb & 255) * t);
		int gr = Math.round(((c >> 8) & 255) * (1 - t) + ((argb >> 8) & 255) * t);
		int r = Math.round((c & 255) * (1 - t) + ((argb >> 16) & 255) * t);
		return c & 0xFF000000 | b << 16 | gr << 8 | r;
	}

	/** A filled circle, one row at a time. */
	private static void disc(GuiGraphicsExtractor g, double cx, double cy, double r, int color) {
		Quads q = new Quads(g, (int) Math.ceil(r * 2) + 2);
		for (int y = (int) Math.floor(cy - r); y < Math.ceil(cy + r); y++) {
			double dy = y + 0.5 - cy;
			double w = Math.sqrt(Math.max(0, r * r - dy * dy));
			q.fill((int) Math.round(cx - w), y, (int) Math.round(cx + w), y + 1, color);
		}
		q.draw();
	}

	private boolean inside(double sx, double sy, double limit) {
		return circle() ? sx * sx + sy * sy <= limit * limit : Math.abs(sx) <= limit && Math.abs(sy) <= limit;
	}
}
