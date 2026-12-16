package com.stellarclient.map;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.Profiles;
import com.stellarclient.data.ServerRules;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.social.Notifications;
import com.stellarclient.social.SocialClient;
import com.stellarclient.waypoints.WaypointEditorScreen;
import com.stellarclient.waypoints.WaypointIcon;
import com.stellarclient.waypoints.Waypoints;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The full-screen world map (M): everywhere you've explored, in any dimension of this world.
 * Drag to pan, scroll to zoom, right-click to add a waypoint, click one to edit, share or delete it.
 * Tabs switch dimension; the side panel lists every waypoint; F follows you, G shows a grid, S slime chunks.
 */
public class WorldMapScreen extends Screen {
	private static final double MIN_SCALE = 1 / 16.0, MAX_SCALE = 16;
	private static final String OVERWORLD = "minecraft:overworld", NETHER = "minecraft:the_nether", END = "minecraft:the_end";
	private static final int PANEL_W = 150;

	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private final List<Hit> hits = new ArrayList<>();
	private double centerX, centerZ;
	/** GUI pixels per block; it opens at one real screen pixel per block (-1 until then). */
	private double scale = -1;
	private boolean dragging, dragged;
	/** Shift+drag marks an area: the block where it started and where the pointer is now (null when not marking). */
	private int[] markFrom, markTo;
	private double dragStartX, dragStartY, dragCenterX, dragCenterZ;
	/** The dimension shown (you can look at the Nether from the Overworld). */
	private String dimension;
	private boolean follow, grid, panel = true;
	private int panelScroll;

	private Waypoints.Waypoint selected;
	private int popupX, popupY;

	/** Slime chunks overlay (Overworld only), and the box for typing a server's seed. */
	private static boolean slime;
	private boolean seedPrompt;
	private EditBox seedBox;

	public WorldMapScreen() {
		super(Component.literal("World Map"));
	}

	@Override
	protected void init() {
		if (scale < 0) scale = 1.0 / guiScale();
		if (minecraft.player != null && dimension == null) {
			dimension = Waypoints.dimension(minecraft);
			centerX = minecraft.player.getX();
			centerZ = minecraft.player.getZ();
		}
		if (seedPrompt) openSeedPrompt(); // rebuild the seed box after a resize
	}

	/** Real screen pixels per GUI pixel. */
	private double guiScale() {
		return Math.max(1, minecraft.getWindow().getGuiScale());
	}

	private boolean here() {
		return minecraft.level != null && Waypoints.dimension(minecraft).equals(dimension);
	}

	private double worldX(double sx) {
		return centerX + (sx - width / 2.0) / scale;
	}

	private double worldZ(double sy) {
		return centerZ + (sy - height / 2.0) / scale;
	}

	private int screenX(double wx) {
		return (int) Math.floor(width / 2.0 + (wx - centerX) * scale);
	}

	private int screenY(double wz) {
		return (int) Math.floor(height / 2.0 + (wz - centerZ) * scale);
	}

	// ---------- drawing ----------

	/** The map itself goes in the background layer, so the name box and buttons draw on top of it. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		g.fill(0, 0, width, height, 0xFF07070C);
		MapStore store = dimension == null ? null : MapStore.viewing(minecraft, dimension);
		if (store == null || minecraft.player == null) return;
		if (follow && here()) {
			centerX = minecraft.player.getX();
			centerZ = minecraft.player.getZ();
		}

		int minRx = Math.floorDiv((int) Math.floor(worldX(0)), MapStore.REGION);
		int maxRx = Math.floorDiv((int) Math.floor(worldX(width)), MapStore.REGION);
		int minRz = Math.floorDiv((int) Math.floor(worldZ(0)), MapStore.REGION);
		int maxRz = Math.floorDiv((int) Math.floor(worldZ(height)), MapStore.REGION);
		for (int rx = minRx; rx <= maxRx; rx++) {
			for (int rz = minRz; rz <= maxRz; rz++) {
				Identifier tex = store.texture(minecraft, rx, rz);
				if (tex == null) continue;
				int x0 = screenX(rx * (double) MapStore.REGION), x1 = screenX((rx + 1) * (double) MapStore.REGION);
				int y0 = screenY(rz * (double) MapStore.REGION), y1 = screenY((rz + 1) * (double) MapStore.REGION);
				g.blit(RenderPipelines.GUI_TEXTURED, tex, x0, y0, 0, 0, x1 - x0, y1 - y0, MapStore.REGION, MapStore.REGION,
					MapStore.REGION, MapStore.REGION);
			}
		}
		store.releaseTexturesExcept(minecraft, minRx, minRz, maxRx, maxRz);
		if (slime) drawSlime(g);
		if (grid) drawGrid(g);
	}

	/** Slime chunks in green, when the seed is known and the chunks are big enough to see. */
	private void drawSlime(GuiGraphicsExtractor g) {
		Long seed = SlimeChunks.seed(minecraft);
		if (seed == null || !OVERWORLD.equals(dimension) || scale * 16 < 3) return;
		int minCx = Math.floorDiv((int) Math.floor(worldX(0)), 16), maxCx = Math.floorDiv((int) Math.floor(worldX(width)), 16);
		int minCz = Math.floorDiv((int) Math.floor(worldZ(0)), 16), maxCz = Math.floorDiv((int) Math.floor(worldZ(height)), 16);
		boolean edges = scale * 16 >= 8;
		for (int cx = minCx; cx <= maxCx; cx++) {
			for (int cz = minCz; cz <= maxCz; cz++) {
				if (!SlimeChunks.isSlime(seed, cx, cz)) continue;
				int x0 = screenX(cx * 16.0), x1 = screenX(cx * 16.0 + 16), y0 = screenY(cz * 16.0), y1 = screenY(cz * 16.0 + 16);
				g.fill(x0, y0, x1, y1, 0x5539D353);
				if (edges) g.outline(x0, y0, x1 - x0, y1 - y0, 0xB04ADE80);
			}
		}
	}

