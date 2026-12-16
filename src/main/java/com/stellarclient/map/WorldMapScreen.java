package com.stellarclient.map;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.Profiles;
import com.stellarclient.data.ServerRules;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.social.Notifications;
import com.stellarclient.social.SocialClient;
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
 * Tabs switch dimension; the side panel lists every waypoint; F follows you, G shows a grid.
 */
public class WorldMapScreen extends Screen {
	private static final double MIN_SCALE = 1 / 16.0, MAX_SCALE = 16;
	private static final String OVERWORLD = "minecraft:overworld", NETHER = "minecraft:the_nether", END = "minecraft:the_end";
	private static final int PANEL_W = 150;

	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private final List<Hit> hits = new ArrayList<>();
	private double centerX, centerZ;
	/** Screen pixels per block. */
	private double scale = 1;
	private boolean dragging, dragged;
	private double dragStartX, dragStartY, dragCenterX, dragCenterZ;
	/** The dimension shown (you can look at the Nether from the Overworld). */
	private String dimension;
	private boolean follow, grid, panel = true;
	private int panelScroll;

	private Waypoints.Waypoint selected;
	private int popupX, popupY;

	/** The add/edit waypoint box: the waypoint being edited (null when adding), where, and the colour picked. */
	private boolean editing;
	private Waypoints.Waypoint editTarget;
	private int editX, editY, editZ, editColor;
	private EditBox nameBox;

	public WorldMapScreen() {
		super(Component.literal("World Map"));
	}

	@Override
	protected void init() {
		if (minecraft.player != null && dimension == null) {
			dimension = Waypoints.dimension(minecraft);
			centerX = minecraft.player.getX();
			centerZ = minecraft.player.getZ();
		}
		if (editing) openEditor(editTarget, editX, editY, editZ); // rebuild the name box after a resize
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
		if (grid) drawGrid(g);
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
		boolean busy = editing || selected != null;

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
		for (Waypoints.Waypoint w : Waypoints.inDimension(minecraft, dimension)) {
			if (w.hidden) continue;
			int wx = screenX(w.x + 0.5), wy = screenY(w.z + 0.5);
			if (Waypoints.isDeath(w)) {
				g.fill(wx - 5, wy - 5, wx + 5, wy + 5, 0xE0000000);
				g.centeredText(font, "☠", wx, wy - 4, 0xFFFFFFFF);
			} else {
				g.fill(wx - 4, wy - 4, wx + 4, wy + 4, 0xE0000000);
				g.fill(wx - 3, wy - 3, wx + 3, wy + 3, w.color);
			}
			if (scale >= 0.25) {
				int nw = font.width(w.name);
				g.fill(wx - nw / 2 - 2, wy - 16, wx + nw / 2 + 3, wy - 6, 0x90000000);
				g.text(font, w.name, wx - nw / 2, wy - 15, 0xFFFFFFFF, false);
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
		if (editing) drawEditor(g, mx, my);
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
		Theme.rounded(g, 6, height - 22, font.width(info.toString()) + 16, 16, 2, 0xD00E0E18);
		g.text(font, info.toString(), 14, height - 18, Theme.TEXT, false);

		String zoomText = scale >= 1 ? trim(scale) + ":1" : "1:" + trim(1 / scale);
		String help = "Right-click: add waypoint · Space: you · " + zoomText;
		int hw = font.width(help) + 16;
		int left = panel ? width - PANEL_W - 12 : width - 6;
		if (font.width(info.toString()) + 30 + hw < left) {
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
				minecraft.player.getBlockY(), minecraft.player.getBlockZ())));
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
			if (Waypoints.isDeath(w)) g.text(font, "☠", x + 8, ry + 2, nameColor, false);
			else g.fill(x + 9, ry + 4, x + 15, ry + 10, w.hidden ? (w.color & 0x55FFFFFF) : w.color);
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
				centerX = target.x + 0.5;
				centerZ = target.z + 0.5;
				follow = false;
				select(target, screenX(target.x + 0.5), screenY(target.z + 0.5));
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
		popupX = Math.max(4, Math.min(width - 128, wx + 8));
		popupY = Math.max(28, Math.min(height - 100, wy - 6));
	}

