package com.stellarclient.map;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.Profiles;
import com.stellarclient.data.ServerRules;
import com.stellarclient.hud.Theme;
import com.stellarclient.social.Notifications;
import com.stellarclient.social.SocialClient;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.Overlay;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.FilterTabs;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.SettingRow;
import com.stellarclient.ui.widgets.TextField;
import com.stellarclient.ui.widgets.Toggle;
import com.stellarclient.waypoints.WaypointEditorScreen;
import com.stellarclient.waypoints.WaypointIcon;
import com.stellarclient.waypoints.Waypoints;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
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
 * Tabs switch dimension; F follows you, G shows a grid, S slime chunks, L opens the waypoint list (closed
 * unless you open it; it stays how you left it).
 *
 * The map fills the screen and the controls stay out of its way: a slim see-through strip of buttons, what is
 * under the cursor in one line that fades when the mouse rests, and waypoint names only where they fit.
 * Zoom moves in whole steps of screen pixels per block (and of blocks per pixel when zoomed out), gliding
 * between them, so the terrain is pixel-sharp at every step.
 */
public class WorldMapScreen extends UiScreen {
	/** The zoom steps, in real screen pixels per block. Each one draws the map's pictures pixel for pixel. */
	private static final double[] STEPS = {1 / 8.0, 1 / 4.0, 1 / 2.0, 1, 2, 3, 4, 6, 8, 12, 16};
	private static final String OVERWORLD = "minecraft:overworld", NETHER = "minecraft:the_nether", END = "minecraft:the_end";
	private static final float PANEL_W = 150;
	private static final float BAR = 22;
	private static final float M = 6;

	private double centerX, centerZ;
	/** GUI pixels per block; it opens at one real screen pixel per block. */
	private double scale = 1;
	/** The zoom step being glided to, and the point (screen and world) that stays put while gliding. */
	private int step = 3;
	private double anchorSx, anchorSy, anchorWx, anchorWz;
	private boolean zooming;
	private long lastFrameNs, zoomShownAt, mouseMovedAt;
	private float lastMx = -1, lastMy = -1;
	private boolean dragging;
	/** Shift+drag marks an area: the block where it started and where the pointer is now (null when not marking). */
	private int[] markFrom, markTo;
	private double dragStartX, dragStartY, dragCenterX, dragCenterZ;
	/** The dimension shown (you can look at the Nether from the Overworld). */
	private String dimension;
	private boolean follow, grid, panel;

	private Waypoints.Waypoint selected;
	private WaypointPopup popup;

	/** Slime chunks overlay (Overworld only). */
	private static boolean slime;

	// Chrome.
	private final TitleChip titleChip = root.tree.add(new TitleChip());
	private FilterTabs dimTabs;
	private List<String> dimIds = List.of();
	private final Map<String, String> dimByName = new LinkedHashMap<>();
	private final Strip toolbar = root.tree.add(new Strip());
	private final IconButton followButton = root.tree.add(new IconButton("target", () -> follow = !follow).style(IconButton.Style.GHOST)
		.selected(() -> follow).tooltip("Follow you (F)"));
	private final IconButton gridButton = root.tree.add(new IconButton(Icons.GRID, () -> grid = !grid).style(IconButton.Style.GHOST)
		.selected(() -> grid).tooltip("Chunk grid (G)"));
	private final IconButton slimeButton = root.tree.add(new IconButton("drop", this::toggleSlime).style(IconButton.Style.GHOST)
		.selected(() -> slime).tooltip("Slime chunks (S)"));
	private final Button seedButton = root.tree.add(Button.ghost("Seed", this::openSeedPrompt));
	private final IconButton listButton = root.tree.add(new IconButton("map-pin", this::togglePanel).style(IconButton.Style.GHOST)
		.selected(() -> panel).tooltip("Waypoint list (L)"));
	private final IconButton helpButton = root.tree.add(new IconButton(Icons.INFO, () -> { }).style(IconButton.Style.GHOST)
		.tooltip("Drag: move  ·  Scroll: zoom  ·  Right-click: waypoint  ·  Shift+drag: area  ·  Space: you"));
	private final IconButton close = root.tree.add(new IconButton(Icons.CLOSE, this::onClose).style(IconButton.Style.CLOSE).tooltip("Close (Esc)"));

	private final Panel side = root.tree.add(new Panel(Panel.Style.GLASS));

	{
		// The map under these isn't blurred, so it would show through the usual translucent panel.
		side.opaque = true;
	}
	private final SideHeader sideHeader = root.tree.add(new SideHeader());
	private final Button addHere = root.tree.add(Button.primary("Here", this::addHere).icon("map-pin-area"));
	private final ScrollPanel sideList = root.tree.add(new ScrollPanel());
	private final List<WaypointRow> rows = new ArrayList<>();
	private List<Waypoints.Waypoint> rowOrder = List.of();

	private final InfoBar info = root.tree.add(new InfoBar());
	private final HelpChip help = root.tree.add(new HelpChip());

	public WorldMapScreen() {
		super(Component.literal("World Map"));
		worldDim = 0;
		seedButton.tooltip("This server's world seed");
		addHere.tooltip("Add a waypoint where you stand");
		sideList.bottomPad = 2;
		scale = 1.0 / guiScale();
		MinimapModule mm = MinimapModule.instance();
		panel = mm != null && mm.worldMapPanel.get();
	}

	/** Opens or closes the waypoint list, and remembers it for next time. */
	private void togglePanel() {
		panel = !panel;
		MinimapModule mm = MinimapModule.instance();
		if (mm != null) mm.worldMapPanel.set(panel);
	}

	/** Real screen pixels per GUI pixel. */
	private double guiScale() {
		return Math.max(1, net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale());
	}

	@Override
	protected void onOpened() {
		if (minecraft.player != null && dimension == null) {
			dimension = Waypoints.dimension(minecraft);
			centerX = minecraft.player.getX();
			centerZ = minecraft.player.getZ();
		}
		syncDimensions();
		syncRows();
	}

