package com.stellarclient.map;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.Profiles;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.social.Notifications;
import com.stellarclient.social.SocialClient;
import com.stellarclient.waypoints.Waypoints;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The full-screen world map (M): everywhere you've explored in this world and dimension.
 * Drag to pan, scroll to zoom, right-click to drop a waypoint, click a waypoint to share or delete it.
 */
public class WorldMapScreen extends Screen {
	private static final double MIN_SCALE = 0.0625, MAX_SCALE = 8;

	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private final List<Hit> hits = new ArrayList<>();
	private double centerX, centerZ;
	/** Screen pixels per block. */
	private double scale = 1;
	private boolean dragging;
	private double dragStartX, dragStartY, dragCenterX, dragCenterZ;
	private Waypoints.Waypoint selected;
	private int popupX, popupY;

	public WorldMapScreen() {
		super(Component.literal("World Map"));
	}

	@Override
	protected void init() {
		if (minecraft.player != null && centerX == 0 && centerZ == 0) {
			centerX = minecraft.player.getX();
			centerZ = minecraft.player.getZ();
		}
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

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		g.fill(0, 0, width, height, 0xFF07070C);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		MapStore store = MapStore.get(minecraft);
		if (store == null || minecraft.player == null) {
			g.centeredText(font, "Join a world to see its map.", width / 2, height / 2, Theme.TEXT_DIM);
			return;
		}

		// Explored regions.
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

		// Other players in view distance.
		for (Player p : minecraft.level.players()) {
			if (p == minecraft.player || !com.stellarclient.data.ServerRules.allows("minimap_radar")) continue;
			int px = screenX(p.getX()), py = screenY(p.getZ());
			g.fill(px - 2, py - 2, px + 3, py + 3, 0xC0000000);
			g.fill(px - 1, py - 1, px + 2, py + 2, 0xFFFFFFFF);
			if (Ui.inside(mx, my, px - 4, py - 4, 9, 9)) tooltip(g, p.getName().getString(), mx, my);
		}

		// Waypoints.
		Waypoints.Waypoint hovered = null;
		for (Waypoints.Waypoint w : Waypoints.nearby(minecraft)) {
			int wx = screenX(w.x + 0.5), wy = screenY(w.z + 0.5);
			g.fill(wx - 4, wy - 4, wx + 4, wy + 4, 0xE0000000);
			g.fill(wx - 3, wy - 3, wx + 3, wy + 3, w.color);
			if (scale >= 0.5) g.text(font, w.name, wx - font.width(w.name) / 2, wy - 14, 0xFFFFFFFF, true);
			if (Ui.inside(mx, my, wx - 5, wy - 5, 11, 11)) hovered = w;
			final Waypoints.Waypoint target = w;
			hits.add(new Hit(wx - 5, wy - 5, 11, 11, () -> {
				selected = target;
				popupX = Math.min(width - 112, wx + 8);
				popupY = Math.min(height - 70, wy - 6);
			}));
		}

		// You.
		int ppx = screenX(minecraft.player.getX()), ppy = screenY(minecraft.player.getZ());
		g.pose().pushMatrix();
		g.pose().translate(ppx, ppy);
		g.pose().rotate((float) Math.toRadians(minecraft.player.getYRot() + 180));
		for (int row = 0; row < 9; row++) g.fill(-row / 2 - 1, row - 5, row / 2 + 2, row - 4, 0xE0000000);
		for (int row = 0; row < 8; row++) g.fill(-row / 2, row - 4, row / 2 + 1, row - 3, 0xFFFFFFFF);
		g.pose().popMatrix();

		// Top bar: title and dimension; bottom bar: cursor coordinates and help.
		Theme.rounded(g, 6, 6, font.width(title()) + 16, 16, 2, 0xD00E0E18);
		g.text(font, title(), 14, 10, Theme.TEXT, false);
		String coords = (int) Math.floor(worldX(mx)) + ", " + (int) Math.floor(worldZ(my));
		String help = "Drag move · Scroll zoom · Right-click: waypoint · Space: center · M/Esc: close";
		Theme.rounded(g, 6, height - 22, font.width(coords) + 16, 16, 2, 0xD00E0E18);
		g.text(font, coords, 14, height - 18, Theme.TEXT, false);
		if (font.width(help) + 40 + font.width(coords) >= width) help = "Right-click: waypoint · Space: center";
		if (font.width(help) + 40 + font.width(coords) < width) {
			int hw = font.width(help) + 16;
			Theme.rounded(g, width - hw - 6, height - 22, hw, 16, 2, 0xD00E0E18);
			g.text(font, help, width - hw + 2, height - 18, Theme.TEXT_DIM, false);
		}
		String zoomText = scale >= 1 ? Math.round(scale) + ":1" : "1:" + Math.round(1 / scale);
		g.text(font, zoomText, width - font.width(zoomText) - 10, 10, Theme.TEXT_FAINT, true);

		if (hovered != null && selected == null) {
			int dist = (int) Math.round(Waypoints.distance(minecraft, hovered));
			tooltip(g, hovered.name + "  " + hovered.x + ", " + hovered.y + ", " + hovered.z + "  (" + dist + " m)", mx, my);
		}
		if (selected != null) drawPopup(g, mx, my);
	}

