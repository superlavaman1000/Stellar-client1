package com.stellarclient.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.waypoints.Waypoints;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/**
 * A minimap in the corner, in the spirit of Xaero's: terrain colored by block and biome, turning with
 * you (or north up), with players, mobs and waypoints on it. Press M for the full world map.
 */
public class MinimapModule extends HudModule {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "minimap");
	private static final int UNEXPLORED = 0xFF0C0C14;

	public final NumberSetting size = add(new NumberSetting("size", "Size", 100, 60, 200, 5, ""));
	public final NumberSetting zoom = add(new NumberSetting("zoom", "Zoom", 1, 0.25, 4, 0.25, "x"));
	public final BooleanSetting rotate = add(new BooleanSetting("rotate", "Turn with you (off: north up)", true));
	public final ModeSetting shape = add(new ModeSetting("shape", "Shape", "Square", "Square", "Circle"));
	public final BooleanSetting players = add(new BooleanSetting("players", "Show players", true));
	public final BooleanSetting mobs = add(new BooleanSetting("mobs", "Show hostile mobs", true));
	public final BooleanSetting animals = add(new BooleanSetting("animals", "Show animals", false));
	public final BooleanSetting waypoints = add(new BooleanSetting("waypoints", "Show waypoints", true));
	public final BooleanSetting coordinates = add(new BooleanSetting("coordinates", "Coordinates under the map", true));
	public final BooleanSetting alwaysRecord = add(new BooleanSetting("always_record", "Keep mapping while the minimap is hidden", true));

	private DynamicTexture texture;
	private int textureSize;

	public MinimapModule() {
		super("minimap", "Minimap", "A map in the corner with players, mobs and waypoints.",
			Category.WORLD, true, 4, 4, true, false);
	}

	@Override
	public String description() {
		String k = boundKey(StellarClient.OPEN_MAP);
		return super.description() + (k == null ? " The world map key is unbound (Controls)." : " " + k + " opens the world map.");
	}

	public static boolean recordAlways() {
		Module m = Modules.byId("minimap");
		return m instanceof MinimapModule mm && mm.alwaysRecord.get();
	}

	private int mapSize() {
		return size.get().intValue();
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.player != null && mc.level != null;
	}

	@Override
	public int width(Minecraft mc) {
		return mapSize() + 4;
	}

	@Override
	public int height(Minecraft mc) {
		return mapSize() + 4 + (coordinates.get() ? 12 : 0);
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

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		int n = mapSize();
		MapStore store = MapStore.get(mc);
		if (store == null) return;
		if (texture == null || textureSize != n) {
			if (texture != null) mc.getTextureManager().release(TEXTURE);
			texture = new DynamicTexture(() -> "Stellar minimap", new NativeImage(n, n, true));
			textureSize = n;
			mc.getTextureManager().register(TEXTURE, texture);
		}

		double z = zoom.get();
		double[] a = axes(mc);
		double px = mc.player.getX(), pz = mc.player.getZ();
		double half = n / 2.0, r2 = half * half;
		NativeImage img = texture.getPixels();
		for (int j = 0; j < n; j++) {
			double sy = j - half + 0.5;
			for (int i = 0; i < n; i++) {
				double sx = i - half + 0.5;
				if (circle() && sx * sx + sy * sy > r2) {
					img.setPixel(i, j, 0);
					continue;
				}
				// Screen right is a[0..1]; screen up is a[2..3].
				double wx = px + (sx * a[0] - sy * a[2]) / z;
				double wz = pz + (sx * a[1] - sy * a[3]) / z;
				int c = store.color((int) Math.floor(wx), (int) Math.floor(wz));
				img.setPixel(i, j, c == 0 ? UNEXPLORED : c);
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
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, mx, my, 0, 0, n, n, n, n, n, n);
		if (!circle()) g.outline(mx - 1, my - 1, n + 2, n + 2, Theme.withAlpha(accent(), 0x90));
		int cx = mx + n / 2, cy = my + n / 2;

		// Entities.
		double range = half / z;
		// Servers like Hypixel forbid showing players and mobs on a map ("radar").
		boolean radar = com.stellarclient.data.ServerRules.allows("minimap_radar");
		for (Entity e : radar ? mc.level.entitiesForRendering() : java.util.List.<Entity>of()) {
			if (e == mc.player || !(e instanceof LivingEntity) || !e.isAlive()) continue;
			int color;
			int dot;
			if (e instanceof Player) {
				if (!players.get()) continue;
				color = 0xFFFFFFFF;
				dot = 3;
			} else if (e instanceof Enemy) {
				if (!mobs.get()) continue;
				color = 0xFFF87171;
				dot = 2;
			} else {
				if (!animals.get()) continue;
				color = 0xFFFACC15;
				dot = 2;
			}
			double dx = e.getX() - px, dz = e.getZ() - pz;
			if (Math.abs(dx) > range * 1.5 || Math.abs(dz) > range * 1.5) continue;
			double[] s = toScreen(a, dx, dz, z);
			if (!inside(s[0], s[1], half - 2)) continue;
			int ex = cx + (int) Math.round(s[0]), ey = cy + (int) Math.round(s[1]);
			g.fill(ex - dot / 2 - 1, ey - dot / 2 - 1, ex - dot / 2 + dot + 1, ey - dot / 2 + dot + 1, 0xC0000000);
			g.fill(ex - dot / 2, ey - dot / 2, ex - dot / 2 + dot, ey - dot / 2 + dot, color);
		}

		// Waypoints: on the map, or pinned to the edge in their direction.
		if (waypoints.get()) {
			for (Waypoints.Waypoint w : Waypoints.nearby(mc)) {
				double[] s = toScreen(a, w.x + 0.5 - px, w.z + 0.5 - pz, z);
				double sx = s[0], sy = s[1];
				double limit = half - 4;
				boolean edge = !inside(sx, sy, limit);
				if (edge) {
					double scale = circle() ? limit / Math.hypot(sx, sy) : limit / Math.max(Math.abs(sx), Math.abs(sy));
					sx *= scale;
					sy *= scale;
				}
				int wx = cx + (int) Math.round(sx), wy = cy + (int) Math.round(sy);
				g.fill(wx - 3, wy - 3, wx + 3, wy + 3, 0xE0000000);
				g.fill(wx - 2, wy - 2, wx + 2, wy + 2, w.color);
				if (!edge && z >= 1) {
					String initial = w.name.isEmpty() ? "" : w.name.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
					g.text(mc.font, initial, wx - mc.font.width(initial) / 2, wy - 12, w.color, true);
				}
			}
		}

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

		if (coordinates.get()) {
			String text = mc.player.getBlockX() + ", " + mc.player.getBlockY() + ", " + mc.player.getBlockZ();
			int tw = mc.font.width(text);
			g.text(mc.font, text, left + (n + 4 - tw) / 2, top + n + 6, text(), true);
		}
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