	private boolean here() {
		return minecraft.level != null && dimension != null && Waypoints.dimension(minecraft).equals(dimension);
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

	// ---------- layout ----------

	@Override
	protected void layout(int w, int h) {
		titleChip.bounds(M, M, titleChip.prefWidth(), BAR);
		if (dimTabs != null) dimTabs.bounds(titleChip.right() + 6, M + (BAR - Tokens.H_CONTROL) / 2f, dimTabs.prefWidth(), Tokens.H_CONTROL);
		layoutToolbar();

		float top = M + BAR + 6;
		side.bounds(w - M - PANEL_W, top, PANEL_W, h - top - M - BAR - 6);
		float aw = addHere.prefWidth();
		addHere.bounds(side.right() - 8 - aw, side.y + 7, aw, Tokens.H_SMALL);
		sideHeader.bounds(side.x + 10, side.y + 7, addHere.x - side.x - 16, Tokens.H_SMALL);
		sideList.bounds(side.x + 4, side.y + 28, side.w - 8, side.h - 32);
		sideList.edgeFade = Tokens.PANEL;
		layoutRows();
		info.bounds(M, h - M - BAR, w - M * 2, BAR);
		help.bounds(M, h - M - BAR, w - M * 2, BAR);
	}

	/** The icon buttons in the top-right strip (the Seed button only shows while it applies). */
	private void layoutToolbar() {
		boolean overworld = OVERWORLD.equals(dimension);
		followButton.visible = here();
		slimeButton.visible = overworld;
		seedButton.visible = overworld && slime && minecraft != null && !SlimeChunks.automatic(minecraft) && SlimeChunks.seed(minecraft) != null;
		List<Node> items = new ArrayList<>();
		if (seedButton.visible) items.add(seedButton);
		if (followButton.visible) items.add(followButton);
		items.add(gridButton);
		if (slimeButton.visible) items.add(slimeButton);
		items.add(listButton);
		items.add(helpButton);
		float s = Tokens.H_CONTROL;
		float right = width - M;
		close.bounds(right - BAR, M, BAR, BAR);
		float x = close.x - 6;
		float stripW = 4;
		for (Node n : items) stripW += (n == seedButton ? seedButton.prefWidth() : s) + 2;
		stripW += 2;
		toolbar.bounds(x - stripW, M, stripW, BAR);
		float bx = toolbar.x + 3;
		for (Node n : items) {
			float nw = n == seedButton ? seedButton.prefWidth() : s;
			n.bounds(bx, M + 2, nw, s);
			bx += nw + 2;
		}
	}

	// ---------- per-tick sync of the parts that follow the world ----------

	@Override
	public void tick() {
		MapStore shown = dimension == null || minecraft == null ? null : MapStore.viewing(minecraft, dimension);
		if (shown != null) shown.tick();
		syncDimensions();
		syncRows();
		if (minecraft != null) layoutToolbar();
	}

	/** Tabs for the dimensions you've explored (and the one you're in). */
	private void syncDimensions() {
		if (minecraft == null) return;
		String current = minecraft.level == null ? OVERWORLD : Waypoints.dimension(minecraft);
		List<String> ids = new ArrayList<>();
		for (String dim : new String[] {OVERWORLD, NETHER, END}) {
			if (dim.equals(current) || MapStore.explored(minecraft, dim)) ids.add(dim);
		}
		if (!ids.contains(current)) ids.add(current);
		if (ids.equals(dimIds)) return;
		dimIds = ids;
		if (dimTabs != null) root.tree.remove(dimTabs);
		dimByName.clear();
		List<String> names = new ArrayList<>();
		for (String id : ids) {
			dimByName.put(dimensionName(id), id);
			names.add(dimensionName(id));
		}
		dimTabs = root.tree.add(new FilterTabs(names, () -> dimension == null ? "" : dimensionName(dimension), n -> showDimension(dimByName.get(n))));
		dimTabs.icon("Overworld", "globe-hemisphere-west");
		dimTabs.icon("Nether", "fire");
		dimTabs.icon("End", "moon-stars");
		dimTabs.bounds(titleChip.right() + 6, M + (BAR - Tokens.H_CONTROL) / 2f, dimTabs.prefWidth(), Tokens.H_CONTROL);
	}

	/** The waypoint list, nearest first; rebuilt when the set or the order changes. */
	private void syncRows() {
		if (minecraft == null || dimension == null) return;
		List<Waypoints.Waypoint> list = new ArrayList<>(Waypoints.inDimension(minecraft, dimension));
		if (here()) list.sort(Comparator.comparingDouble(w -> Waypoints.distance(minecraft, w)));
		if (list.equals(rowOrder)) return;
		boolean first = rowOrder.isEmpty() && rows.isEmpty();
		rowOrder = list;
		for (WaypointRow r : rows) sideList.remove(r);
		rows.clear();
		for (int i = 0; i < list.size(); i++) {
			WaypointRow r = sideList.add(new WaypointRow(list.get(i)));
			if (first) r.enter(Math.min(i * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS));
			rows.add(r);
		}
		layoutRows();
	}

	private void layoutRows() {
		float y = sideList.y;
		for (WaypointRow r : rows) {
			r.bounds(sideList.x + 2, y, sideList.w - 8, 22);
			y += 23;
		}
		sideList.fitContent();
	}

	// ---------- drawing ----------

	/** The map itself is the background: no blur, the map covers the whole screen. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		clock.tick();
		Paint.rect(g, 0, 0, width, height, 0xFF07070C);
		MapStore store = dimension == null ? null : MapStore.viewing(minecraft, dimension);
		if (store == null || minecraft.player == null) return;
		if (follow && here()) {
			centerX = minecraft.player.getX();
			centerZ = minecraft.player.getZ();
		}

		long perfStart = System.nanoTime();
		glide();
		MapStore.newFrame();
		double gs = guiScale(), ppb = scale * gs; // real screen pixels per block
		int level = 0;
		for (double p = ppb; p <= 0.5 && level < MapStore.LEVELS - 1; p *= 2) level++;
		// Pixel for pixel when resting on a zoom step; smoothed while gliding between steps.
		boolean exact = !zooming;
		//? if >=1.21.11 {
		var sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(
			exact ? com.mojang.renderpearl.api.textures.FilterMode.NEAREST : com.mojang.renderpearl.api.textures.FilterMode.LINEAR);
		//?}
		int tint = MinimapModule.nightTint(minecraft);
		int minRx = Math.floorDiv((int) Math.floor(worldX(0)), MapStore.REGION);
		int maxRx = Math.floorDiv((int) Math.floor(worldX(width)), MapStore.REGION);
		int minRz = Math.floorDiv((int) Math.floor(worldZ(0)), MapStore.REGION);
		int maxRz = Math.floorDiv((int) Math.floor(worldZ(height)), MapStore.REGION);
		// Drawn in real screen pixels, so region edges and blocks land on whole pixels at any GUI scale.
		g.pose().pushMatrix();
		g.pose().scale((float) (1 / gs), (float) (1 / gs));
		long ox = Math.round(width * gs / 2.0 - centerX * ppb), oy = Math.round(height * gs / 2.0 - centerZ * ppb);
		for (int rx = minRx; rx <= maxRx; rx++) {
			for (int rz = minRz; rz <= maxRz; rz++) {
				MapStore.Region r = store.want(rx, rz, level);
				if (r == null) continue;
				int have = MapStore.bestLevel(r, level);
				var view = have < 0 ? null : store.view(r, have);
				if (view == null) continue;
				//? if >1.21.5 <1.21.11
				/*view.texture().setTextureFilter(exact ? com.mojang.renderpearl.api.textures.FilterMode.NEAREST : com.mojang.renderpearl.api.textures.FilterMode.LINEAR, false); // no samplers before 1.21.11*/
				int x0 = (int) (ox + Math.round(rx * MapStore.REGION * ppb)), x1 = (int) (ox + Math.round((rx + 1) * MapStore.REGION * ppb));
				int y0 = (int) (oy + Math.round(rz * MapStore.REGION * ppb)), y1 = (int) (oy + Math.round((rz + 1) * MapStore.REGION * ppb));
				//? if =1.21.2 {
				/*// Always pixel for pixel (no smoothing while gliding): 1.21.2 textures have one filter.
				g.blit(RenderPipelines.GUI_TEXTURED, view.id, x0, y0, 0f, 0f, x1 - x0, y1 - y0, x1 - x0, y1 - y0, tint);
				*///?} elif <1.21.2 {
				/*view.texture().setFilter(!exact, false);
				g.blitF(view.id(), x0, y0, x1, y1, 0, 1, 0, 1, tint);
				*///?} else if >=1.21.6 || =1.21.4 {
				//? if !=1.21.4 {
				g.guiRenderState.addGuiElement(new net.minecraft.client.renderer.state.gui.BlitRenderState(RenderPipelines.GUI_TEXTURED,
					net.minecraft.client.gui.render.TextureSetup.singleTexture(/*? if >=1.21.11 {*/view, sampler/*?} else {*//*view*//*?}*/), new org.joml.Matrix3x2f(g.pose()),
					x0, y0, x1, y1, 0, 1, 0, 1, tint, g.scissorStack.peek()));
				//?} else {
				/*com.stellarclient.compat.GuiDraw.image(g, view, x0, y0, x1 - x0, y1 - y0, 0, 0, 1, 1, tint);
				*///?}
				//?} else {
				/*// 1.21.5: the region texture by id, stretched over the box; the filter is the texture's own setting.
				minecraft.getTextureManager().getTexture(view).setFilter(!exact, false);
				g.blit(net.minecraft.client.renderer.RenderType::guiTextured, view, x0, y0, 0, 0, x1 - x0, y1 - y0, 1, 1, 1, 1, tint);
				*///?}
			}
		}
		g.pose().popMatrix();
		store.pump();
		MapPerf.WORLDMAP_FRAME.add(System.nanoTime() - perfStart);
		if (slime) drawSlime(g);
		if (grid) drawGrid(g);
	}

	/** Moves the zoom towards its step, keeping the anchored spot still. Frame time, so it is smooth at any frame rate. */
	private void glide() {
		long now = System.nanoTime();
		double dt = lastFrameNs == 0 ? 0 : Math.min(0.1, (now - lastFrameNs) / 1e9);
		lastFrameNs = now;
		if (!zooming) return;
		double target = STEPS[step] / guiScale();
		double k = Tokens.motion() ? 1 - Math.exp(-dt * 22) : 1;
		scale = Math.exp(Math.log(scale) + (Math.log(target) - Math.log(scale)) * k);
		if (Math.abs(scale / target - 1) < 0.004) {
			scale = target;
			zooming = false;
		}
		if (follow && here()) return;
		centerX = anchorWx - (anchorSx - width / 2.0) / scale;
		centerZ = anchorWz - (anchorSy - height / 2.0) / scale;
		if (!zooming) {
			// Rest on a whole screen pixel.
			double ppb = scale * guiScale();
			centerX = Math.round(centerX * ppb) / ppb;
			centerZ = Math.round(centerZ * ppb) / ppb;
		}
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
				Paint.rect(g, x0, y0, x1 - x0, y1 - y0, Theme.withAlpha(Tokens.SUCCESS, 0x55));
				if (edges) Paint.outline(g, x0, y0, x1 - x0, y1 - y0, 0, 1, Theme.withAlpha(Tokens.SUCCESS, 0xB0));
			}
		}
	}

	/** Chunk lines when zoomed in, region lines (512 blocks) when zoomed out. */
	private void drawGrid(GuiGraphicsExtractor g) {
		int step = scale >= 1 ? 16 : MapStore.REGION;
		int color = scale >= 1 ? 0x22FFFFFF : 0x40FFFFFF;
		for (int x = Math.floorDiv((int) worldX(0), step) * step; x <= worldX(width); x += step) {
			g.fill(screenX(x), 0, screenX(x) + 1, height, color);
		}
		for (int z = Math.floorDiv((int) worldZ(0), step) * step; z <= worldZ(height); z += step) {
			g.fill(0, screenY(z), width, screenY(z) + 1, color);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		side.visible = sideHeader.visible = sideList.visible = panel;
		addHere.visible = panel && here();
		if (minecraft.player == null || dimension == null) {
			Text.drawCentered(g, TextRole.BODY, "Join a world to see its map.", width / 2f, height / 2f, Tokens.TEXT_LABEL);
			super.extractRenderState(g, mx, my, partialTick);
			return;
		}
		boolean busy = root.hasOverlay();
		boolean overChrome = overChrome(mx, my);
		String hoverText = null;

		// Marked areas first, under the markers: their blocks tinted in the waypoint's colour, with an edge.
		for (Waypoints.Waypoint w : Waypoints.inDimension(minecraft, dimension)) {
			if (w.hidden || !Waypoints.isArea(w)) continue;
			int x0 = screenX(w.x), x1 = Math.max(x0 + 1, screenX(w.x + Waypoints.width(w)));
			int y0 = screenY(w.z), y1 = Math.max(y0 + 1, screenY(w.z + Waypoints.length(w)));
			Paint.rect(g, x0, y0, x1 - x0, y1 - y0, Theme.withAlpha(w.color, 0x80));
			Paint.outline(g, x0, y0, x1 - x0, y1 - y0, 0, 1, Theme.withAlpha(w.color, 0xF0));
		}
		// The area being marked with Shift+drag, with its size.
		if (markFrom != null) {
			int ax = Math.min(markFrom[0], markTo[0]), az = Math.min(markFrom[1], markTo[1]);
			int aw = Math.abs(markTo[0] - markFrom[0]) + 1, al = Math.abs(markTo[1] - markFrom[1]) + 1;
			int x0 = screenX(ax), x1 = Math.max(x0 + 1, screenX(ax + aw)), y0 = screenY(az), y1 = Math.max(y0 + 1, screenY(az + al));
			Paint.rect(g, x0, y0, x1 - x0, y1 - y0, 0x60FACC15);
			Paint.outline(g, x0, y0, x1 - x0, y1 - y0, 0, 1, 0xFFFACC15);
			String size = aw + " × " + al;
			float sw = Text.width(TextRole.CAPTION, size) + 8;
			Paint.rect(g, x1 + 3, y1 + 2, sw, 11, Tokens.R_CONTROL, Tokens.TOOLTIP);
			Text.drawCentered(g, TextRole.CAPTION, size, x1 + 3 + sw / 2f, y1 + 7.5f, 0xFFFACC15);
		}

		// Other players (where the server allows it), then waypoints, then you.
		if (here() && ServerRules.allows("minimap_radar") && com.stellarclient.map.MinimapModule.showsPlayers()) {
			for (Player p : minecraft.level.players()) {
				if (p == minecraft.player || !(p instanceof AbstractClientPlayer cp)) continue;
				int px = screenX(p.getX()), py = screenY(p.getZ());
				Paint.rect(g, px - 6, py - 6, 12, 12, 2, 0xE0000000);
				PlayerFaceExtractor.extractRenderState(g, cp.getSkin(), px - 5, py - 5, 10);
				if (Math.abs(mx - px) <= 6 && Math.abs(my - py) <= 6) hoverText = p.getName().getString();
			}
		}
		hoverText = drawWaypoints(g, mx, my, hoverText);
		if (here()) {
			int ppx = screenX(minecraft.player.getX()), ppy = screenY(minecraft.player.getZ());
			g.pose().pushMatrix();
			g.pose().translate(ppx, ppy);
			g.pose().rotate((float) Math.toRadians(minecraft.player.getYRot() + 180));
			g.pose().scale(1.25f, 1.25f);
			MinimapModule.arrow(g, 0xFFFFFFFF, 0xF0101014);
			g.pose().popMatrix();
		}

		super.extractRenderState(g, mx, my, partialTick); // the chrome, popups and tooltips
		if (hoverText != null && !busy && !overChrome && !dragging && markFrom == null) {
			g.nextStratum();
			float tw = Text.width(TextRole.SMALL, hoverText) + 12;
			float tx = Math.min(width - tw - 4, mx + 10), ty = Math.max(4, my - 18);
			Paint.rect(g, tx, ty, tw, 14, Tokens.R_CONTROL, Tokens.TOOLTIP);
			Paint.outline(g, tx, ty, tw, 14, Tokens.R_CONTROL, 1, Tokens.HAIRLINE);
			Text.drawMid(g, TextRole.SMALL, hoverText, tx + 6, ty + 7, Tokens.TEXT_BODY);
		}
	}

	/**
	 * Waypoint markers. Ones that would sit on top of each other become one marker with a count; names are drawn
	 * only where they don't run into another name (nearest the middle of the screen first), unless the setting
	 * says always or only on hover. Returns the hover text.
	 */
	private String drawWaypoints(GuiGraphicsExtractor g, int mx, int my, String hoverText) {
		MinimapModule mm = MinimapModule.instance();
		String mode = mm == null ? "Auto" : mm.worldMapNames.get();
		List<Waypoints.Waypoint> list = new ArrayList<>();
		for (Waypoints.Waypoint w : Waypoints.inDimension(minecraft, dimension)) if (!w.hidden) list.add(w);
		double midX = worldX(width / 2.0), midZ = worldZ(height / 2.0);
		list.sort(Comparator.comparingDouble(w -> w == selected ? -1 : Math.hypot(Waypoints.centerX(w) - midX, Waypoints.centerZ(w) - midZ)));
		List<int[]> placed = new ArrayList<>();   // x, y, extra count
		List<Waypoints.Waypoint> shown = new ArrayList<>();
		for (Waypoints.Waypoint w : list) {
			int wx = screenX(Waypoints.centerX(w)), wy = screenY(Waypoints.centerZ(w));
			if (wx < -20 || wy < -20 || wx > width + 20 || wy > height + 20) continue;
			int[] over = null;
			for (int[] p : placed) if (Math.abs(p[0] - wx) <= 9 && Math.abs(p[1] - wy) <= 9) over = p;
			if (Math.abs(mx - wx - 0.5f) <= 5.5f && Math.abs(my - wy - 0.5f) <= 5.5f) {
				String dist = here() ? "  ·  " + Math.round(Waypoints.distance(minecraft, w)) + " m" : "";
				String line = w.name + "  " + w.x + ", " + w.y + ", " + w.z + dist;
				hoverText = hoverText == null || over == null ? line : hoverText + "   |   " + w.name;
			}
			if (over != null && w != selected) {
				over[2]++;
				continue;
			}
			placed.add(new int[] {wx, wy, 0});
			shown.add(w);
		}
		// Names first (under the markers), each only if its box is free.
		List<float[]> boxes = new ArrayList<>();
		int names = 0;
		for (int i = 0; i < shown.size() && !mode.equals("On hover"); i++) {
			Waypoints.Waypoint w = shown.get(i);
			int wx = placed.get(i)[0], wy = placed.get(i)[1];
			float nw = Text.width(TextRole.CAPTION, w.name);
			float lx = wx - nw / 2f - 4, ly = wy - 19;
			if (mode.equals("Auto") && w != selected) {
				if (names >= 12) continue;
				boolean clash = false;
				for (float[] b : boxes) if (lx < b[0] + b[2] + 2 && lx + nw + 8 + 2 > b[0] && ly < b[1] + 13 && ly + 13 > b[1]) clash = true;
				for (int[] p : placed) if (p != placed.get(i) && p[0] > lx - 6 && p[0] < lx + nw + 14 && p[1] > ly - 6 && p[1] < ly + 17) clash = true;
				if (clash) continue;
			}
			names++;
			boxes.add(new float[] {lx, ly, nw + 8});
			Paint.rect(g, lx, ly, nw + 8, 11, 2, 0xB00B0D10);
			Paint.rect(g, lx + 2, ly + 10, nw + 4, 1, Theme.withAlpha(w.color, 0xD0));
			Text.drawCentered(g, TextRole.CAPTION, w.name, wx, ly + 5.5f, Tokens.TEXT);
		}
		for (int i = shown.size() - 1; i >= 0; i--) {
			Waypoints.Waypoint w = shown.get(i);
			int wx = placed.get(i)[0], wy = placed.get(i)[1], more = placed.get(i)[2];
			if (w == selected) Paint.ring(g, wx + 0.5f, wy + 0.5f, 8, 1.2f, Tokens.TEXT);
			g.pose().pushMatrix();
			g.pose().translate(wx, wy);
			WaypointIcon.draw(g, font, w, 4, 0xFF);
			g.pose().popMatrix();
			if (more > 0) {
				String count = "+" + more;
				float cw = Text.width(TextRole.CAPTION, count) + 6;
				Paint.pill(g, wx + 4, wy + 2, cw, 9, 0xF0111418);
				Text.drawCentered(g, TextRole.CAPTION, count, wx + 4 + cw / 2f, wy + 6.5f, Tokens.TEXT);
			}
		}
		return hoverText;
	}

	private static String trim(double v) {
		return Math.abs(v - Math.round(v)) < 0.05 ? String.valueOf(Math.round(v)) : String.format(Locale.ROOT, "%.1f", v);
	}

	private String zoomText() {
		double px = STEPS[step]; // screen pixels per block: 1:1 is one pixel for each block
		return px >= 1 ? trim(px) + ":1" : "1:" + trim(1 / px);
	}

	// ---------- the waypoint popup ----------

	private void select(Waypoints.Waypoint w, int wx, int wy) {
		if (popup != null) popup.close();
		selected = w;
		popup = root.open(new WaypointPopup(w, wx, wy));
	}

	private void closePopup() {
		if (popup != null) popup.close();
	}

	private void openEditor(Waypoints.Waypoint target, int x, int y, int z, String dim) {
		closePopup();
		Sfx.transition();
		minecraft.gui.setScreen(target != null ? new WaypointEditorScreen(this, target) : new WaypointEditorScreen(this, x, y, z, dim));
	}

	private void addHere() {
		if (minecraft.player == null) return;
		openEditor(null, minecraft.player.getBlockX(), minecraft.player.getBlockY(), minecraft.player.getBlockZ(), Waypoints.dimension(minecraft));
	}

	private void share(Waypoints.Waypoint w) {
		if (SocialClient.party == null) {
			Notifications.toast("No party", "Join or start a party to share waypoints.", Tokens.WARNING);
			return;
		}
		SocialClient.send("party_waypoint", "name", w.name, "x", w.x, "y", w.y, "z", w.z,
			"server", String.valueOf(Profiles.currentKey(minecraft)), "dimension", w.dimension);
		Notifications.toast("Waypoint shared", w.name + " sent to your party.", Tokens.SUCCESS);
		closePopup();
	}

	private void confirmDelete(Waypoints.Waypoint w) {
		closePopup();
		Modal.confirmDanger(root, "Delete waypoint?", "\"" + w.name + "\" is removed from this world's waypoints. You can't undo this.", "Delete", () -> {
			Waypoints.remove(minecraft, w);
			syncRows();
		});
	}

	/** The clicked waypoint: its details, its switches and what you can do with it. */
	private final class WaypointPopup extends Overlay {
		private static final float W = 168;
		private final Waypoints.Waypoint wp;
		private final int anchorX, anchorY;
		private final SettingRow show, beam, marker;
		private final Button edit, shareButton, delete;

		WaypointPopup(Waypoints.Waypoint wp, int anchorX, int anchorY) {
			this.wp = wp;
			this.anchorX = anchorX;
			this.anchorY = anchorY;
			show = add(new SettingRow("Show on maps", new Toggle(() -> !wp.hidden, v -> {
				wp.hidden = !v;
				Waypoints.changed();
			})));
			beam = add(new SettingRow("Beacon beam", new Toggle(() -> !wp.noBeam, v -> {
				wp.noBeam = !v;
				Waypoints.changed();
			})));
			marker = add(new SettingRow("Name marker", new Toggle(() -> !wp.noMarker, v -> {
				wp.noMarker = !v;
				Waypoints.changed();
			})));
			edit = add(Button.secondary("Edit", () -> openEditor(wp, 0, 0, 0, null)).icon("wrench"));
			shareButton = add(Button.ghost("Share", () -> share(wp)).icon("broadcast"));
			shareButton.tooltip(SocialClient.party != null ? "Send it to your party" : "Join a party to share");
			delete = add(Button.danger("Delete", () -> confirmDelete(wp)));
			onClose(() -> {
				if (selected == wp) selected = null;
				if (popup == this) popup = null;
			});
		}

		private float height() {
			return 10 + 24 + 14 + 3 * Tokens.ROW + 8 + Tokens.H_CONTROL + 10;
		}

		@Override
		public void relayout(int screenW, int screenH) {
			float h = height();
			float px = anchorX + 14;
			if (px + W > screenW - M) px = anchorX - 14 - W;
			px = Math.max(M, Math.min(px, screenW - M - W));
			float py = Math.max(M + BAR + 6, Math.min(anchorY - 16, screenH - M - h));
			bounds(Math.round(px), Math.round(py), W, h);
		}

		@Override
		protected void layout() {
			float px = x + 10, pw = w - 20;
			float ry = y + 10 + 24 + 14;
			for (SettingRow r : new SettingRow[] {show, beam, marker}) {
				r.bounds(px, ry, pw, Tokens.ROW);
				ry += Tokens.ROW;
			}
			float by = ry + 8;
			float ew = edit.prefWidth();
			edit.bounds(px, by, ew, Tokens.H_CONTROL);
			float sw = shareButton.prefWidth();
			shareButton.bounds(edit.right() + 4, by, sw, Tokens.H_CONTROL);
			float dw = delete.prefWidth();
			delete.bounds(px + pw - dw, by, dw, Tokens.H_CONTROL);
		}

		@Override
		protected void draw(Ctx c) {
			Paint.shadow(c.g, x, y, w, h, Tokens.R_PANEL, 14, 4, Tokens.SHADOW);
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, 0xFA111418);
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
			Paint.rect(c.g, x + 1, y + 1, w - 2, 2, 1, Theme.withAlpha(wp.color, 0xC0));
			// Icon, name and where it is.
			float ix = x + 10, iy = y + 10;
			Paint.rect(c.g, ix, iy, 22, 22, Tokens.R_CONTROL, Tokens.RAISED);
			c.g.pose().pushMatrix();
			c.g.pose().translate(Math.round(ix + 11), Math.round(iy + 11));
			WaypointIcon.draw(c.g, font, wp, 5, 0xFF);
			c.g.pose().popMatrix();
			float tx = ix + 28, tw = x + w - 10 - tx;
			Text.drawEllipsized(c.g, TextRole.STRONG, wp.name, tx, iy + 6, tw, Tokens.TEXT);
			String sub = dimensionName(wp.dimension) + (here() && wp.dimension.equals(Waypoints.dimension(minecraft))
				? "  ·  " + Math.round(Waypoints.distance(minecraft, wp)) + " m" : "");
			Text.drawEllipsized(c.g, TextRole.CAPTION, sub, tx, iy + 16, tw, Tokens.TEXT_MUTED);
			// Coordinates.
			float cy = y + 10 + 24 + 6;
			String coords = "X " + wp.x + "    Y " + wp.y + "    Z " + wp.z;
			Text.drawMid(c.g, TextRole.SMALL, coords, x + 10, cy, Tokens.TEXT_BODY);
			Paint.rect(c.g, x + 10, cy + 6, w - 20, 1, Tokens.HAIRLINE);
		}
	}

	// ---------- slime chunks and the seed dialog ----------

	private void toggleSlime() {
		if (!slime && !SlimeChunks.automatic(minecraft) && SlimeChunks.seed(minecraft) == null) {
			openSeedPrompt();
			return;
		}
		slime = !slime;
		layoutToolbar();
	}

	private void openSeedPrompt() {
		closePopup();
		Modal m = new Modal("Slime chunks", "Enter this server's world seed to see where slimes spawn.").width(230);
		TextField seedField = m.content(new TextField("e.g. -4172144997902289642").maxLength(64), Tokens.H_CONTROL);
		Long known = SlimeChunks.seed(minecraft);
		if (known != null) seedField.setValue(String.valueOf(known));
		Runnable save = () -> {
			Long seed = SlimeChunks.parse(seedField.value());
			if (seed == null && !seedField.value().isBlank()) {
				Sfx.error();
				return;
			}
			SlimeChunks.setSeed(minecraft, seed);
			slime = seed != null;
			layoutToolbar();
			m.close();
		};
		seedField.onEnter(save);
		m.button(Button.secondary("Cancel", m::close).back());
		if (known != null) {
			m.button(Button.ghost("Forget", () -> {
				SlimeChunks.setSeed(minecraft, null);
				slime = false;
				layoutToolbar();
				m.close();
			}));
		}
		m.button(Button.primary("Save", save));
		root.open(m);
		root.focus(seedField);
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
		if (dim == null || dim.equals(dimension)) return;
		// Keep looking at the same place: the Nether is 8 times smaller.
		double factor = dimension.equals(NETHER) && dim.equals(OVERWORLD) ? 8 : dimension.equals(OVERWORLD) && dim.equals(NETHER) ? 1 / 8.0 : 1;
		dimension = dim;
		closePopup();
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
		syncRows();
		layoutToolbar();
	}

	// ---------- input ----------

	/** True over a piece of chrome (panels, bars), where clicks and the wheel don't reach the map. */
	private boolean overChrome(double mx, double my) {
		float x = (float) mx, y = (float) my;
		if (titleChip.hit(x, y) || toolbar.hit(x, y) || close.hit(x, y)) return true;
		if (dimTabs != null && dimTabs.hit(x, y)) return true;
		if (panel && side.hit(x, y)) return true;
		return info.over(x, y) || help.over(x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		if (overChrome(event.x(), event.y()) || minecraft.player == null || dimension == null) return true;
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			for (Waypoints.Waypoint w : Waypoints.inDimension(minecraft, dimension)) {
				if (w.hidden) continue;
				int wx = screenX(Waypoints.centerX(w)), wy = screenY(Waypoints.centerZ(w));
				if (Math.abs(event.x() - wx - 0.5) <= 5.5 && Math.abs(event.y() - wy - 0.5) <= 5.5) {
					Sfx.click();
					select(w, wx, wy);
					return true;
				}
			}
			if (event.hasShiftDown() && minecraft.level != null) {
				int bx = (int) Math.floor(worldX(event.x())), bz = (int) Math.floor(worldZ(event.y()));
				markFrom = new int[] {bx, bz};
				markTo = new int[] {bx, bz};
				return true;
			}
			dragging = true;
			dragStartX = event.x();
			dragStartY = event.y();
			dragCenterX = centerX;
			dragCenterZ = centerZ;
			return true;
		}
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && minecraft.level != null) {
			int x = (int) Math.floor(worldX(event.x())), z = (int) Math.floor(worldZ(event.y()));
			int y = here() && minecraft.level.hasChunk(x >> 4, z >> 4)
				? minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : minecraft.player.getBlockY();
			openEditor(null, x, y, z, dimension);
			return true;
		}
		return false;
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
		if (Math.abs(event.x() - dragStartX) + Math.abs(event.y() - dragStartY) > 3) follow = false;
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (markFrom != null) {
			int x0 = Math.min(markFrom[0], markTo[0]), z0 = Math.min(markFrom[1], markTo[1]);
			int w = Math.abs(markTo[0] - markFrom[0]) + 1, l = Math.abs(markTo[1] - markFrom[1]) + 1;
			markFrom = markTo = null;
			if (minecraft.level == null || minecraft.player == null) return true;
			int y = here() && minecraft.level.hasChunk(x0 >> 4, z0 >> 4)
				? minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x0, z0) : minecraft.player.getBlockY();
			closePopup();
			selected = null;
			Sfx.transition();
			minecraft.gui.setScreen(new WaypointEditorScreen(this, x0, y, z0, dimension).area(w, l));
			return true;
		}
		if (dragging) {
			dragging = false;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
		if (scrollY == 0 || root.hasOverlay() && popup == null || overChrome(mouseX, mouseY)) return true;
		closePopup();
		// Zoom around the cursor, so the spot under it stays put (or around you while following).
		anchorSx = follow ? width / 2.0 : mouseX;
		anchorSy = follow ? height / 2.0 : mouseY;
		anchorWx = worldX(anchorSx);
		anchorWz = worldZ(anchorSy);
		if (!zooming) {
			// Start from the step nearest to where the map is now.
			double ppb = scale * guiScale();
			step = 0;
			for (int i = 1; i < STEPS.length; i++) if (Math.abs(Math.log(STEPS[i] / ppb)) < Math.abs(Math.log(STEPS[step] / ppb))) step = i;
		}
		step = Math.max(0, Math.min(STEPS.length - 1, step + (scrollY > 0 ? 1 : -1)));
		zooming = true;
		zoomShownAt = System.currentTimeMillis();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		boolean typing = root.focused() instanceof TextField;
		if (!root.hasOverlay() && !typing && minecraft.player != null) {
			if (event.key() == InputConstants.KEY_SPACE) {
				showDimension(Waypoints.dimension(minecraft));
				centerX = minecraft.player.getX();
				centerZ = minecraft.player.getZ();
				return true;
			}
			if (event.key() == InputConstants.KEY_F && here()) {
				follow = !follow;
				Sfx.toggle(follow);
				return true;
			}
			if (event.key() == InputConstants.KEY_L) {
				togglePanel();
				Sfx.toggle(panel);
				return true;
			}
			if (event.key() == InputConstants.KEY_G) {
				grid = !grid;
				Sfx.toggle(grid);
				return true;
			}
			if (event.key() == InputConstants.KEY_S && OVERWORLD.equals(dimension)) {
				toggleSlime();
				return true;
			}
			if (com.stellarclient.compat.Keys.matches(com.stellarclient.StellarClient.OPEN_MAP, event)) {
				onClose();
				return true;
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		MapStore.closeViewing();
		super.removed();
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

	/** For tests: open the seed dialog. */
	public void testSeedPrompt() {
		openSeedPrompt();
	}

	// ---------- chrome nodes ----------

	/** "WORLD MAP" with the map icon, top-left. */
	private static final class TitleChip extends Node {
		private static final String TEXT = "WORLD MAP";

		@Override
		public float prefWidth() {
			return 8 + Tokens.ICON_MD + 8;
		}

		@Override
		protected void draw(Ctx c) {
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, GLASS);
			Icons.draw(c.g, "map-trifold", Icons.Weight.FILL, x + 8, y + (h - Tokens.ICON_MD) / 2f, Tokens.ICON_MD, Tokens.accent());
		}
	}

	/** See-through dark, for the chrome that floats over the map. */
	private static final int GLASS = 0xC40D0F13;

	/** The slim strip behind the buttons, top-right. */
	private static final class Strip extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, GLASS);
		}
	}

	/** "WAYPOINTS" and the count above the list. */
	private final class SideHeader extends Node {
		@Override
		protected void draw(Ctx c) {
			float mid = y + h / 2f;
			Text.drawTracked(c.g, TextRole.CAPTION, "WAYPOINTS", x, mid, 0.6f, Tokens.TEXT_BODY);
			float cw = Text.widthTracked(TextRole.CAPTION, "WAYPOINTS", 0.6f);
			String n = Integer.toString(rows.size());
			float nw = Text.width(TextRole.CAPTION, n) + 8;
			Paint.pill(c.g, x + cw + 5, mid - 5, nw, 10, Tokens.RAISED);
			Text.drawCentered(c.g, TextRole.CAPTION, n, x + cw + 5 + nw / 2f, mid, Tokens.TEXT_MUTED);
			if (rows.isEmpty()) {
				float ty = sideList.y + 14;
				Text.drawCentered(c.g, TextRole.SMALL, "No waypoints here yet.", side.x + side.w / 2f, ty, Tokens.TEXT_LABEL);
				Text.drawCentered(c.g, TextRole.CAPTION, "Right-click the map to add one.", side.x + side.w / 2f, ty + 11, Tokens.TEXT_FAINT);
			}
		}
	}

	/** One waypoint in the side list: click to go there, the eye shows or hides it. */
	private final class WaypointRow extends Node {
		final Waypoints.Waypoint wp;
		private final IconButton eye;

		WaypointRow(Waypoints.Waypoint wp) {
			this.wp = wp;
			eye = add(new IconButton("eye", () -> {
				wp.hidden = !wp.hidden;
				Waypoints.changed();
			}).style(IconButton.Style.GHOST).toggleIcon("eye-slash", Tokens.TEXT_FAINT, () -> wp.hidden).tooltip("Show or hide"));
		}

		@Override
		protected void layout() {
			eye.bounds(x + w - 16, y + (h - 14) / 2f, 14, 14);
		}

		@Override
		public boolean interactive() {
			return true;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return button == 0;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (!inside) return;
			Sfx.click();
			centerX = Waypoints.centerX(wp);
			centerZ = Waypoints.centerZ(wp);
			follow = false;
			select(wp, screenX(Waypoints.centerX(wp)), screenY(Waypoints.centerZ(wp)));
		}

		@Override
		protected void draw(Ctx c) {
			float hv = hoverAmount();
			boolean sel = wp == selected;
			if (sel) Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, Tokens.accentDim());
			else if (hv > 0.01f) Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, Theme.withAlpha(0xFFFFFF, Math.round(0x12 * hv)));
			c.g.pose().pushMatrix();
			c.g.pose().translate(Math.round(x + 10), Math.round(y + h / 2f));
			WaypointIcon.draw(c.g, font, wp, 3, wp.hidden ? 0x60 : 0xFF);
			c.g.pose().popMatrix();
			float tx = x + 20, tw = eye.x - 4 - tx;
			Text.drawEllipsized(c.g, TextRole.LABEL, wp.name, tx, y + 7, tw, wp.hidden ? Tokens.TEXT_FAINT : Tokens.TEXT_BODY);
			String sub = here() ? Math.round(Waypoints.distance(minecraft, wp)) + " m" : wp.x + ", " + wp.z;
			Text.drawEllipsized(c.g, TextRole.CAPTION, sub, tx, y + 16, tw, Tokens.TEXT_MUTED);
		}
	}

	/** The coordinates under the cursor (biome, chunk, Overworld position in the Nether), bottom-left. */
	private final class InfoBar extends Node {
		private float boxW;
		private float noteY = -1, noteW;

		boolean over(float mx, float my) {
			return mx >= x && mx < x + boxW && my >= y && my < y + h || noteY >= 0 && mx >= x && mx < x + noteW && my >= noteY && my < noteY + 16;
		}

		@Override
		protected void draw(Ctx c) {
			if (minecraft.player == null || dimension == null) return;
			int bx = (int) Math.floor(worldX(c.mx)), bz = (int) Math.floor(worldZ(c.my));
			StringBuilder line = new StringBuilder().append(bx).append(", ").append(bz);
			String biome = null;
			if (here() && minecraft.level.hasChunk(bx >> 4, bz >> 4)) {
				int y = minecraft.level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
				line.setLength(0);
				line.append(bx).append(", ").append(y).append(", ").append(bz);
				biome = minecraft.level.getBiome(new BlockPos(bx, y, bz)).unwrapKey()
					.map(k -> Component.translatable(k.identifier().toLanguageKey("biome")).getString()).orElse(null);
			}
			StringBuilder rest = new StringBuilder();
			if (biome != null) rest.append(biome);
			if (dimension.equals(NETHER)) rest.append(rest.length() > 0 ? "  ·  " : "").append("Overworld ").append(bx * 8).append(", ").append(bz * 8);
			// The chunk is only worth a mention while the chunk grid is showing.
			if (grid) rest.append(rest.length() > 0 ? "  ·  " : "").append("Chunk ").append(bx >> 4).append(", ").append(bz >> 4);
			Long seed = slime && OVERWORLD.equals(dimension) ? SlimeChunks.seed(minecraft) : null;
			boolean slimeHere = seed != null && SlimeChunks.isSlime(seed, bx >> 4, bz >> 4);
			if (ServerRules.hidesCoordinates(minecraft)) {
				// The server set reduced debug info: no coordinates under the cursor either.
				line.setLength(0);
				line.append("Coordinates hidden by server");
				rest.setLength(0);
				slimeHere = false;
			}

			// What's under the cursor shows while the mouse moves over the map, and fades when it rests.
			if (c.mx != lastMx || c.my != lastMy) {
				lastMx = c.mx;
				lastMy = c.my;
				mouseMovedAt = System.currentTimeMillis();
			}
			long still = System.currentTimeMillis() - mouseMovedAt;
			float show = overChrome(c.mx, c.my) && !over(c.mx, c.my) ? 0.35f : still < 2500 ? 1f : Math.max(0.3f, 1f - (still - 2500) / 500f);
			Paint.pushAlpha(show);
			String coords = line.toString();
			float maxRight = panel ? side.x - 6 : x + w;
			float cw = Text.width(TextRole.STRONG, coords);
			float restW = Text.width(TextRole.SMALL, rest.toString());
			float tagW = slimeHere ? Text.width(TextRole.CAPTION, "Slime chunk") + 10 : 0;
			boxW = Math.min(maxRight - x, 10 + Tokens.ICON_SM + 5 + cw + 8 + restW + (slimeHere ? 6 + tagW : 0) + 10);
			float mid = y + h / 2f;
			Paint.rect(c.g, x, y, boxW, h, Tokens.R_PANEL, GLASS);
			Icons.draw(c.g, "map-pin", Icons.Weight.FILL, x + 10, mid - Tokens.ICON_SM / 2f, Tokens.ICON_SM, Tokens.accent());
			float tx = x + 10 + Tokens.ICON_SM + 5;
			Text.drawMid(c.g, TextRole.STRONG, coords, tx, mid, Tokens.TEXT);
			tx += cw + 8;
			float restRoom = x + boxW - 10 - tx - (slimeHere ? tagW + 6 : 0);
			Text.drawEllipsized(c.g, TextRole.SMALL, rest.toString(), tx, mid, restRoom, Tokens.TEXT_MUTED);
			if (slimeHere) {
				float px = x + boxW - 10 - tagW;
				Paint.pill(c.g, px, mid - 5, tagW, 10, Theme.withAlpha(Tokens.SUCCESS, 0x40));
				Text.drawCentered(c.g, TextRole.CAPTION, "Slime chunk", px + tagW / 2f, mid, Tokens.TEXT);
			}
			Paint.popAlpha();

			// A note above when slime chunks can't show.
			String note = null;
			int noteColor = Tokens.TEXT_MUTED;
			if (slime && OVERWORLD.equals(dimension) && SlimeChunks.seed(minecraft) == null) {
				note = "Slime chunks need this server's seed: press S";
				noteColor = Tokens.WARNING;
			} else if (slime && OVERWORLD.equals(dimension) && scale * 16 < 3) {
				note = "Zoom in to see slime chunks";
			}
			noteY = -1;
			if (note != null) {
				noteW = Text.width(TextRole.SMALL, note) + 20 + Tokens.ICON_SM;
				noteY = y - 20;
				Paint.rect(c.g, x, noteY, noteW, 16, Tokens.R_PANEL, Tokens.PANEL);
				Icons.draw(c.g, Icons.WARNING, Icons.Weight.FILL, x + 8, noteY + 8 - Tokens.ICON_SM / 2f, Tokens.ICON_SM, noteColor);
				Text.drawMid(c.g, TextRole.SMALL, note, x + 12 + Tokens.ICON_SM, noteY + 8, noteColor);
			}
		}
	}

	/** A scale bar bottom-right (left of the list when it is open), and the zoom for a moment after it changes. */
	private final class HelpChip extends Node {
		boolean over(float mx, float my) {
			return false;
		}

		@Override
		protected void draw(Ctx c) {
			if (minecraft.player == null || dimension == null) return;
			float right = (panel ? side.x - 6 : x + w) - 4;
			float mid = y + h / 2f;
			// A round number of blocks that makes a bar of 40 to 100 pixels.
			int[] nice = {5, 10, 20, 50, 100, 200, 500, 1000, 2000, 5000};
			int blocks = nice[nice.length - 1];
			for (int n : nice) {
				if (n * scale >= 40) {
					blocks = n;
					break;
				}
			}
			float bar = (float) (blocks * scale);
			if (right - bar - 60 < info.x + info.boxW + 8) return;
			String label = blocks >= 1000 ? blocks / 1000 + " km" : blocks + " m";
			float bx = right - bar;
			Paint.rect(c.g, bx - 1, mid + 2, bar + 2, 4, 0x90000000);
			Paint.rect(c.g, bx, mid + 3, bar, 2, 0xE6FFFFFF);
			Paint.rect(c.g, bx, mid, 1, 4, 0xE6FFFFFF);
			Paint.rect(c.g, right - 1, mid, 1, 4, 0xE6FFFFFF);
			Text.drawCentered(c.g, TextRole.CAPTION, label, bx + bar / 2f, mid - 4, 0xE6FFFFFF);
			long since = System.currentTimeMillis() - zoomShownAt;
			if (since < 1600) {
				String zoom = zoomText();
				float zw = Text.width(TextRole.CAPTION, zoom) + 10;
				Paint.pushAlpha(since < 1200 ? 1f : 1f - (since - 1200) / 400f);
				Paint.pill(c.g, bx - zw - 8, mid - 6, zw, 12, GLASS);
				Text.drawCentered(c.g, TextRole.CAPTION, zoom, bx - 8 - zw / 2f, mid, Tokens.TEXT);
				Paint.popAlpha();
			}
		}
	}
}