	private String title() {
		String dim = minecraft.level == null ? "" : minecraft.level.dimension().identifier().getPath().replace('_', ' ');
		return "World Map · " + (dim.isEmpty() ? "" : Character.toUpperCase(dim.charAt(0)) + dim.substring(1));
	}

	private void tooltip(GuiGraphicsExtractor g, String text, int mx, int my) {
		int w = font.width(text) + 10;
		int x = Math.min(width - w - 2, mx + 10), y = Math.max(2, my - 16);
		Theme.rounded(g, x, y, w, 14, 2, 0xF00E0E18);
		g.text(font, text, x + 5, y + 3, Theme.TEXT, false);
	}

	/** Options for the clicked waypoint. */
	private void drawPopup(GuiGraphicsExtractor g, int mx, int my) {
		Waypoints.Waypoint w = selected;
		int x = popupX, y = popupY, pw = 110;
		Theme.rounded(g, x, y, pw, 66, 3, 0xF00E0E18);
		g.fill(x + 6, y + 6, x + 12, y + 12, w.color);
		g.text(font, Ui.ellipsize(font, w.name, pw - 22), x + 16, y + 5, Theme.TEXT, false);
		g.text(font, w.x + ", " + w.y + ", " + w.z, x + 6, y + 17, Theme.TEXT_FAINT, false);
		popupButton(g, mx, my, x + 6, y + 30, pw - 12, SocialClient.party != null ? "Share with party" : "Share (join a party)", () -> {
			if (SocialClient.party == null) {
				Notifications.toast("No party", "Join or start a party to share waypoints.", 0xFFFACC15);
				return;
			}
			SocialClient.send("party_waypoint", "name", w.name, "x", w.x, "y", w.y, "z", w.z,
				"server", String.valueOf(Profiles.currentKey(minecraft)), "dimension", w.dimension);
			Notifications.toast("Waypoint shared", w.name + " sent to your party.", 0xFF4ADE80);
			selected = null;
		});
		popupButton(g, mx, my, x + 6, y + 47, pw - 12, "Delete", () -> {
			Waypoints.remove(minecraft, w.name);
			selected = null;
		});
	}

	private void popupButton(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String label, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, 14);
		Theme.rounded(g, x, y, w, 14, 2, hover ? 0x33FFFFFF : 0x1AFFFFFF);
		g.centeredText(font, label, x + w / 2, y + 3, hover ? Theme.TEXT : Theme.TEXT_DIM);
		hits.add(new Hit(x, y, w, 14, action));
	}

	// ---------- input ----------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			for (int i = hits.size() - 1; i >= 0; i--) {
				Hit h = hits.get(i);
				if (Ui.inside(event.x(), event.y(), h.x(), h.y(), h.w(), h.h())) {
					h.action().run();
					Ui.click();
					return true;
				}
			}
			selected = null;
			dragging = true;
			dragStartX = event.x();
			dragStartY = event.y();
			dragCenterX = centerX;
			dragCenterZ = centerZ;
			return true;
		}
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && minecraft.level != null) {
			int x = (int) Math.floor(worldX(event.x())), z = (int) Math.floor(worldZ(event.y()));
			int y = minecraft.level.hasChunk(x >> 4, z >> 4)
				? minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : minecraft.player.getBlockY();
			Waypoints.Waypoint w = Waypoints.add(minecraft, null, x, y, z);
			Notifications.toast("Waypoint added", w.name + " at " + x + ", " + y + ", " + z, 0xFF4ADE80);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!dragging) return super.mouseDragged(event, dx, dy);
		centerX = dragCenterX - (event.x() - dragStartX) / scale;
		centerZ = dragCenterZ - (event.y() - dragStartY) / scale;
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY == 0) return false;
		// Zoom around the cursor, so the spot under it stays put.
		double wx = worldX(mouseX), wz = worldZ(mouseY);
		scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale * (scrollY > 0 ? 2 : 0.5)));
		centerX = wx - (mouseX - width / 2.0) / scale;
		centerZ = wz - (mouseY - height / 2.0) / scale;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_SPACE && minecraft.player != null) {
			centerX = minecraft.player.getX();
			centerZ = minecraft.player.getZ();
			return true;
		}
		if (net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.isActiveAndMatches(com.stellarclient.StellarClient.OPEN_MAP, event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** For tests: the map's center and zoom. */
	public String describe() {
		return String.format(Locale.ROOT, "%.1f %.1f %.3f", centerX, centerZ, scale);
	}
}