	/** Chunk lines when zoomed in, region lines (512 blocks) when zoomed out. */
	private void drawGrid(GuiGraphicsExtractor g) {
		int step = scale >= 1 ? 16 : MapStore.REGION;
		int color = scale >= 1 ? 0x22FFFFFF : 0x40FFFFFF;
		for (int x = Math.floorDiv((int) worldX(0), step) * step; x <= worldX(width); x += step) {
			int sx = screenX(x);
			g.fill(sx, 0, sx + 1, height, color);
		}
		for (int z = Math.floorDiv((int) worldZ(0), step) * step; z <= worldZ(height); z += step) {
			int sy = screenY(z);
			g.fill(0, sy, width, sy + 1, color);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		hits.clear();
		if (minecraft.player == null || dimension == null) {
			g.centeredText(font, "Join a world to see its map.", width / 2, height / 2, Theme.TEXT_DIM);
			super.extractRenderState(g, mx, my, partialTick);
			return;
		}
		boolean busy = seedPrompt || selected != null;

		// Other players (where the server allows it), then waypoints, then you.
		if (here() && ServerRules.allows("minimap_radar")) {
			for (Player p : minecraft.level.players()) {
				if (p == minecraft.player || !(p instanceof AbstractClientPlayer cp)) continue;
				int px = screenX(p.getX()), py = screenY(p.getZ());
				g.fill(px - 6, py - 6, px + 6, py + 6, 0xE0000000);
				PlayerFaceExtractor.extractRenderState(g, cp.getSkin(), px - 5, py - 5, 10);
				if (!busy && Ui.inside(mx, my, px - 6, py - 6, 12, 12)) tooltip(g, p.getName().getString(), mx, my);
			}
		}
		Waypoints.Waypoint hovered = null;
		// The area being marked with Shift+drag, with its size.
		if (markFrom != null) {
			int ax = Math.min(markFrom[0], markTo[0]), az = Math.min(markFrom[1], markTo[1]);
			int aw = Math.abs(markTo[0] - markFrom[0]) + 1, al = Math.abs(markTo[1] - markFrom[1]) + 1;
			int x0 = screenX(ax), x1 = Math.max(x0 + 1, screenX(ax + aw)), y0 = screenY(az), y1 = Math.max(y0 + 1, screenY(az + al));
			g.fill(x0, y0, x1, y1, 0x60FACC15);
			g.outline(x0, y0, x1 - x0, y1 - y0, 0xFFFACC15);
			String size = aw + " × " + al;
			Theme.rounded(g, x1 + 3, y1 + 2, font.width(size) + 6, 11, 2, 0xC0000000);
			g.text(font, size, x1 + 6, y1 + 4, 0xFFFACC15, false);
		}
		// Marked areas first, under the markers: their blocks tinted in the waypoint's colour, with an edge.
		for (Waypoints.Waypoint w : Waypoints.inDimension(minecraft, dimension)) {
			if (w.hidden || !Waypoints.isArea(w)) continue;
			int x0 = screenX(w.x), x1 = Math.max(x0 + 1, screenX(w.x + Waypoints.width(w)));
			int y0 = screenY(w.z), y1 = Math.max(y0 + 1, screenY(w.z + Waypoints.length(w)));
			g.fill(x0, y0, x1, y1, Theme.withAlpha(w.color, 0x80));
			g.outline(x0, y0, x1 - x0, y1 - y0, Theme.withAlpha(w.color, 0xF0));
		}
		for (Waypoints.Waypoint w : Waypoints.inDimension(minecraft, dimension)) {
			if (w.hidden) continue;
			int wx = screenX(Waypoints.centerX(w)), wy = screenY(Waypoints.centerZ(w));
			g.pose().pushMatrix();
			g.pose().translate(wx, wy);
			WaypointIcon.draw(g, font, w, 4, 0xFF);
			g.pose().popMatrix();
			if (scale >= 0.25) {
				int nw = font.width(w.name);
				Theme.rounded(g, wx - nw / 2 - 3, wy - 18, nw + 7, 11, 2, 0xA0000000);
				g.fill(wx - nw / 2 - 3, wy - 8, wx + nw / 2 + 4, wy - 7, Theme.withAlpha(w.color, 0xC0));
				g.text(font, w.name, wx - nw / 2, wy - 16, 0xFFFFFFFF, false);
			}
			if (Ui.inside(mx, my, wx - 5, wy - 5, 11, 11)) hovered = w;
			final Waypoints.Waypoint target = w;
			hits.add(new Hit(wx - 5, wy - 5, 11, 11, () -> select(target, wx, wy)));
		}
		if (here()) {
			int ppx = screenX(minecraft.player.getX()), ppy = screenY(minecraft.player.getZ());
			g.pose().pushMatrix();
			g.pose().translate(ppx, ppy);
			g.pose().rotate((float) Math.toRadians(minecraft.player.getYRot() + 180));
			for (int row = 0; row < 9; row++) g.fill(-row / 2 - 1, row - 5, row / 2 + 2, row - 4, 0xE0000000);
			for (int row = 0; row < 8; row++) g.fill(-row / 2, row - 4, row / 2 + 1, row - 3, 0xFFFFFFFF);
			g.pose().popMatrix();
		}

		drawTopBar(g, mx, my);
		drawBottomBar(g, mx, my);
		if (panel) drawPanel(g, mx, my);

		if (hovered != null && !busy) {
			String dist = here() ? "  " + Math.round(Waypoints.distance(minecraft, hovered)) + " m" : "";
			tooltip(g, hovered.name + "  " + hovered.x + ", " + hovered.y + ", " + hovered.z + dist, mx, my);
		}
		if (selected != null) drawPopup(g, mx, my);
		if (seedPrompt) drawSeedPrompt(g, mx, my);
		super.extractRenderState(g, mx, my, partialTick); // the name box, on top
	}

	private void drawTopBar(GuiGraphicsExtractor g, int mx, int my) {
		int x = 6;
		Theme.rounded(g, x, 6, font.width("World Map") + 14, 18, 2, 0xD00E0E18);
		g.text(font, "World Map", x + 7, 11, Theme.TEXT, false);
		x += font.width("World Map") + 20;
		String current = minecraft.level == null ? OVERWORLD : Waypoints.dimension(minecraft);
		for (String dim : new String[] {OVERWORLD, NETHER, END}) {
			if (!dim.equals(current) && !MapStore.explored(minecraft, dim)) continue;
			String label = dimensionName(dim);
			x = chip(g, mx, my, x, 6, label, dim.equals(dimension), () -> showDimension(dim));
		}
		if (!current.equals(OVERWORLD) && !current.equals(NETHER) && !current.equals(END)) {
			x = chip(g, mx, my, x, 6, dimensionName(current), current.equals(dimension), () -> showDimension(current));
		}

		// Right side: toggles.
		int rx = width - 6;
		rx = chipRight(g, mx, my, rx, "Waypoints", panel, () -> panel = !panel);
		rx = chipRight(g, mx, my, rx, "Grid (G)", grid, () -> grid = !grid);
		if (OVERWORLD.equals(dimension)) {
			if (slime && !SlimeChunks.automatic(minecraft) && SlimeChunks.seed(minecraft) != null) rx = chipRight(g, mx, my, rx, "Seed", false, this::openSeedPrompt);
			rx = chipRight(g, mx, my, rx, "Slime (S)", slime, this::toggleSlime);
		}
		if (here()) chipRight(g, mx, my, rx, "Follow (F)", follow, () -> follow = !follow);
	}

	private int chip(GuiGraphicsExtractor g, int mx, int my, int x, int y, String label, boolean on, Runnable action) {
		int w = font.width(label) + 14;
		boolean hover = Ui.inside(mx, my, x, y, w, 18);
		Theme.rounded(g, x, y, w, 18, 2, on ? 0xE07C5CE0 : hover ? 0xE0262636 : 0xD00E0E18);
		g.text(font, label, x + 7, y + 5, on || hover ? Theme.TEXT : Theme.TEXT_DIM, false);
		hits.add(new Hit(x, y, w, 18, action));
		return x + w + 4;
	}

	private int chipRight(GuiGraphicsExtractor g, int mx, int my, int right, String label, boolean on, Runnable action) {
		int w = font.width(label) + 14;
		chip(g, mx, my, right - w, 6, label, on, action);
		return right - w - 4;
	}

	private void drawBottomBar(GuiGraphicsExtractor g, int mx, int my) {
		int bx = (int) Math.floor(worldX(mx)), bz = (int) Math.floor(worldZ(my));
		StringBuilder info = new StringBuilder().append(bx).append(", ").append(bz);
		if (here() && minecraft.level.hasChunk(bx >> 4, bz >> 4)) {
			int y = minecraft.level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
			info.setLength(0);
			info.append(bx).append(", ").append(y).append(", ").append(bz);
			minecraft.level.getBiome(new BlockPos(bx, y, bz)).unwrapKey().ifPresent(k ->
				info.append("  ·  ").append(Component.translatable(k.identifier().toLanguageKey("biome")).getString()));
		}
		if (dimension.equals(NETHER)) info.append("  ·  Overworld ").append(bx * 8).append(", ").append(bz * 8);
		info.append("  ·  Chunk ").append(bx >> 4).append(", ").append(bz >> 4);
		Long seed = slime && OVERWORLD.equals(dimension) ? SlimeChunks.seed(minecraft) : null;
		boolean slimeHere = seed != null && SlimeChunks.isSlime(seed, bx >> 4, bz >> 4);
		String tag = slimeHere ? "Slime chunk" : "";
		int infoW = font.width(info.toString()) + 16 + (slimeHere ? font.width(tag) + 12 : 0);
		Theme.rounded(g, 6, height - 22, infoW, 16, 2, 0xD00E0E18);
		g.text(font, info.toString(), 14, height - 18, Theme.TEXT, false);
		if (slimeHere) {
			int tx = 14 + font.width(info.toString()) + 6;
			Theme.rounded(g, tx, height - 20, font.width(tag) + 8, 12, 2, 0xFF22A447);
			g.text(font, tag, tx + 4, height - 18, 0xFFFFFFFF, false);
		}
		if (slime && OVERWORLD.equals(dimension) && seed == null && SlimeChunks.seed(minecraft) == null) {
			String need = "Slime chunks need this server's seed: click Slime (S)";
			Theme.rounded(g, 6, height - 40, font.width(need) + 16, 16, 2, 0xD0221A08);
			g.text(font, need, 14, height - 36, Theme.WARN, false);
		} else if (slime && OVERWORLD.equals(dimension) && scale * 16 < 3) {
			String zoom = "Zoom in to see slime chunks";
			Theme.rounded(g, 6, height - 40, font.width(zoom) + 16, 16, 2, 0xD00E0E18);
			g.text(font, zoom, 14, height - 36, Theme.TEXT_DIM, false);
		}

		double px = scale * guiScale(); // screen pixels per block: 1:1 is one pixel for each block
		String zoomText = px >= 1 ? trim(px) + ":1" : "1:" + trim(1 / px);
		String help = "Right-click: waypoint · Shift+drag: area · Space: you · " + zoomText;
		int hw = font.width(help) + 16;
		int left = panel ? width - PANEL_W - 12 : width - 6;
		if (infoW + 14 + hw < left) {
			Theme.rounded(g, left - hw, height - 22, hw, 16, 2, 0xD00E0E18);
			g.text(font, help, left - hw + 8, height - 18, Theme.TEXT_DIM, false);
		}
	}

	private static String trim(double v) {
		return Math.abs(v - Math.round(v)) < 0.05 ? String.valueOf(Math.round(v)) : String.format(Locale.ROOT, "%.1f", v);
	}

	/** The waypoint list on the right: click one to go there on the map. */
	private void drawPanel(GuiGraphicsExtractor g, int mx, int my) {
		int x = width - PANEL_W - 6, y = 30, h = height - 58;
		Theme.rounded(g, x, y, PANEL_W, h, 3, 0xE00E0E18);
		g.text(font, "Waypoints", x + 8, y + 7, Theme.TEXT, false);
		hits.add(new Hit(x, y, PANEL_W, h, () -> { })); // clicks on the panel don't drag the map
		int addW = font.width("+ Here") + 10;
		if (here()) {
			boolean hover = Ui.inside(mx, my, x + PANEL_W - addW - 6, y + 4, addW, 14);
			Theme.rounded(g, x + PANEL_W - addW - 6, y + 4, addW, 14, 2, hover ? 0xFF8B6CF0 : 0xFF7C5CE0);
			g.text(font, "+ Here", x + PANEL_W - addW - 1, y + 7, 0xFFFFFFFF, false);
			hits.add(new Hit(x + PANEL_W - addW - 6, y + 4, addW, 14, () -> openEditor(null, minecraft.player.getBlockX(),
				minecraft.player.getBlockY(), minecraft.player.getBlockZ(), Waypoints.dimension(minecraft))));
		}

		List<Waypoints.Waypoint> list = new ArrayList<>(Waypoints.inDimension(minecraft, dimension));
		if (here()) list.sort(Comparator.comparingDouble(w -> Waypoints.distance(minecraft, w)));
		int rowH = 22, top = y + 24, rows = (h - 30) / rowH;
		panelScroll = Math.max(0, Math.min(panelScroll, Math.max(0, list.size() - rows)));
		if (list.isEmpty()) {
			g.text(font, "Right-click the map", x + 8, top + 4, Theme.TEXT_FAINT, false);
			g.text(font, "to add one.", x + 8, top + 14, Theme.TEXT_FAINT, false);
		}
		for (int i = panelScroll; i < list.size() && i < panelScroll + rows; i++) {
			Waypoints.Waypoint w = list.get(i);
			int ry = top + (i - panelScroll) * rowH;
			boolean hover = Ui.inside(mx, my, x + 4, ry, PANEL_W - 8, rowH - 2);
			if (hover || w == selected) Theme.rounded(g, x + 4, ry, PANEL_W - 8, rowH - 2, 2, 0x22FFFFFF);
			int nameColor = w.hidden ? Theme.TEXT_FAINT : Theme.TEXT;
			g.pose().pushMatrix();
			g.pose().translate(x + 12, ry + 9);
			WaypointIcon.draw(g, font, w, 3, w.hidden ? 0x60 : 0xFF);
			g.pose().popMatrix();
			g.text(font, Ui.ellipsize(font, w.name, PANEL_W - 50), x + 20, ry + 2, nameColor, false);
			String sub = here() ? Math.round(Waypoints.distance(minecraft, w)) + " m" : w.x + ", " + w.z;
			g.text(font, sub, x + 20, ry + 11, Theme.TEXT_FAINT, false);
			// Eye: show or hide on the maps and in the world.
			String eye = w.hidden ? "◌" : "◉";
			int ex = x + PANEL_W - 18;
			boolean eyeHover = Ui.inside(mx, my, ex - 2, ry + 2, 12, 14);
			g.text(font, eye, ex, ry + 5, eyeHover ? Theme.TEXT : Theme.TEXT_FAINT, false);
			final Waypoints.Waypoint target = w;
			hits.add(new Hit(x + 4, ry, PANEL_W - 26, rowH - 2, () -> {
				centerX = Waypoints.centerX(target);
				centerZ = Waypoints.centerZ(target);
				follow = false;
				select(target, screenX(Waypoints.centerX(target)), screenY(Waypoints.centerZ(target)));
			}));
			hits.add(new Hit(ex - 2, ry + 2, 12, 14, () -> {
				target.hidden = !target.hidden;
				Waypoints.changed();
			}));
		}
		if (list.size() > rows) {
			String more = (panelScroll + 1) + "–" + Math.min(list.size(), panelScroll + rows) + " of " + list.size();
			g.text(font, more, x + 8, y + h - 11, Theme.TEXT_FAINT, false);
		}
	}

	private void tooltip(GuiGraphicsExtractor g, String text, int mx, int my) {
		int w = font.width(text) + 10;
		int x = Math.min(width - w - 2, mx + 10), y = Math.max(2, my - 16);
		Theme.rounded(g, x, y, w, 14, 2, 0xF00E0E18);
		g.text(font, text, x + 5, y + 3, Theme.TEXT, false);
	}

	private void select(Waypoints.Waypoint w, int wx, int wy) {
		selected = w;
		popupX = Math.max(4, Math.min(width - 154, wx + 10));
		popupY = Math.max(28, Math.min(height - 132, wy - 8));
	}

	/** The clicked waypoint: its details and what you can do with it. */
	private void drawPopup(GuiGraphicsExtractor g, int mx, int my) {
		Waypoints.Waypoint w = selected;
		int x = popupX, y = popupY, pw = 150, ph = 128;
		Ui.shadow(g, x, y, pw, ph);
		Theme.rounded(g, x, y, pw, ph, 3, Theme.withAlpha(w.color, 0x90));
		Theme.rounded(g, x + 1, y + 1, pw - 2, ph - 2, 2, 0xF80E0E18);
		hits.add(new Hit(x, y, pw, ph, () -> { }));
		g.pose().pushMatrix();
		g.pose().translate(x + 12, y + 12);
		WaypointIcon.draw(g, font, w, 5, 0xFF);
		g.pose().popMatrix();
		g.text(font, Ui.ellipsize(font, w.name, pw - 32), x + 24, y + 5, Theme.TEXT, false);
		String sub = dimensionName(w.dimension) + (here() && w.dimension.equals(Waypoints.dimension(minecraft))
			? "  ·  " + Math.round(Waypoints.distance(minecraft, w)) + " m" : "");
		g.text(font, sub, x + 24, y + 15, Theme.TEXT_FAINT, false);
		g.text(font, "X " + w.x + "   Y " + w.y + "   Z " + w.z, x + 8, y + 29, Theme.TEXT_DIM, false);
		// Little state pills: what's showing.
		int sx = x + 8;
		sx = pill(g, sx, y + 41, w.hidden ? "Hidden" : "Visible", !w.hidden);
		sx = pill(g, sx, y + 41, "Beam", Waypoints.beam(w));
		pill(g, sx, y + 41, "Marker", Waypoints.marker(w));

		int by = y + 56, bw = pw - 16;
		popupButton(g, mx, my, x + 8, by, bw, "✎  Edit waypoint", () -> {
			Waypoints.Waypoint target = w;
			selected = null;
			minecraft.gui.setScreen(new WaypointEditorScreen(this, target));
		});
		int half = (bw - 4) / 2;
		popupButton(g, mx, my, x + 8, by + 17, half, w.hidden ? "Show" : "Hide", () -> {
			w.hidden = !w.hidden;
			Waypoints.changed();
		});
		popupButton(g, mx, my, x + 12 + half, by + 17, half, w.noBeam ? "Beam: off" : "Beam: on", () -> {
			w.noBeam = !w.noBeam;
			Waypoints.changed();
		});
		popupButton(g, mx, my, x + 8, by + 34, bw, SocialClient.party != null ? "Share with party" : "Share (join a party)", () -> {
			if (SocialClient.party == null) {
				Notifications.toast("No party", "Join or start a party to share waypoints.", 0xFFFACC15);
				return;
			}
			SocialClient.send("party_waypoint", "name", w.name, "x", w.x, "y", w.y, "z", w.z,
				"server", String.valueOf(Profiles.currentKey(minecraft)), "dimension", w.dimension);
			Notifications.toast("Waypoint shared", w.name + " sent to your party.", 0xFF4ADE80);
			selected = null;
		});
		boolean delHover = Ui.inside(mx, my, x + 8, by + 51, bw, 14);
		Theme.rounded(g, x + 8, by + 51, bw, 14, 2, delHover ? 0xFFDC2626 : 0x30F87171);
		g.centeredText(font, "Delete", x + 8 + bw / 2, by + 54, delHover ? 0xFFFFFFFF : Theme.BAD);
		hits.add(new Hit(x + 8, by + 51, bw, 14, () -> {
			Waypoints.remove(minecraft, w);
			selected = null;
		}));
	}

	private int pill(GuiGraphicsExtractor g, int x, int y, String label, boolean on) {
		int w = font.width(label) + 8;
		Theme.rounded(g, x, y, w, 11, 2, on ? 0x3022C55E : 0x18FFFFFF);
		g.text(font, label, x + 4, y + 2, on ? Theme.GOOD : Theme.TEXT_FAINT, false);
		return x + w + 3;
	}

	private void popupButton(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String label, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, 14);
		Theme.rounded(g, x, y, w, 14, 2, hover ? 0x33FFFFFF : 0x1AFFFFFF);
		g.centeredText(font, label, x + w / 2, y + 3, hover ? Theme.TEXT : Theme.TEXT_DIM);
		hits.add(new Hit(x, y, w, 14, action));
	}

