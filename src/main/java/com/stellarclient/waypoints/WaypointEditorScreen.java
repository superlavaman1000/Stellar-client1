package com.stellarclient.waypoints;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.Profiles;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.social.Notifications;
import com.stellarclient.social.SocialClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Adding or editing a waypoint: name, exact coordinates (or "Here"), dimension, a 36-colour palette or any
 * hex colour, an icon, and switches for showing it, its beacon beam and its name marker, with a live preview.
 */
public class WaypointEditorScreen extends Screen {
	private static final String OVERWORLD = "minecraft:overworld", NETHER = "minecraft:the_nether", END = "minecraft:the_end";
	private static final int RIGHT_W = 132;

	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private final Screen parent;
	/** The waypoint being edited, or null when adding a new one. */
	private final Waypoints.Waypoint target;
	private final List<Hit> hits = new ArrayList<>();

	// What's being edited; kept here so it survives the screen being rebuilt on resize.
	private String name;
	private String xText, yText, zText;
	private String dimension;
	private int color;
	private String icon;
	private boolean hidden, noBeam, noMarker;
	/** Area size in blocks (1 x 1 is a plain waypoint). */
	private int sizeX = 1, sizeZ = 1;
	private static final int MAX_AREA = 64;
	private boolean badCoordinates;

	private int px, py, pw, ph;
	private EditBox nameBox, xBox, yBox, zBox, hexBox;

	/** Edit an existing waypoint. */
	public WaypointEditorScreen(Screen parent, Waypoints.Waypoint target) {
		super(Component.literal("Edit waypoint"));
		this.parent = parent;
		this.target = target;
		name = target.name;
		xText = String.valueOf(target.x);
		yText = String.valueOf(target.y);
		zText = String.valueOf(target.z);
		dimension = target.dimension;
		color = target.color;
		icon = target.icon;
		hidden = target.hidden;
		noBeam = target.noBeam;
		noMarker = target.noMarker;
		sizeX = Waypoints.width(target);
		sizeZ = Waypoints.length(target);
	}

	/** Starts the new waypoint as an area of this size (from the world map's Shift+drag). */
	public WaypointEditorScreen area(int sizeX, int sizeZ) {
		this.sizeX = Math.max(1, Math.min(MAX_AREA, sizeX));
		this.sizeZ = Math.max(1, Math.min(MAX_AREA, sizeZ));
		if (this.sizeX > 1 || this.sizeZ > 1) icon = "⚠";
		return this;
	}

	/** Add a new waypoint at a spot. */
	public WaypointEditorScreen(Screen parent, int x, int y, int z, String dimension) {
		super(Component.literal("New waypoint"));
		this.parent = parent;
		this.target = null;
		name = "";
		xText = String.valueOf(x);
		yText = String.valueOf(y);
		zText = String.valueOf(z);
		this.dimension = dimension;
		color = Waypoints.nextColor(net.minecraft.client.Minecraft.getInstance());
	}

	@Override
	protected void init() {
		pw = Math.min(360, width - 12);
		ph = Math.min(250, height - 8);
		px = (width - pw) / 2;
		py = (height - ph) / 2;
		int x0 = px + 12, lw = leftWidth();

		nameBox = new EditBox(font, x0, py + 35, lw, 16, Component.literal("Name"));
		nameBox.setMaxLength(32);
		nameBox.setValue(name);
		nameBox.setHint(Component.literal("Waypoint " + (Waypoints.here(minecraft).size() + 1)));
		nameBox.setResponder(s -> name = s);
		addRenderableWidget(nameBox);

		int bw = (lw - 46 - 3 * 4) / 3;
		xBox = coordinate(x0, bw, xText, "X", s -> xText = s);
		yBox = coordinate(x0 + bw + 4, bw, yText, "Y", s -> yText = s);
		zBox = coordinate(x0 + (bw + 4) * 2, bw, zText, "Z", s -> zText = s);

		hexBox = new EditBox(font, x0 + lw - 58, py + 105, 58, 14, Component.literal("Hex colour"));
		hexBox.setMaxLength(7);
		hexBox.setValue(hex(color));
		hexBox.setResponder(s -> {
			String digits = s.startsWith("#") ? s.substring(1) : s;
			if (digits.matches("[0-9a-fA-F]{6}")) color = 0xFF000000 | Integer.parseInt(digits, 16);
		});
		addRenderableWidget(hexBox);
		setInitialFocus(nameBox);
	}

