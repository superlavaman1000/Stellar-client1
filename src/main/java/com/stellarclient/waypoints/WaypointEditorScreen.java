package com.stellarclient.waypoints;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.Profiles;
import com.stellarclient.hud.Theme;
import com.stellarclient.social.Notifications;
import com.stellarclient.social.SocialClient;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.Segmented;
import com.stellarclient.ui.widgets.SettingRow;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.TextField;
import com.stellarclient.ui.widgets.Toggle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Adding or editing a waypoint: name, exact coordinates (or "Here"), dimension, a 36-colour palette or any
 * hex colour, an icon, an area size (for marking a trap, farm or zone instead of one spot), and switches for
 * showing it, its beacon beam and its name marker, with a live preview.
 */
public class WaypointEditorScreen extends UiScreen {
	private static final String OVERWORLD = "minecraft:overworld", NETHER = "minecraft:the_nether", END = "minecraft:the_end";
	private static final List<String> DIMENSIONS = List.of("Overworld", "Nether", "End");
	private static final float RIGHT_W = 132;
	private static final float HEADER = 18;
	private static final int COLUMNS = 12;

	private final Screen parent;
	/** The waypoint being edited, or null when adding a new one. */
	private final Waypoints.Waypoint target;

	// What's being edited (the text lives in the fields).
	private String dimension;
	private int color;
	private String icon;
	private boolean hidden, noBeam, noMarker;
	/** Area size in blocks (1 x 1 is a plain waypoint). */
	private int sizeX = 1, sizeZ = 1;
	public static final int MAX_AREA = 64;
	private boolean badCoordinates;
	/** True once the editor hands back to its parent (the world map keeps its stores). */
	private boolean returning;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.PANEL));
	private final TextBlock title;
	private final IconButton close = root.tree.add(new IconButton(Icons.CLOSE, this::onClose).style(IconButton.Style.CLOSE).tooltip("Cancel"));
	private final TextBlock nameLabel = root.tree.add(caption("NAME"));
	private final TextField nameField = root.tree.add(new TextField("Waypoint").maxLength(32));
	private final TextBlock positionLabel = root.tree.add(caption("POSITION"));
	private final TextBlock positionError = root.tree.add(new TextBlock("Enter whole numbers", TextRole.CAPTION, Tokens.DANGER));
	private final AxisField xField = root.tree.add(new AxisField("X"));
	private final AxisField yField = root.tree.add(new AxisField("Y"));
	private final AxisField zField = root.tree.add(new AxisField("Z"));
	private final Button hereButton = root.tree.add(Button.secondary("Here", this::useHere).icon("map-pin-area"));
	private final Segmented dimensionPicker = root.tree.add(new Segmented(DIMENSIONS, () -> dimensionName(dimension), this::pickDimension));
	private final TextBlock colourLabel = root.tree.add(caption("COLOUR"));
	private final TextField hexField = root.tree.add(new TextField("#RRGGBB").maxLength(7));
	private final List<Swatch> swatches = new ArrayList<>();
	private final TextBlock iconLabel = root.tree.add(caption("ICON"));
	private final List<IconChoice> icons = new ArrayList<>();
	private final TextBlock areaLabel = root.tree.add(caption("AREA"));
	private final Stepper areaX = root.tree.add(new Stepper(() -> sizeX, v -> sizeX = v));
	private final TextBlock areaBy = root.tree.add(new TextBlock("×", TextRole.BODY, Tokens.TEXT_MUTED));
	private final Stepper areaZ = root.tree.add(new Stepper(() -> sizeZ, v -> sizeZ = v));
	private final TextBlock areaNote = root.tree.add(new TextBlock("one spot", TextRole.CAPTION, Tokens.TEXT_FAINT));
	private final TextBlock previewLabel = root.tree.add(caption("PREVIEW"));
	private final Preview preview = root.tree.add(new Preview());
	private final SettingRow showRow = root.tree.add(new SettingRow("Show this waypoint", new Toggle(() -> !hidden, v -> hidden = !v)));
	private final SettingRow beamRow = root.tree.add(new SettingRow("Beacon beam", new Toggle(() -> !noBeam, v -> noBeam = !v)));
	private final SettingRow markerRow = root.tree.add(new SettingRow("Name marker", new Toggle(() -> !noMarker, v -> noMarker = !v)));
	private final Button delete = root.tree.add(Button.danger("Delete", this::confirmDelete));
	private final Button share = root.tree.add(Button.ghost("Share", this::share).icon("broadcast"));
	private final Button cancel = root.tree.add(Button.secondary("Cancel", this::onClose).back());
	private final Button save = root.tree.add(Button.primary("Save", this::save).icon(Icons.CHECK));

	/** Edit an existing waypoint. */
	public WaypointEditorScreen(Screen parent, Waypoints.Waypoint target) {
		super(Component.literal("Edit waypoint"));
		this.parent = parent;
		this.target = target;
		title = root.tree.add(new TextBlock("EDIT WAYPOINT", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
		// Names from /stellar waypoint add or party shares can be longer than the field's usual limit: keep them whole.
		nameField.maxLength(Math.max(32, target.name.length()));
		nameField.setValue(target.name);
		xField.setValue(String.valueOf(target.x));
		yField.setValue(String.valueOf(target.y));
		zField.setValue(String.valueOf(target.z));
		dimension = target.dimension;
		color = target.color;
		icon = target.icon;
		hidden = target.hidden;
		noBeam = target.noBeam;
		noMarker = target.noMarker;
		sizeX = Waypoints.width(target);
		sizeZ = Waypoints.length(target);
		build();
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
		title = root.tree.add(new TextBlock("NEW WAYPOINT", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
		xField.setValue(String.valueOf(x));
		yField.setValue(String.valueOf(y));
		zField.setValue(String.valueOf(z));
		this.dimension = dimension;
		color = Waypoints.nextColor(net.minecraft.client.Minecraft.getInstance());
		build();
	}

	private static TextBlock caption(String text) {
		return new TextBlock(text, TextRole.CAPTION, Tokens.TEXT_LABEL).tracking(0.6f);
	}

	private void build() {
		nameField.setPlaceholder("Waypoint " + (Waypoints.here(net.minecraft.client.Minecraft.getInstance()).size() + 1));
		hexField.setValue(hex(color));
		hexField.onChange(s -> {
			String digits = s.startsWith("#") ? s.substring(1) : s;
			if (digits.matches("[0-9a-fA-F]{6}")) color = 0xFF000000 | Integer.parseInt(digits, 16);
		});
		for (TextField f : new TextField[] {nameField, xField, yField, zField, hexField}) f.onEnter(this::save);
		for (AxisField f : new AxisField[] {xField, yField, zField}) f.onChange(s -> badCoordinates = false);
		for (int c : Waypoints.PALETTE) swatches.add(root.tree.add(new Swatch(c)));
		for (String ic : Waypoints.ICONS) icons.add(root.tree.add(new IconChoice(ic)));
		hereButton.tooltip("Your position now");
		areaX.tooltip("Width (east-west) in blocks");
		areaZ.tooltip("Length (north-south) in blocks");
		share.tooltip("Send it to your party");
		boolean editing = target != null;
		delete.visible = share.visible = editing;
	}

	@Override
	protected void onOpened() {
		root.focus(nameField);
	}

	private static String hex(int color) {
		return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
	}

	private static String dimensionName(String dim) {
		return switch (dim == null ? "" : dim) {
			case NETHER -> "Nether";
			case END -> "End";
			case OVERWORLD -> "Overworld";
			default -> "";
		};
	}

	private void pickDimension(String label) {
		dimension = switch (label) {
			case "Nether" -> NETHER;
			case "End" -> END;
			default -> OVERWORLD;
		};
	}

	// ---------- layout ----------

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(380, w - 12);
		float ph = Math.min(258, h - 8);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float x0 = panel.x + Tokens.PAD_PANEL;
		float hy = panel.y + 10;
		title.bounds(x0, hy + (HEADER - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		close.bounds(panel.right() - Tokens.PAD_PANEL - HEADER, hy, HEADER, HEADER);

		float rw = RIGHT_W;
		float lw = pw - Tokens.PAD_PANEL * 2 - rw - 14;
		float capH = TextRole.CAPTION.lineHeight();
		float y = hy + HEADER + 8;

		nameLabel.bounds(x0, y, nameLabel.prefWidth(), capH);
		nameField.bounds(x0, y + capH + 2, lw, Tokens.H_CONTROL);
		y = nameField.bottom() + 6;

		positionLabel.bounds(x0, y, positionLabel.prefWidth(), capH);
		positionError.bounds(positionLabel.right() + 8, y, positionError.prefWidth(), capH);
		float fy = y + capH + 2;
		float hw = hereButton.prefWidth();
		float bw = (lw - hw - 3 * 4) / 3f;
		xField.bounds(x0, fy, bw, Tokens.H_CONTROL);
		yField.bounds(x0 + bw + 4, fy, bw, Tokens.H_CONTROL);
		zField.bounds(x0 + (bw + 4) * 2, fy, bw, Tokens.H_CONTROL);
		hereButton.bounds(x0 + lw - hw, fy, hw, Tokens.H_CONTROL);
		y = fy + Tokens.H_CONTROL + 5;
		dimensionPicker.bounds(x0, y, dimensionPicker.prefWidth(), Tokens.H_SMALL);
		y = dimensionPicker.bottom() + 6;

		colourLabel.bounds(x0, y + 3, colourLabel.prefWidth(), capH);
		hexField.bounds(x0 + lw - 58, y, 58, Tokens.H_SMALL);
		y = hexField.bottom() + 3;
		float gap = 2;
		float sw = (lw - gap * (COLUMNS - 1)) / COLUMNS;
		float sh = 9;
		for (int i = 0; i < swatches.size(); i++) {
			swatches.get(i).bounds(x0 + (i % COLUMNS) * (sw + gap), y + (i / COLUMNS) * (sh + gap), sw, sh);
		}
		y += ((swatches.size() + COLUMNS - 1) / COLUMNS) * (sh + gap) + 3;

		iconLabel.bounds(x0, y, iconLabel.prefWidth(), capH);
		y += capH + 2;
		float iw = Math.min(18, (lw + 2) / icons.size());
		for (int i = 0; i < icons.size(); i++) icons.get(i).bounds(x0 + i * iw, y, iw - 2, 16);
		y += 16 + 6;

		// AREA: width x length steppers.
		float lab = Math.max(colourLabel.prefWidth(), areaLabel.prefWidth()) + 10;
		areaLabel.bounds(x0, y + (Tokens.H_SMALL - capH) / 2f, areaLabel.prefWidth(), capH);
		float stw = Stepper.WIDTH;
		areaX.bounds(x0 + lab, y, stw, Tokens.H_SMALL);
		float byW = areaBy.prefWidth();
		areaBy.bounds(areaX.right() + 4, y + (Tokens.H_SMALL - TextRole.BODY.lineHeight()) / 2f, byW, TextRole.BODY.lineHeight());
		areaZ.bounds(areaBy.right() + 4, y, stw, Tokens.H_SMALL);
		float noteX = areaZ.right() + 8;
		areaNote.bounds(noteX, y + (Tokens.H_SMALL - capH) / 2f, Math.max(0, x0 + lw - noteX), capH);

		// Right column: the preview and the switches.
		float rx = panel.right() - Tokens.PAD_PANEL - rw;
		float ry = hy + HEADER + 8;
		previewLabel.bounds(rx, ry, previewLabel.prefWidth(), capH);
		preview.bounds(rx, ry + capH + 2, rw, 96);
		float ty = preview.bottom() + 6;
		for (SettingRow r : new SettingRow[] {showRow, beamRow, markerRow}) {
			r.bounds(rx, ty, rw, Tokens.ROW);
			ty += Tokens.ROW;
		}

		// Buttons along the bottom.
		float by = panel.bottom() - Tokens.PAD_PANEL - Tokens.H_CONTROL;
		float right = panel.right() - Tokens.PAD_PANEL;
		float saveW = Math.max(64, save.prefWidth());
		save.bounds(right - saveW, by, saveW, Tokens.H_CONTROL);
		float cancelW = cancel.prefWidth();
		cancel.bounds(save.x - 6 - cancelW, by, cancelW, Tokens.H_CONTROL);
		// Editing: Share and Delete sit in the header, left of the close button.
		float dw = delete.prefWidth();
		delete.bounds(close.x - 6 - dw, hy, dw, HEADER);
		float shw = share.prefWidth();
		share.bounds(delete.x - 2 - shw, hy, shw, HEADER);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		// Keep the map visible behind the editor when it was opened from there.
		if (parent != null && parent.width == width && parent.height == height && minecraft.level != null) {
			clock.tick();
			//? if !=1.21.4 {
			//? if >=26.4 {
			/*parent.extractBackground(g);
			*///?} elif <1.21.2 {
			/*if (parent instanceof com.stellarclient.ui.core.UiScreen ui) ui.extractBackground(g, -1, -1, partialTick);
			*///?} else
			parent.extractBackground(g, -1, -1, partialTick);
			//?} else {
			/*if (parent instanceof com.stellarclient.compat.CompatScreen stellar) stellar.extractBackground(g, -1, -1, partialTick);
			else parent.renderBackground(g, -1, -1, partialTick);
			*///?}
			Paint.rect(g, 0, 0, width, height, Tokens.SCRIM);
		} else {
			super.extractBackground(g, mx, my, partialTick);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		positionError.visible = badCoordinates;
		areaNote.setText(sizeX == 1 && sizeZ == 1 ? "one spot" : sizeX * sizeZ + " blocks");
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	// ---------- actions ----------

	private void useHere() {
		if (minecraft.player == null) return;
		xField.setValue(String.valueOf(minecraft.player.getBlockX()));
		yField.setValue(String.valueOf(minecraft.player.getBlockY()));
		zField.setValue(String.valueOf(minecraft.player.getBlockZ()));
		dimension = Waypoints.dimension(minecraft);
		badCoordinates = false;
	}

	private Integer number(String s) {
		try {
			return Integer.parseInt(s.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private void save() {
		Integer x = number(xField.value()), y = number(yField.value()), z = number(zField.value());
		if (x == null || y == null || z == null) {
			badCoordinates = true;
			Sfx.error();
			return;
		}
		String name = nameField.value();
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
		Sfx.success();
		back();
	}

	private void confirmDelete() {
		if (target == null) return;
		Modal.confirmDanger(root, "Delete waypoint?", "\"" + target.name + "\" is removed from this world's waypoints. You can't undo this.", "Delete", () -> {
			Waypoints.remove(minecraft, target);
			Notifications.toast("Waypoint deleted", target.name, Theme.BAD);
			back();
		});
	}

	private void share() {
		if (SocialClient.party == null) {
			Notifications.toast("No party", "Join or start a party to share waypoints.", Tokens.WARNING);
			return;
		}
		SocialClient.send("party_waypoint", "name", target.name, "x", target.x, "y", target.y, "z", target.z,
			"server", String.valueOf(Profiles.currentKey(minecraft)), "dimension", target.dimension);
		Notifications.toast("Waypoint shared", target.name + " sent to your party.", Tokens.SUCCESS);
	}

	private void back() {
		returning = true;
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		// Drawing the map behind the editor can reopen another dimension's map; let it go unless we go back to the map.
		if (!returning) com.stellarclient.map.MapStore.closeViewing();
		super.removed();
	}

	@Override
	public void onClose() {
		Sfx.close();
		back();
	}

	// ---------- input ----------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		if (!root.hasOverlay() && !panel.hit((float) event.x(), (float) event.y())) {
			onClose(); // a click outside the box cancels
			return true;
		}
		return false;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!root.hasOverlay()) {
			if (event.isEscape()) {
				onClose();
				return true;
			}
			if ((event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)
				&& !(root.focused() instanceof Button) && !(root.focused() instanceof IconButton)) {
				save();
				return true;
			}
		}
		return super.keyPressed(event);
	}

	/** For tests: the waypoint being edited (null when adding). */
	public Waypoints.Waypoint target() {
		return target;
	}

	/** For tests: fill in a name, colour, icon and switches, then save. */
	public void testSave(String name, int color, String icon, boolean beam) {
		nameField.setValue(name);
		this.color = color;
		this.icon = icon;
		this.noBeam = !beam;
		save();
	}

	/** For tests: asks to delete the waypoint (the dialog stays open). */
	public void testConfirmDelete() {
		confirmDelete();
	}

	// ---------- nodes ----------

	/** A coordinate box with its axis letter inside on the left. */
	private static final class AxisField extends TextField {
		private final String axis;

		AxisField(String axis) {
			super(axis);
			this.axis = axis;
			maxLength(9);
		}

		@Override
		protected float textX() {
			return x + 15;
		}

		/** A coordinate: digits and a minus sign only (Save still checks the whole number). */
		@Override
		public boolean charTyped(net.minecraft.client.input.CharacterEvent e) {
			String s = e.codepointAsString();
			if (!s.matches("[0-9-]")) {
				Sfx.error();
				return true;
			}
			return super.charTyped(e);
		}

		@Override
		protected void draw(Ctx c) {
			super.draw(c);
			Text.drawMid(c.g, TextRole.CAPTION, axis, x + 6, y + h / 2f, isFocused() ? Tokens.accentHover() : Tokens.TEXT_MUTED);
		}
	}

	/** A compact − value + stepper (1..MAX_AREA); Shift steps by 8, the wheel works too. */
	private static final class Stepper extends Node {
		static final float WIDTH = 50;
		private final java.util.function.IntSupplier get;
		private final java.util.function.IntConsumer set;
		private float hoverSide;

		Stepper(java.util.function.IntSupplier get, java.util.function.IntConsumer set) {
			this.get = get;
			this.set = set;
		}

		private void change(int d) {
			int v = Math.max(1, Math.min(MAX_AREA, get.getAsInt() + d));
			if (v != get.getAsInt()) {
				set.accept(v);
				Sfx.click();
			}
		}

		private static int step() {
			return net.minecraft.client.Minecraft.getInstance().hasShiftDown() ? 8 : 1;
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
			float rel = lx - x; // lx is in layout space
			if (rel < h) change(-step());
			else if (rel > w - h) change(step());
		}

		@Override
		public boolean scroll(float lx, float ly, double sx, double sy) {
			if (sy == 0) return false;
			change(sy > 0 ? 1 : -1);
			return true;
		}

		@Override
		protected void draw(Ctx c) {
			float r = Tokens.R_CONTROL;
			Paint.rect(c.g, x, y, w, h, r, Tokens.RAISED);
			float mx = c.mouseX(this) - x;
			boolean over = isHovered();
			int v = get.getAsInt();
			// The two ends light up under the pointer.
			if (over && mx < h) Paint.rect(c.g, x, y, h, h, r, Tokens.RAISED_HOVER);
			if (over && mx > w - h) Paint.rect(c.g, x + w - h, y, h, h, r, Tokens.RAISED_HOVER);
			Text.drawCentered(c.g, TextRole.BODY, "−", x + h / 2f, y + h / 2f, v > 1 ? Tokens.TEXT_BODY : Tokens.TEXT_FAINT);
			Text.drawCentered(c.g, TextRole.BODY, "+", x + w - h / 2f, y + h / 2f, v < MAX_AREA ? Tokens.TEXT_BODY : Tokens.TEXT_FAINT);
			Text.drawCentered(c.g, TextRole.LABEL, String.valueOf(v), x + w / 2f, y + h / 2f, Tokens.TEXT);
			Paint.outline(c.g, x, y, w, h, r, 1, Tokens.HAIRLINE);
		}
	}

	/** One palette colour. */
	private final class Swatch extends Node {
		final int value;

		Swatch(int value) {
			this.value = value;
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
			color = value;
			hexField.setValue(hex(value));
		}

		@Override
		protected void draw(Ctx c) {
			boolean on = (value & 0xFFFFFF) == (color & 0xFFFFFF);
			float hv = hoverAmount();
			if (on) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, 2.5f, 1.2f, Tokens.TEXT);
			else if (hv > 0.01f) Paint.outline(c.g, x - 1, y - 1, w + 2, h + 2, 2, 1, Theme.withAlpha(0xFFFFFF, Math.round(0x80 * hv)));
			Paint.rect(c.g, x, y, w, h, 1.5f, value);
		}
	}

	/** One icon choice (the first is the plain diamond). */
	private final class IconChoice extends Node {
		final String value;

		IconChoice(String value) {
			this.value = value;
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
			icon = value;
		}

		@Override
		protected void draw(Ctx c) {
			boolean on = Objects.equals(value, icon);
			float hv = hoverAmount();
			int fill = on ? Tokens.accentDim() : Theme.mix(Tokens.RAISED, Tokens.RAISED_HOVER, hv);
			Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, fill);
			if (on) Paint.outline(c.g, x, y, w, h, Tokens.R_CONTROL, 1, Tokens.accent());
			if (value == null) {
				// The plain diamond, as drawn on the maps.
				c.g.pose().pushMatrix();
				c.g.pose().translate(Math.round(x + w / 2f), Math.round(y + h / 2f));
				WaypointIcon.draw(c.g, font, null, color, 3, 0xFF);
				c.g.pose().popMatrix();
			} else {
				Text.drawCentered(c.g, TextRole.BODY, value, x + w / 2f, y + h / 2f, Theme.mix(color, 0xFFFFFFFF, on ? 0.15f : 0.35f));
			}
		}
	}

	/** A small night scene with the waypoint as it looks in the world: beam, icon and name. */
	private final class Preview extends Node {
		@Override
		protected void draw(Ctx c) {
			GuiGraphicsExtractor g = c.g;
			float r = Tokens.R_PANEL;
			Paint.gradientV(g, x, y, w, h, r, 0xFF0A0B1A, 0xFF231B45);
			// A few stars.
			for (int i = 0; i < 18; i++) {
				float sx = x + 4 + (i * 37 + 11) % (w - 8), sy = y + 4 + (i * 53 + 7) % (h / 2);
				Paint.rect(g, sx, sy, 1, 1, i % 3 == 0 ? 0xC0FFFFFF : 0x70FFFFFF);
			}
			// Ground.
			float base = y + h - 16;
			Paint.rect(g, x, base, w, 16, r, 0xFF16241A);
			Paint.rect(g, x, base, w, 8, 0xFF16241A);
			Paint.rect(g, x, base, w, 1, 0xFF2F4A2F);
			float cx = Math.round(x + w / 2f);
			if (hidden) {
				Icons.drawCentered(g, "eye-slash", Icons.Weight.BOLD, cx, y + h / 2f - 6, Tokens.ICON_LG, Tokens.TEXT_FAINT);
				Text.drawCentered(g, TextRole.SMALL, "Hidden", cx, y + h / 2f + 9, Tokens.TEXT_MUTED);
			} else {
				if (!noBeam) {
					Paint.glow(g, cx + 0.5f, (y + base) / 2f, 9, (base - y) / 2f, Theme.withAlpha(color, 0x30));
					Paint.rect(g, cx - 1, y, 3, base - y, Theme.withAlpha(Theme.mix(color, 0xFFFFFFFF, 0.35f), 0xE0));
				}
				float iy = Math.round(base - 34);
				g.pose().pushMatrix();
				g.pose().translate(cx, iy);
				Waypoints.Waypoint p = new Waypoints.Waypoint(nameField.value().isBlank() ? "Waypoint" : nameField.value(), 0, 0, 0, dimension, color);
				p.icon = icon;
				WaypointIcon.draw(g, font, p, 5, 0xFF);
				g.pose().popMatrix();
				if (!noMarker) {
					// The in-world marker uses Minecraft's font, so the preview does too.
					String label = com.stellarclient.gui.Ui.ellipsize(font, p.name, (int) w - 30) + "  128m";
					int lw = font.width(label);
					Paint.rect(g, cx - lw / 2f - 3, iy + 9, lw + 6, 11, 2, 0xAA000000);
					g.text(font, label, (int) (cx - lw / 2f), (int) iy + 11, 0xFFFFFFFF, false);
				}
			}
			Paint.outline(g, x, y, w, h, r, 1, Tokens.HAIRLINE);
		}
	}
}