	// ---------- the waypoint editor and the seed box ----------

	private void openEditor(Waypoints.Waypoint target, int x, int y, int z, String dim) {
		selected = null;
		minecraft.gui.setScreen(target != null ? new WaypointEditorScreen(this, target) : new WaypointEditorScreen(this, x, y, z, dim));
	}

	private void toggleSlime() {
		if (!slime && !SlimeChunks.automatic(minecraft) && SlimeChunks.seed(minecraft) == null) {
			openSeedPrompt();
			return;
		}
		slime = !slime;
	}

	private void openSeedPrompt() {
		seedPrompt = true;
		selected = null;
		if (seedBox != null) removeWidget(seedBox);
		String value = seedBox != null ? seedBox.getValue() : SlimeChunks.seed(minecraft) == null ? "" : String.valueOf(SlimeChunks.seed(minecraft));
		seedBox = new EditBox(font, width / 2 - 100, height / 2 - 6, 200, 16, Component.literal("World seed"));
		seedBox.setMaxLength(64);
		seedBox.setValue(value);
		seedBox.setHint(Component.literal("e.g. -4172144997902289642"));
		addRenderableWidget(seedBox);
		setFocused(seedBox);
	}

	private void closeSeedPrompt() {
		seedPrompt = false;
		if (seedBox != null) removeWidget(seedBox);
		seedBox = null;
	}