	private EditBox coordinate(int x, int w, String value, String hint, java.util.function.Consumer<String> responder) {
		EditBox box = new EditBox(font, x, py + 67, w, 16, Component.literal(hint));
		box.setMaxLength(9);
		box.setValue(value);
		box.setHint(Component.literal(hint));
		box.setResponder(s -> {
			responder.accept(s);
			badCoordinates = false;
		});
		addRenderableWidget(box);
		return box;
	}

	private int leftWidth() {
		return pw - 24 - RIGHT_W - 12;
	}

	private static String hex(int color) {
		return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
	}

	// ---------- drawing ----------

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		// Keep the map visible behind the editor when it was opened from there.
		if (parent != null && parent.width == width && parent.height == height) parent.extractBackground(g, -1, -1, partialTick);
		else super.extractBackground(g, mx, my, partialTick);
		g.fill(0, 0, width, height, 0x99000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		hits.clear();
		Ui.shadow(g, px, py, pw, ph);
		Theme.rounded(g, px, py, pw, ph, 4, 0x3DFFFFFF);
		Theme.rounded(g, px + 1, py + 1, pw - 2, ph - 2, 3, 0xF8101020);
		Ui.hGradient(g, px + 3, py + 1, pw - 6, 1, Theme.withAlpha(Theme.PRIMARY, 0xC0), Theme.withAlpha(Theme.CYAN, 0x90), Theme.withAlpha(Theme.CYAN, 0));
		hits.add(new Hit(px, py, pw, ph, () -> { }));

		int x0 = px + 12, lw = leftWidth();
		g.text(font, target == null ? "New waypoint" : "Edit waypoint", x0, py + 10, Theme.TEXT, false);
		// Close.
		boolean closeHover = Ui.inside(mx, my, px + pw - 20, py + 6, 14, 14);
		g.text(font, "✕", px + pw - 16, py + 9, closeHover ? Theme.TEXT : Theme.TEXT_FAINT, false);
		hits.add(new Hit(px + pw - 20, py + 6, 14, 14, this::onClose));

		label(g, "NAME", x0, py + 25);
		label(g, "POSITION", x0, py + 57);
		if (badCoordinates) g.text(font, "Enter whole numbers", x0 + font.width("POSITION") + 8, py + 57, Theme.BAD, false);
		int bw = (lw - 46 - 3 * 4) / 3;
		int hereX = x0 + (bw + 4) * 3;
		if (minecraft.player != null) {
			smallButton(g, mx, my, hereX, py + 67, lw - (hereX - x0), 16, "⌖ Here", false, () -> {
				xBox.setValue(String.valueOf(minecraft.player.getBlockX()));
				yBox.setValue(String.valueOf(minecraft.player.getBlockY()));
				zBox.setValue(String.valueOf(minecraft.player.getBlockZ()));
				dimension = Waypoints.dimension(minecraft);
			});
		}

		// Dimension.
		int cx = x0;
		for (String dim : new String[] {OVERWORLD, NETHER, END}) {
			String label = switch (dim) {
				case NETHER -> "Nether";
				case END -> "End";
				default -> "Overworld";
			};
			int w = font.width(label) + 12;
			boolean on = dim.equals(dimension);
			boolean hover = Ui.inside(mx, my, cx, py + 88, w, 13);
			Theme.rounded(g, cx, py + 88, w, 13, 2, on ? Theme.withAlpha(Theme.PRIMARY, 0xC0) : hover ? 0x26FFFFFF : 0x12FFFFFF);
			g.text(font, label, cx + 6, py + 91, on || hover ? Theme.TEXT : Theme.TEXT_DIM, false);
			hits.add(new Hit(cx, py + 88, w, 13, () -> dimension = dim));
			cx += w + 4;
		}

		// Colour: the palette, plus any hex colour in the box.
		label(g, "COLOUR", x0, py + 108);
		int cols = 12, gap = 2;
		int sw = (lw - gap * (cols - 1)) / cols;
		for (int i = 0; i < Waypoints.PALETTE.length; i++) {
			int c = Waypoints.PALETTE[i];
			int sx = x0 + (i % cols) * (sw + gap), sy = py + 123 + (i / cols) * 12;
			boolean on = (c & 0xFFFFFF) == (color & 0xFFFFFF);
			boolean hover = Ui.inside(mx, my, sx, sy, sw, 10);
			if (on) g.fill(sx - 1, sy - 1, sx + sw + 1, sy + 11, 0xFFFFFFFF);
			else if (hover) g.fill(sx - 1, sy - 1, sx + sw + 1, sy + 11, 0x80FFFFFF);
			g.fill(sx, sy, sx + sw, sy + 10, c);
			hits.add(new Hit(sx, sy, sw, 10, () -> {
				color = c;
				hexBox.setValue(hex(c));
			}));
		}

		// Icon.
		label(g, "ICON", x0, py + 163);
		int iw = Math.min(16, lw / Waypoints.ICONS.length);
		for (int i = 0; i < Waypoints.ICONS.length; i++) {
			String ic = Waypoints.ICONS[i];
			int ix = x0 + i * iw, iy = py + 173;
			boolean on = java.util.Objects.equals(ic, icon);
			boolean hover = Ui.inside(mx, my, ix, iy, iw - 1, 16);
			Theme.rounded(g, ix, iy, iw - 1, 16, 2, on ? Theme.withAlpha(Theme.PRIMARY, 0xB0) : hover ? 0x26FFFFFF : 0x10FFFFFF);
			g.pose().pushMatrix();
			g.pose().translate(ix + (iw - 1) / 2f, iy + 8);
			WaypointIcon.draw(g, font, ic, color, 3, 0xFF);
			g.pose().popMatrix();
			hits.add(new Hit(ix, iy, iw - 1, 16, () -> icon = ic));
		}

		drawArea(g, mx, my, x0, py + 193, lw);
		drawPreview(g, mx, my);
		drawButtons(g, mx, my);
		super.extractRenderState(g, mx, my, partialTick); // the text boxes
	}