	/** Options for the clicked waypoint. */
	private void drawPopup(GuiGraphicsExtractor g, int mx, int my) {
		Waypoints.Waypoint w = selected;
		int x = popupX, y = popupY, pw = 124;
		Theme.rounded(g, x, y, pw, 98, 3, 0xF00E0E18);
		hits.add(new Hit(x, y, pw, 98, () -> { }));
		g.fill(x + 6, y + 6, x + 12, y + 12, w.color);
		g.text(font, Ui.ellipsize(font, w.name, pw - 22), x + 16, y + 5, Theme.TEXT, false);
		g.text(font, w.x + ", " + w.y + ", " + w.z, x + 6, y + 17, Theme.TEXT_FAINT, false);
		popupButton(g, mx, my, x + 6, y + 30, pw - 12, "Edit", () -> {
			openEditor(w, w.x, w.y, w.z);
			selected = null;
		});
		popupButton(g, mx, my, x + 6, y + 46, pw - 12, w.hidden ? "Show" : "Hide", () -> {
			w.hidden = !w.hidden;
			Waypoints.changed();
		});
		popupButton(g, mx, my, x + 6, y + 62, pw - 12, SocialClient.party != null ? "Share with party" : "Share (join a party)", () -> {
			if (SocialClient.party == null) {
				Notifications.toast("No party", "Join or start a party to share waypoints.", 0xFFFACC15);
				return;
			}
			SocialClient.send("party_waypoint", "name", w.name, "x", w.x, "y", w.y, "z", w.z,
				"server", String.valueOf(Profiles.currentKey(minecraft)), "dimension", w.dimension);
			Notifications.toast("Waypoint shared", w.name + " sent to your party.", 0xFF4ADE80);
			selected = null;
		});
		popupButton(g, mx, my, x + 6, y + 78, pw - 12, "Delete", () -> {
			Waypoints.remove(minecraft, w);
			selected = null;
		});
	}