	private void saveSeed() {
		Long seed = SlimeChunks.parse(seedBox.getValue());
		SlimeChunks.setSeed(minecraft, seed);
		slime = seed != null;
		closeSeedPrompt();
	}

	private void drawSeedPrompt(GuiGraphicsExtractor g, int mx, int my) {
		int w = 220, h = 92, x = width / 2 - w / 2, y = height / 2 - 40;
		g.fill(0, 0, width, height, 0x66000000);
		Theme.rounded(g, x, y, w, h, 3, 0xF8121220);
		hits.add(new Hit(0, 0, width, height, this::closeSeedPrompt));
		hits.add(new Hit(x, y, w, h, () -> { }));
		g.text(font, "Slime chunks", x + 10, y + 8, Theme.TEXT, false);
		g.text(font, "Enter this server's world seed.", x + 10, y + 20, Theme.TEXT_FAINT, false);
		popupButton(g, mx, my, x + 10, y + h - 22, 64, "Cancel", this::closeSeedPrompt);
		if (SlimeChunks.seed(minecraft) != null) {
			popupButton(g, mx, my, x + 78, y + h - 22, 64, "Forget", () -> {
				SlimeChunks.setSeed(minecraft, null);
				slime = false;
				closeSeedPrompt();
			});
		}
		boolean hover = Ui.inside(mx, my, x + w - 74, y + h - 22, 64, 14);
		Theme.rounded(g, x + w - 74, y + h - 22, 64, 14, 2, hover ? 0xFF8B6CF0 : 0xFF7C5CE0);
		g.centeredText(font, "Save", x + w - 42, y + h - 19, 0xFFFFFFFF);
		hits.add(new Hit(x + w - 74, y + h - 22, 64, 14, this::saveSeed));
	}