	/** AREA: width x length steppers, for marking a trap, farm or zone instead of one spot. */
	private void drawArea(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w) {
		label(g, "AREA", x, y + 3);
		int cx = x + font.width("AREA") + 8;
		cx = stepper(g, mx, my, cx, y, sizeX, d -> sizeX = Math.max(1, Math.min(MAX_AREA, sizeX + d)));
		g.text(font, "×", cx + 2, y + 3, Theme.TEXT_DIM, false);
		cx = stepper(g, mx, my, cx + 10, y, sizeZ, d -> sizeZ = Math.max(1, Math.min(MAX_AREA, sizeZ + d)));
		String note = sizeX == 1 && sizeZ == 1 ? "one spot" : sizeX * sizeZ + " blocks";
		if (cx + 6 + font.width(note) <= x + w) g.text(font, note, cx + 6, y + 3, Theme.TEXT_FAINT, false);
	}

	/** − value + ; returns the x after it. */
	private int stepper(GuiGraphicsExtractor g, int mx, int my, int x, int y, int value, java.util.function.IntConsumer change) {
		String v = String.valueOf(value);
		int vw = Math.max(14, font.width(v) + 6);
		smallButton(g, mx, my, x, y, 12, 13, "−", false, () -> change.accept(-1));
		Theme.rounded(g, x + 13, y, vw, 13, 2, 0x14FFFFFF);
		g.centeredText(font, v, x + 13 + vw / 2, y + 3, Theme.TEXT);
		smallButton(g, mx, my, x + 14 + vw, y, 12, 13, "+", false, () -> change.accept(1));
		return x + 26 + vw;
	}