	private void popupButton(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String label, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, 14);
		Theme.rounded(g, x, y, w, 14, 2, hover ? 0x33FFFFFF : 0x1AFFFFFF);
		g.centeredText(font, label, x + w / 2, y + 3, hover ? Theme.TEXT : Theme.TEXT_DIM);
		hits.add(new Hit(x, y, w, 14, action));
	}

	// ---------- add / edit box ----------

	private int editorX() {
		return width / 2 - 100;
	}

	private int editorY() {
		return height / 2 - 50;
	}

	private void openEditor(Waypoints.Waypoint target, int x, int y, int z) {
		editing = true;
		editTarget = target;
		editX = x;
		editY = y;
		editZ = z;
		if (nameBox != null) removeWidget(nameBox);
		String name = target != null ? target.name : nameBox != null ? nameBox.getValue() : "";
		if (target == null && nameBox == null) editColor = Waypoints.nextColor(minecraft);
		else if (target != null) editColor = target.color;
		nameBox = new EditBox(font, editorX() + 10, editorY() + 24, 180, 16, Component.literal("Waypoint name"));
		nameBox.setMaxLength(32);
		nameBox.setValue(name);
		nameBox.setHint(Component.literal("Waypoint " + (Waypoints.here(minecraft).size() + 1)));
		addRenderableWidget(nameBox);
		setFocused(nameBox);
		selected = null;
	}

	private void closeEditor() {
		editing = false;
		editTarget = null;
		if (nameBox != null) removeWidget(nameBox);
		nameBox = null;
	}

	private void saveEditor() {
		String name = nameBox.getValue().trim();
		if (editTarget != null) {
			if (!name.isEmpty()) editTarget.name = name;
			editTarget.color = editColor;
			Waypoints.changed();
		} else {
			Waypoints.Waypoint w = Waypoints.add(minecraft, name, editX, editY, editZ, dimension, editColor);
			Notifications.toast("Waypoint added", w.name + " at " + w.x + ", " + w.y + ", " + w.z, w.color);
		}
		closeEditor();
	}

	private void drawEditor(GuiGraphicsExtractor g, int mx, int my) {
		int x = editorX(), y = editorY(), w = 200, h = 100;
		g.fill(0, 0, width, height, 0x66000000);
		Theme.rounded(g, x, y, w, h, 3, 0xF8121220);
		hits.add(new Hit(0, 0, width, height, this::closeEditor)); // clicking outside cancels
		hits.add(new Hit(x, y, w, h, () -> { }));
		g.text(font, editTarget == null ? "New waypoint" : "Edit waypoint", x + 10, y + 9, Theme.TEXT, false);
		String at = editX + ", " + editY + ", " + editZ;
		g.text(font, at, x + w - 10 - font.width(at), y + 9, Theme.TEXT_FAINT, false);
		// Colours.
		int cx = x + 10;
		for (int c : Waypoints.COLORS) {
			boolean on = c == editColor;
			boolean hover = Ui.inside(mx, my, cx, y + 48, 18, 14);
			if (on) g.fill(cx - 1, y + 47, cx + 19, y + 63, 0xFFFFFFFF);
			g.fill(cx, y + 48, cx + 18, y + 62, hover && !on ? (c & 0xCCFFFFFF) : c);
			final int color = c;
			hits.add(new Hit(cx, y + 48, 18, 14, () -> editColor = color));
			cx += 22;
		}
		// Save / Cancel.
		popupButton(g, mx, my, x + 10, y + 74, 86, "Cancel", this::closeEditor);
		boolean hover = Ui.inside(mx, my, x + 104, y + 74, 86, 16);
		Theme.rounded(g, x + 104, y + 74, 86, 16, 2, hover ? 0xFF8B6CF0 : 0xFF7C5CE0);
		g.centeredText(font, "Save", x + 147, y + 78, 0xFFFFFFFF);
		hits.add(new Hit(x + 104, y + 74, 86, 16, this::saveEditor));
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
			if (editing && nameBox != null && Ui.inside(event.x(), event.y(), nameBox.getX(), nameBox.getY(), nameBox.getWidth(), nameBox.getHeight())) {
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
			if (editing) return true;
			selected = null;
			dragging = true;
			dragged = false;
			dragStartX = event.x();
			dragStartY = event.y();
			dragCenterX = centerX;
			dragCenterZ = centerZ;
			return true;
		}
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && minecraft.level != null && !editing) {
			int x = (int) Math.floor(worldX(event.x())), z = (int) Math.floor(worldZ(event.y()));
			int y = here() && minecraft.level.hasChunk(x >> 4, z >> 4)
				? minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : minecraft.player.getBlockY();
			openEditor(null, x, y, z);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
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
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY == 0 || editing) return false;
		if (panel && mouseX >= width - PANEL_W - 6) {
			panelScroll -= (int) Math.signum(scrollY);
			return true;
		}
		// Zoom around the cursor, so the spot under it stays put (or around you while following).
		double ax = follow ? width / 2.0 : mouseX, ay = follow ? height / 2.0 : mouseY;
		double wx = worldX(ax), wz = worldZ(ay);
		scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale * (scrollY > 0 ? 1.25 : 0.8)));
		if (Math.abs(scale - Math.round(scale)) < 0.06 && scale >= 1) scale = Math.round(scale); // land on whole steps
		centerX = wx - (ax - width / 2.0) / scale;
		centerZ = wz - (ay - height / 2.0) / scale;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (editing) {
			if (event.isEscape()) {
				closeEditor();
				return true;
			}
			if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
				saveEditor();
				return true;
			}
			return super.keyPressed(event); // typing in the name box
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

	/** For tests: open the add-waypoint box at a spot. */
	public void testAddWaypoint(int x, int y, int z) {
		openEditor(null, x, y, z);
	}

	/** For tests: type a name and save the box. */
	public void testSaveWaypoint(String name, int color) {
		nameBox.setValue(name);
		editColor = color;
		saveEditor();
	}
}