	// ---------- switching dimension ----------

	private static String dimensionName(String id) {
		return switch (id) {
			case OVERWORLD -> "Overworld";
			case NETHER -> "Nether";
			case END -> "End";
			default -> {
				String path = id.substring(id.indexOf(':') + 1).replace('_', ' ');
				yield Character.toUpperCase(path.charAt(0)) + path.substring(1);
			}
		};
	}

	private void showDimension(String dim) {
		if (dim.equals(dimension)) return;
		// Keep looking at the same place: the Nether is 8 times smaller.
		double factor = dimension.equals(NETHER) && dim.equals(OVERWORLD) ? 8 : dimension.equals(OVERWORLD) && dim.equals(NETHER) ? 1 / 8.0 : 1;
		dimension = dim;
		selected = null;
		follow = false;
		if (dim.equals(END)) {
			centerX = 0;
			centerZ = 0;
		} else if (here()) {
			centerX = minecraft.player.getX();
			centerZ = minecraft.player.getZ();
		} else {
			centerX *= factor;
			centerZ *= factor;
		}
	}

	// ---------- input ----------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			if (seedPrompt && seedBox != null && Ui.inside(event.x(), event.y(), seedBox.getX(), seedBox.getY(), seedBox.getWidth(), seedBox.getHeight())) {
				return super.mouseClicked(event, doubleClick);
			}
			for (int i = hits.size() - 1; i >= 0; i--) {
				Hit h = hits.get(i);
				if (Ui.inside(event.x(), event.y(), h.x(), h.y(), h.w(), h.h())) {
					h.action().run();
					Ui.click();
					return true;
				}
			}
			if (seedPrompt) return true;
			selected = null;
			if (event.hasShiftDown() && minecraft.level != null) {
				int bx = (int) Math.floor(worldX(event.x())), bz = (int) Math.floor(worldZ(event.y()));
				markFrom = new int[] {bx, bz};
				markTo = new int[] {bx, bz};
				return true;
			}
			dragging = true;
			dragged = false;
			dragStartX = event.x();
			dragStartY = event.y();
			dragCenterX = centerX;
			dragCenterZ = centerZ;
			return true;
		}
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && minecraft.level != null && !seedPrompt) {
			int x = (int) Math.floor(worldX(event.x())), z = (int) Math.floor(worldZ(event.y()));
			int y = here() && minecraft.level.hasChunk(x >> 4, z >> 4)
				? minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : minecraft.player.getBlockY();
			openEditor(null, x, y, z, dimension);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (markFrom != null) {
			markTo = new int[] {(int) Math.floor(worldX(event.x())), (int) Math.floor(worldZ(event.y()))};
			return true;
		}
		if (!dragging) return super.mouseDragged(event, dx, dy);
		centerX = dragCenterX - (event.x() - dragStartX) / scale;
		centerZ = dragCenterZ - (event.y() - dragStartY) / scale;
		if (Math.abs(event.x() - dragStartX) + Math.abs(event.y() - dragStartY) > 3) {
			dragged = true;
			follow = false;
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (markFrom != null) {
			int x0 = Math.min(markFrom[0], markTo[0]), z0 = Math.min(markFrom[1], markTo[1]);
			int w = Math.abs(markTo[0] - markFrom[0]) + 1, l = Math.abs(markTo[1] - markFrom[1]) + 1;
			markFrom = markTo = null;
			int y = here() && minecraft.level.hasChunk(x0 >> 4, z0 >> 4)
				? minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x0, z0) : minecraft.player.getBlockY();
			selected = null;
			minecraft.gui.setScreen(new WaypointEditorScreen(this, x0, y, z0, dimension).area(w, l));
			return true;
		}
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY == 0 || seedPrompt) return false;
		if (panel && mouseX >= width - PANEL_W - 6) {
			panelScroll -= (int) Math.signum(scrollY);
			return true;
		}
		// Zoom around the cursor, so the spot under it stays put (or around you while following).
		double ax = follow ? width / 2.0 : mouseX, ay = follow ? height / 2.0 : mouseY;
		double wx = worldX(ax), wz = worldZ(ay);
		scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale * (scrollY > 0 ? 1.25 : 0.8)));
		// Land on whole steps of real screen pixels per block (1:1, 2:1...).
		double px = scale * guiScale();
		if (Math.abs(px - Math.round(px)) < 0.06 && px >= 1) scale = Math.round(px) / guiScale();
		centerX = wx - (ax - width / 2.0) / scale;
		centerZ = wz - (ay - height / 2.0) / scale;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (seedPrompt) {
			if (event.isEscape()) {
				closeSeedPrompt();
				return true;
			}
			if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
				saveSeed();
				return true;
			}
			return super.keyPressed(event); // typing in the seed box
		}
		if (event.isEscape() && selected != null) {
			selected = null;
			return true;
		}
		if (event.key() == InputConstants.KEY_SPACE && minecraft.player != null) {
			showDimension(Waypoints.dimension(minecraft));
			centerX = minecraft.player.getX();
			centerZ = minecraft.player.getZ();
			return true;
		}
		if (event.key() == InputConstants.KEY_F && here()) {
			follow = !follow;
			return true;
		}
		if (event.key() == InputConstants.KEY_G) {
			grid = !grid;
			return true;
		}
		if (event.key() == InputConstants.KEY_S && OVERWORLD.equals(dimension)) {
			toggleSlime();
			return true;
		}
		if (net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.isActiveAndMatches(com.stellarclient.StellarClient.OPEN_MAP, event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		MapStore.closeViewing();
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** For tests: the map's center and zoom. */
	public String describe() {
		return String.format(Locale.ROOT, "%.1f %.1f %.3f", centerX, centerZ, scale);
	}

	/** For tests: open the waypoint editor for a new waypoint at a spot. */
	public void testAddWaypoint(int x, int y, int z) {
		openEditor(null, x, y, z, dimension);
	}

	/** For tests: turn the slime chunk overlay on or off. */
	public static void testSlime(boolean on) {
		slime = on;
	}

	/** For tests: click a waypoint's icon on the map, to open its popup. */
	public void testSelect(Waypoints.Waypoint w) {
		select(w, screenX(Waypoints.centerX(w)), screenY(Waypoints.centerZ(w)));
	}
}
