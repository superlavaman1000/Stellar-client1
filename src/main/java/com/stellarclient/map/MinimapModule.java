package com.stellarclient.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import com.stellarclient.data.ServerRules;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.Theme;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.waypoints.WaypointIcon;
import com.stellarclient.waypoints.Waypoints;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
 * A minimap in the corner, in the spirit of Xaero's: terrain coloured by block and biome, turning with
 * you (or north up), cave mode underground, player faces, mobs, waypoints and an info panel. M opens the
 * full world map.
 */
public class MinimapModule extends HudModule {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "minimap");
	private static final int UNEXPLORED = 0xFF0C0C14;
	private static final double[] ZOOMS = {0.125, 0.25, 0.5, 1, 2, 3, 4, 6, 8};

	public final NumberSetting size = add(new NumberSetting("size", "Size", 100, 60, 200, 5, ""));
	// Saved as map_zoom (was zoom) so everyone starts from the new, closer default.
	public final NumberSetting zoom = add(new NumberSetting("map_zoom", "Zoom (1x = one pixel per block)", 2, 0.125, 8, 0.125, "x"));
	public final BooleanSetting rotate = add(new BooleanSetting("rotate", "Turn with you (off: north up)", true));
	public final ModeSetting shape = add(new ModeSetting("shape", "Shape", "Square", "Square", "Circle"));
	public final ModeSetting caves = add(new ModeSetting("caves", "Cave mode", "Off", "Auto", "Always", "Off"));
	public final BooleanSetting players = add(new BooleanSetting("players", "Show players", false));
	public final BooleanSetting faces = add(new BooleanSetting("faces", "Players as their faces", true));
	public final BooleanSetting mobs = add(new BooleanSetting("mobs", "Show hostile mobs", false));
	public final BooleanSetting animals = add(new BooleanSetting("animals", "Show animals", false));
	public final BooleanSetting waypoints = add(new BooleanSetting("waypoints", "Show waypoints", true));
	public final BooleanSetting grid = add(new BooleanSetting("grid", "Chunk grid", false));
	public final BooleanSetting slimeChunks = add(new BooleanSetting("slime_chunks", "Slime chunks (needs the seed)", false));
	public final BooleanSetting coordinates = add(new BooleanSetting("coordinates", "Coordinates", true));
	public final BooleanSetting facing = add(new BooleanSetting("facing", "Facing direction", true));
	public final BooleanSetting biome = add(new BooleanSetting("biome", "Biome", true));
	public final BooleanSetting time = add(new BooleanSetting("time", "Time of day", false));
	public final BooleanSetting alwaysRecord = add(new BooleanSetting("always_record", "Keep mapping while the minimap is hidden", true));

	private DynamicTexture texture;
	private int textureSize;
	/** When the zoom last changed, to show the new zoom for a moment. */
	private long zoomShownAt;

	public MinimapModule() {
		super("minimap", "Minimap", "A map in the corner with caves, players, mobs and waypoints.",
			Category.WORLD, false, 4, 4, true, false);
	}

	@Override
	public String description() {
		String k = boundKey(StellarClient.OPEN_MAP);
		return super.description() + (k == null ? " The world map key is unbound (Controls)." : " " + k + " opens the world map.");
	}

	/** Whether "Show players" is on (the world map follows it too). */
	public static boolean showsPlayers() {
		return Modules.byId("minimap") instanceof MinimapModule mm && mm.players.get();
	}

	public static boolean recordAlways() {
		Module m = Modules.byId("minimap");
		return m instanceof MinimapModule mm && mm.alwaysRecord.get();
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
		return mapSize() + 4;
	}

	@Override
	public int height(Minecraft mc) {
		int lines = mc.player == null ? 0 : infoLines(mc).size();
		return mapSize() + 4 + (lines > 0 ? lines * 10 + 2 : 0);
	}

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

	/** The lines under the map: coordinates, facing, biome, time. */
	private List<String> infoLines(Minecraft mc) {
		List<String> lines = new ArrayList<>();
		// Reduced debug info from the server: no coordinates, facing or biome (like F3).
		boolean hidden = ServerRules.hidesCoordinates(mc);
		if (coordinates.get()) lines.add(hidden ? "Hidden by server" : mc.player.getBlockX() + ", " + mc.player.getBlockY() + ", " + mc.player.getBlockZ());
		if (facing.get() && !hidden) {
			float yaw = ((mc.player.getYRot() % 360) + 360) % 360; // 0 = south
			String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
			String dir = names[(int) Math.floor((yaw + 22.5) / 45) % 8];
			int bearing = Math.round((yaw + 180) % 360); // compass bearing: 0 = north
			lines.add(dir + "  " + bearing + "°");
		}
		if (biome.get() && mc.level != null && !hidden) {
			mc.level.getBiome(mc.player.blockPosition()).unwrapKey().ifPresent(k ->
				lines.add(Component.translatable(k.identifier().toLanguageKey("biome")).getString()));
		}
		if (time.get() && mc.level != null) {
			long t = (mc.level.getOverworldClockTime() + 6000) % 24000; // 0 = midnight
			int hours = (int) (t / 1000), minutes = (int) (t % 1000 * 60 / 1000);
			lines.add(String.format(Locale.ROOT, "%02d:%02d  Day %d", hours, minutes, mc.level.getOverworldClockTime() / 24000L + 1));
		}
		return lines;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		int n = mapSize();
		MapStore store = MapStore.get(mc);
		if (store == null) return;
		long perfStart = System.nanoTime();
		// The map is drawn at the screen's real resolution, so at 1x one block is one screen pixel.
		int scale = Math.max(1, mc.getWindow().getGuiScale());
		int tn = Math.min(n * scale, 1024);
		double ppg = tn / (double) n; // texture pixels per GUI pixel
		if (texture == null || textureSize != tn) {
			if (texture != null) mc.getTextureManager().release(TEXTURE);
			texture = new DynamicTexture(() -> "Stellar minimap", new NativeImage(tn, tn, true));
			textureSize = tn;
			mc.getTextureManager().register(TEXTURE, texture);
		}

		double z = zoom.get() / ppg; // GUI pixels per block, used by markers and the grid
		double[] a = axes(mc);
		double px = mc.player.getX(), pz = mc.player.getZ();
		double half = n / 2.0, r2 = half * half;
		boolean cave = showingCaves(mc);
		boolean lines = grid.get() && zoom.get() >= 0.25;
		Long slimeSeed = slimeChunks.get() && !cave && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD ? SlimeChunks.seed(mc) : null;
		NativeImage img = texture.getPixels();
		double th = tn / 2.0;
		// Marked areas (traps, farms, zones) tint their blocks in the waypoint's colour.
		List<Waypoints.Waypoint> areas = new ArrayList<>();
		if (waypoints.get()) for (Waypoints.Waypoint w : Waypoints.nearby(mc)) if (Waypoints.isArea(w)) areas.add(w);
		boolean round = circle();
		MapStore.Region region = null;
		int regionX = Integer.MIN_VALUE, regionZ = Integer.MIN_VALUE;
		for (int j = 0; j < tn; j++) {
			double sy = (j - th + 0.5) / ppg;
			for (int i = 0; i < tn; i++) {
				double sx = (i - th + 0.5) / ppg;
				if (round && sx * sx + sy * sy > r2) {
					img.setPixel(i, j, 0);
					continue;
				}
				// Screen right is a[0..1]; screen up is a[2..3].
				int bx = (int) Math.floor(px + (sx * a[0] - sy * a[2]) / z);
				int bz = (int) Math.floor(pz + (sx * a[1] - sy * a[3]) / z);
				int c;
				if (cave) {
					c = CaveMap.color(bx, bz);
				} else {
					// Neighbouring pixels nearly always share a region: look it up only when it changes.
					int rx = Math.floorDiv(bx, MapStore.REGION), rz = Math.floorDiv(bz, MapStore.REGION);
					if (rx != regionX || rz != regionZ) {
						regionX = rx;
						regionZ = rz;
						region = store.region(rx, rz, false);
					}
					c = region == null ? 0 : region.color(bx, bz);
				}
				if (c == 0) c = UNEXPLORED;
				if (slimeSeed != null && SlimeChunks.isSlime(slimeSeed, bx >> 4, bz >> 4)) c = slimeTint(c);
				if (lines && ((bx & 15) == 0 || (bz & 15) == 0)) c = MapScanner.darken(c, 1.25f);
				for (int k = 0; k < areas.size(); k++) {
					Waypoints.Waypoint w = areas.get(k);
					if (!Waypoints.covers(w, bx, bz)) continue;
					boolean border = bx == w.x || bz == w.z || bx == w.x + Waypoints.width(w) - 1 || bz == w.z + Waypoints.length(w) - 1;
					c = MapScanner.blend(c, 0xFF000000 | w.color, border ? 0.75f : 0.5f);
				}
				img.setPixel(i, j, c);
			}
		}
		texture.upload();

		// Frame.
		int mx = left + 2, my = top + 2;
		if (circle()) {
			disc(g, left + (n + 4) / 2.0, top + (n + 4) / 2.0, (n + 4) / 2.0, Theme.withAlpha(accent(), 0x90));
			disc(g, left + (n + 4) / 2.0, top + (n + 4) / 2.0, (n + 4) / 2.0 - 1, 0xC0000000);
		} else {
			Theme.rounded(g, left, top, n + 4, n + 4, 2, 0xC0000000);
		}
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, mx, my, 0, 0, n, n, tn, tn, tn, tn);
		if (!circle()) g.outline(mx - 1, my - 1, n + 2, n + 2, Theme.withAlpha(accent(), 0x90));
		int cx = mx + n / 2, cy = my + n / 2;

		drawEntities(g, mc, a, z, half, cx, cy);
		if (waypoints.get()) drawWaypoints(g, mc, a, z, half, cx, cy);

		// You: an arrow in the middle.
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		if (!rotate.get()) g.pose().rotate((float) Math.toRadians(mc.player.getYRot() + 180));
		for (int row = 0; row < 7; row++) {
			int w = row / 2;
			g.fill(-w - 1, row - 4, w + 2, row - 3, 0xE0000000);
		}
		for (int row = 0; row < 6; row++) {
			int w = row / 2;
			g.fill(-w, row - 3, w + 1, row - 2, 0xFFFFFFFF);
		}
		g.pose().popMatrix();

		// Compass letters at the edge.
		String[] letters = {"N", "E", "S", "W"};
		double[][] dirs = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
		for (int i = 0; i < 4; i++) {
			double[] s = toScreen(a, dirs[i][0], dirs[i][1], 1);
			double d = half - 5;
			int lx = cx + (int) Math.round(s[0] * d), ly = cy + (int) Math.round(s[1] * d);
			int lw = mc.font.width(letters[i]);
			g.text(mc.font, letters[i], lx - lw / 2, ly - 4, i == 0 ? 0xFFF87171 : 0xFFE4E4F0, true);
		}

		// Corner badges: cave mode, and the zoom for a moment after it changes.
		if (cave) {
			int inset = circle() ? n / 6 : 3; // clear of the round edge
			g.text(mc.font, "Caves", mx + inset, my + inset, 0xFFB4B4C8, true);
		}
		if (System.currentTimeMillis() - zoomShownAt < 1500) {
			// The zoom you chose (1x = one screen pixel per block), not the GUI-pixel scale used for drawing.
			String zt = zoomLabel(zoom.get());
			int inset = circle() ? n / 6 : 3; // clear of the round edge
			g.text(mc.font, zt, mx + n - mc.font.width(zt) - inset, my + inset, 0xFFFFFFFF, true);
		}

		// Info under the map.
		int ly = top + n + 6;
		for (String line : infoLines(mc)) {
			int tw = mc.font.width(line);
			g.text(mc.font, line, left + (n + 4 - tw) / 2, ly, text(), true);
			ly += 10;
		}
		MapPerf.MINIMAP_FRAME.add(System.nanoTime() - perfStart);
	}

	private void drawEntities(GuiGraphicsExtractor g, Minecraft mc, double[] a, double z, double half, int cx, int cy) {
		// Servers like Hypixel forbid showing players and mobs on a map ("radar").
		if (!ServerRules.allows("minimap_radar")) return;
		double range = half / z;
		double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
		List<AbstractClientPlayer> heads = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e == mc.player || !(e instanceof LivingEntity) || !e.isAlive()) continue;
			double dx = e.getX() - px, dz = e.getZ() - pz;
			if (Math.abs(dx) > range * 1.5 || Math.abs(dz) > range * 1.5) continue;
			double[] s = toScreen(a, dx, dz, z);
			if (!inside(s[0], s[1], half - 3)) continue;
			int ex = cx + (int) Math.round(s[0]), ey = cy + (int) Math.round(s[1]);
			// Far above or below you: dimmer, so you can tell who's on your level.
			boolean level = Math.abs(e.getY() - py) < 6;
			if (e instanceof Player) {
				if (!players.get()) continue;
				if (faces.get() && e instanceof AbstractClientPlayer p) {
					heads.add(p);
					continue;
				}
				dot(g, ex, ey, 3, level ? 0xFFFFFFFF : 0x90FFFFFF);
			} else if (e instanceof Enemy) {
				if (mobs.get()) dot(g, ex, ey, 2, level ? 0xFFF87171 : 0x80F87171);
			} else if (animals.get()) {
				dot(g, ex, ey, 2, level ? 0xFFFACC15 : 0x80FACC15);
			}
		}
		// Faces on top of the dots.
		for (AbstractClientPlayer p : heads) {
			double[] s = toScreen(a, p.getX() - px, p.getZ() - pz, z);
			int ex = cx + (int) Math.round(s[0]), ey = cy + (int) Math.round(s[1]);
			boolean level = Math.abs(p.getY() - py) < 6;
			g.fill(ex - 5, ey - 5, ex + 5, ey + 5, level ? 0xE0000000 : 0x80000000);
			PlayerFaceExtractor.extractRenderState(g, p.getSkin(), ex - 4, ey - 4, 8, level ? 0xFFFFFFFF : 0x99FFFFFF);
		}
	}

	private static void dot(GuiGraphicsExtractor g, int x, int y, int size, int color) {
		int alpha = color >>> 24;
		g.fill(x - size / 2 - 1, y - size / 2 - 1, x - size / 2 + size + 1, y - size / 2 + size + 1, (alpha * 3 / 4) << 24);
		g.fill(x - size / 2, y - size / 2, x - size / 2 + size, y - size / 2 + size, color);
	}

	/** Waypoints: on the map, or pinned to the edge in their direction. */
	private void drawWaypoints(GuiGraphicsExtractor g, Minecraft mc, double[] a, double z, double half, int cx, int cy) {
		double px = mc.player.getX(), pz = mc.player.getZ();
		for (Waypoints.Waypoint w : Waypoints.nearby(mc)) {
			double[] s = toScreen(a, Waypoints.centerX(w) - px, Waypoints.centerZ(w) - pz, z);
			double sx = s[0], sy = s[1];
			double limit = half - 4;
			boolean edge = !inside(sx, sy, limit);
			if (edge) {
				double scale = circle() ? limit / Math.hypot(sx, sy) : limit / Math.max(Math.abs(sx), Math.abs(sy));
				sx *= scale;
				sy *= scale;
			}
			int wx = cx + (int) Math.round(sx), wy = cy + (int) Math.round(sy);
			g.pose().pushMatrix();
			g.pose().translate(wx, wy);
			WaypointIcon.draw(g, mc.font, w, w.icon == null && !Waypoints.isDeath(w) ? 3 : 4, 0xFF);
			g.pose().popMatrix();
			if (Waypoints.isDeath(w)) continue;
			if (!edge && z >= 1) {
				String initial = w.name.isEmpty() ? "" : w.name.substring(0, 1).toUpperCase(Locale.ROOT);
				g.text(mc.font, initial, wx - mc.font.width(initial) / 2, wy - 12, w.color, true);
			}
		}
	}

	/** A zoom for the corner badge: "2x", "½x", "¼x", "0.125x", "1.5x". */
	static String zoomLabel(double zoom) {
		if (zoom == Math.rint(zoom)) return (int) zoom + "x";
		if (zoom == 0.5) return "½x";
		if (zoom == 0.25) return "¼x";
		return new java.math.BigDecimal(zoom).stripTrailingZeros().toPlainString() + "x";
	}

	/** A slime chunk pixel: the map colour pulled towards green (the pixel's red and blue are swapped in memory, which doesn't matter here). */
	private static int slimeTint(int c) {
		int a = c & 0xFF000000;
		int r = (c >> 16) & 255, gr = (c >> 8) & 255, b = c & 255;
		r = r * 6 / 10 + 0x20;
		gr = gr * 6 / 10 + 0x60;
		b = b * 6 / 10 + 0x20;
		return a | r << 16 | gr << 8 | b;
	}

	/** A filled circle, one row at a time. */
	private static void disc(GuiGraphicsExtractor g, double cx, double cy, double r, int color) {
		for (int y = (int) Math.floor(cy - r); y < Math.ceil(cy + r); y++) {
			double dy = y + 0.5 - cy;
			double w = Math.sqrt(Math.max(0, r * r - dy * dy));
			g.fill((int) Math.round(cx - w), y, (int) Math.round(cx + w), y + 1, color);
		}
	}

	private boolean inside(double sx, double sy, double limit) {
		return circle() ? sx * sx + sy * sy <= limit * limit : Math.abs(sx) <= limit && Math.abs(sy) <= limit;
	}
}