	private void label(GuiGraphicsExtractor g, String text, int x, int y) {
		g.text(font, text, x, y, Theme.LAVENDER, false);
	}

	/** A small night scene with the waypoint as it looks in the world: beam, icon and name. */
	private void drawPreview(GuiGraphicsExtractor g, int mx, int my) {
		int x = px + pw - 12 - RIGHT_W, y = py + 25, w = RIGHT_W, h = 108;
		label(g, "PREVIEW", x, y);
		y += 10;
		g.fillGradient(x, y, x + w, y + h, 0xFF0A0A1E, 0xFF241B4A);
		// A few stars.
		for (int i = 0; i < 18; i++) {
			int sx = x + 4 + (i * 37 + 11) % (w - 8), sy = y + 4 + (i * 53 + 7) % (h / 2);
			g.fill(sx, sy, sx + 1, sy + 1, i % 3 == 0 ? 0xC0FFFFFF : 0x70FFFFFF);
		}
		// Ground.
		g.fill(x, y + h - 16, x + w, y + h, 0xFF1A2A1A);
		g.fill(x, y + h - 16, x + w, y + h - 15, 0xFF2F4A2F);
		int cx = x + w / 2, base = y + h - 16;
		if (hidden) {
			g.centeredText(font, "Hidden", cx, y + h / 2 - 4, Theme.TEXT_FAINT);
		} else {
			if (!noBeam) {
				// Glow, then the bright core, like a beacon beam.
				for (int k = 6; k >= 1; k--) g.fill(cx - k - 1, y, cx + k + 1, base, Theme.withAlpha(color, 0x14));
				g.fill(cx - 1, y, cx + 2, base, Theme.withAlpha(Theme.mix(color, 0xFFFFFFFF, 0.35f), 0xE0));
			}
			int iy = base - 30;
			g.pose().pushMatrix();
			g.pose().translate(cx, iy);
			Waypoints.Waypoint preview = new Waypoints.Waypoint(name.isBlank() ? "Waypoint" : name, 0, 0, 0, dimension, color);
			preview.icon = icon;
			WaypointIcon.draw(g, font, preview, 5, 0xFF);
			g.pose().popMatrix();
			if (!noMarker) {
				String label = Ui.ellipsize(font, preview.name, w - 30) + "  128m";
				int lw = font.width(label);
				Theme.rounded(g, cx - lw / 2 - 3, iy + 9, lw + 6, 11, 2, 0xAA000000);
				g.text(font, label, cx - lw / 2, iy + 11, 0xFFFFFFFF, false);
			}
		}
		g.outline(x, y, w, h, 0x26FFFFFF);

		// Switches.
		int ty = y + h + 6;
		ty = toggle(g, mx, my, x, ty, w, "Show this waypoint", !hidden, () -> hidden = !hidden);
		ty = toggle(g, mx, my, x, ty, w, "Beacon beam", !noBeam, () -> noBeam = !noBeam);
		toggle(g, mx, my, x, ty, w, "Name marker", !noMarker, () -> noMarker = !noMarker);
	}

	private int toggle(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String label, boolean on, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, 14);
		if (hover) Theme.rounded(g, x - 2, y - 1, w + 4, 15, 2, 0x12FFFFFF);
		g.text(font, label, x, y + 3, on ? Theme.TEXT : Theme.TEXT_DIM, false);
		Ui.toggle(g, x + w - Ui.TOGGLE_W, y + 2, "wp-editor-" + label, on);
		hits.add(new Hit(x - 2, y - 1, w + 4, 15, action));
		return y + 16;
	}

	private void drawButtons(GuiGraphicsExtractor g, int mx, int my) {
		int y = py + ph - 24;
		int x = px + 12;
		if (target != null) {
			int dw = font.width("Delete") + 16;
			boolean hover = Ui.inside(mx, my, x, y, dw, 16);
			Theme.rounded(g, x, y, dw, 16, 3, hover ? 0xFFDC2626 : 0x40F87171);
			g.centeredText(font, "Delete", x + dw / 2, y + 4, hover ? 0xFFFFFFFF : Theme.BAD);
			hits.add(new Hit(x, y, dw, 16, () -> {
				Waypoints.remove(minecraft, target);
				Notifications.toast("Waypoint deleted", target.name, Theme.BAD);
				back();
			}));
			x += dw + 6;
			smallButton(g, mx, my, x, y, font.width("Share") + 16, 16, "Share", false, this::share);
		}
		int saveW = 64;
		int sx = px + pw - 12 - saveW;
		smallButton(g, mx, my, sx, y, saveW, 16, "Save", true, this::save);
		int cancelW = font.width("Cancel") + 16;
		smallButton(g, mx, my, sx - cancelW - 6, y, cancelW, 16, "Cancel", false, this::onClose);
	}

	private void smallButton(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, boolean primary, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, h);
		if (primary) Theme.rounded(g, x, y, w, h, 3, hover ? Theme.PRIMARY_HOVER : Theme.PRIMARY);
		else Theme.rounded(g, x, y, w, h, 3, hover ? 0x33FFFFFF : 0x1AFFFFFF);
		g.centeredText(font, label, x + w / 2, y + (h - 8) / 2, primary || hover ? Theme.TEXT : Theme.TEXT_DIM);
		hits.add(new Hit(x, y, w, h, action));
	}

	// ---------- actions ----------

	private Integer number(String s) {
		try {
			return Integer.parseInt(s.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private void save() {
		Integer x = number(xText), y = number(yText), z = number(zText);
		if (x == null || y == null || z == null) {
			badCoordinates = true;
			return;
		}
		Waypoints.Waypoint w = target;
		if (w == null) {
			w = Waypoints.add(minecraft, name, x, y, z, dimension, color);
			Notifications.toast("Waypoint added", w.name + " at " + x + ", " + y + ", " + z, color);
		} else {
			if (!name.isBlank()) w.name = name.trim();
			w.x = x;
			w.y = y;
			w.z = z;
			w.dimension = dimension;
			w.color = color;
		}
		w.icon = icon;
		w.hidden = hidden;
		w.noBeam = noBeam;
		w.noMarker = noMarker;
		w.sizeX = sizeX > 1 || sizeZ > 1 ? sizeX : 0;
		w.sizeZ = sizeX > 1 || sizeZ > 1 ? sizeZ : 0;
		Waypoints.changed();
		back();
	}

	private void share() {
		if (SocialClient.party == null) {
			Notifications.toast("No party", "Join or start a party to share waypoints.", 0xFFFACC15);
			return;
		}
		SocialClient.send("party_waypoint", "name", target.name, "x", target.x, "y", target.y, "z", target.z,
			"server", String.valueOf(Profiles.currentKey(minecraft)), "dimension", target.dimension);
		Notifications.toast("Waypoint shared", target.name + " sent to your party.", 0xFF4ADE80);
	}

	private void back() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void onClose() {
		back();
	}

	// ---------- input ----------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true; // the text boxes
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (Ui.inside(event.x(), event.y(), h.x(), h.y(), h.w(), h.h())) {
				setFocused(null);
				h.action().run();
				Ui.click();
				return true;
			}
		}
		onClose(); // a click outside the box cancels
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
			save();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** For tests: the waypoint being edited (null when adding). */
	public Waypoints.Waypoint target() {
		return target;
	}

	/** For tests: fill in a name, colour, icon and switches, then save. */
	public void testSave(String name, int color, String icon, boolean beam) {
		nameBox.setValue(name);
		this.color = color;
		this.icon = icon;
		this.noBeam = !beam;
		save();
	}
}
