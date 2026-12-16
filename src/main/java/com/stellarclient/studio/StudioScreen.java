package com.stellarclient.studio;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Ease;
import com.stellarclient.ui.anim.Tween;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.Toast;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Stellar Studio: a gallery of your screenshots with a large preview, copy to clipboard, edit, open and delete. */
public class StudioScreen extends UiScreen {
	private static final SimpleDateFormat DATE = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.ROOT);
	private static final float HEADER = 18;
	private static final float GAP = 4;

	private final Screen parent;
	private final Thumbnails thumbs = new Thumbnails("thumb", 192);
	private final Thumbnails large = new Thumbnails("view", 720);
	private List<File> files = List.of();
	private File selected;
	private int columns = 3;
	private boolean firstBuild = true;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("STUDIO", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final TextBlock count = root.tree.add(new TextBlock("", TextRole.SMALL, Tokens.TEXT_MUTED));
	private final Button folder = root.tree.add(Button.secondary("Screenshots folder", Screenshots::openFolder).icon(Icons.EXTERNAL));
	private final Panel galleryBox = root.tree.add(new Panel(Panel.Style.NONE));
	private final ScrollPanel gallery = root.tree.add(new ScrollPanel());
	private final List<Tile> tiles = new ArrayList<>();
	private final EmptyState empty = root.tree.add(new EmptyState());
	private final Preview preview = root.tree.add(new Preview());
	private final Details details = root.tree.add(new Details());
	private final Button addWaypoint = root.tree.add(Button.link("Add waypoint", this::addWaypoint).icon("map-pin"));
	private final Button copy = root.tree.add(Button.primary("Copy", () -> copy(selected)));
	private final Button edit = root.tree.add(Button.secondary("Edit", this::openEditor).icon("palette"));
	private final Button open = root.tree.add(Button.secondary("Open", () -> Screenshots.open(selected)).icon(Icons.EXTERNAL));
	private final Button delete = root.tree.add(Button.danger("Delete", this::confirmDelete));

	public StudioScreen(Screen parent) {
		super(Component.literal("Stellar Studio"));
		this.parent = parent;
		gallery.edgeFade = 0;
		gallery.bottomPad = 4;
		copy.tooltip("Copy the image to the clipboard (Ctrl+C)");
		edit.tooltip("Crop, blur and draw on a copy");
		open.tooltip("Open in your image viewer");
		folder.tooltip("Open the screenshots folder");
	}

	/** Opens with this screenshot selected. */
	public StudioScreen select(File file) {
		this.selected = file;
		return this;
	}

	/** Reloads the file list (after the editor saves a copy). */
	public StudioScreen refresh() {
		files = Screenshots.list();
		return this;
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void layout(int w, int h) {
		// Runs every time the screen is shown (also after the editor closes, which freed the textures).
		thumbs.reopen();
		large.reopen();
		List<File> now = Screenshots.list();
		if (!now.equals(files) || tiles.size() != now.size()) {
			files = now;
			rebuildTiles();
		}
		if (selected == null || !files.contains(selected)) selected = files.isEmpty() ? null : files.getFirst();

		float pw = Math.min(w - 20, 620);
		float ph = Math.min(h - 20, 360);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float px = panel.x + Tokens.PAD_PANEL;
		float cw = pw - Tokens.PAD_PANEL * 2;
		float hy = panel.y + 10;
		back.bounds(px, hy, HEADER, HEADER);
		title.bounds(back.right() + 8, hy + (HEADER - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		updateCount();
		float fw = folder.prefWidth();
		boolean roomForLabel = title.right() + 8 + count.prefWidth() + 12 + fw <= px + cw;
		folder.setText(roomForLabel ? "Screenshots folder" : "");
		fw = folder.prefWidth();
		folder.bounds(px + cw - fw, hy, fw, HEADER);
		count.bounds(title.right() + 8, hy + (HEADER - TextRole.SMALL.lineHeight()) / 2f + 1, Math.max(0, folder.x - 8 - title.right() - 8), TextRole.SMALL.lineHeight());

		float top = hy + HEADER + 10;
		float bottom = panel.bottom() - Tokens.PAD_PANEL;
		float galleryW = Math.round(Math.min(250, cw * 0.42f));
		columns = galleryW >= 200 ? 3 : 2;
		galleryBox.bounds(px, top, galleryW, bottom - top);
		gallery.bounds(px - 2, top - 2, galleryW + 4, bottom - top + 4);
		layoutTiles();
		empty.bounds(px, top, cw, bottom - top);

		float rx = px + galleryW + 12;
		float rw = px + cw - rx;
		float buttonsY = bottom - Tokens.H_CONTROL;
		float detailsH = TextRole.SUBTITLE.lineHeight() + TextRole.SMALL.lineHeight() * 2 + 4;
		// The preview card fills the column; the image is letterboxed inside it.
		float imageH = buttonsY - 8 - detailsH - 6 - top;
		preview.bounds(rx, top, rw, imageH);
		details.bounds(rx, preview.bottom() + 6, rw, detailsH);

		// Copy (the main action), Edit and Open on the left; Delete on its own at the right.
		float bx = rx;
		boolean roomy = rw >= 260;
		for (Button b : new Button[] {copy, edit, open}) {
			float bw = Math.max(roomy ? 64 : b == copy ? 48 : 0, b.prefWidth());
			b.bounds(bx, buttonsY, bw, Tokens.H_CONTROL);
			bx += bw + 6;
		}
		float dw = delete.prefWidth();
		delete.bounds(rx + rw - dw, buttonsY, dw, Tokens.H_CONTROL);
		updateSelection();
	}

	private void updateCount() {
		count.setText(files.size() + (files.size() == 1 ? " screenshot" : " screenshots"));
	}

	private void rebuildTiles() {
		for (Tile t : tiles) gallery.remove(t);
		tiles.clear();
		for (int i = 0; i < files.size(); i++) {
			Tile t = gallery.add(new Tile(files.get(i)));
			if (firstBuild) t.enter(Math.min(i * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS));
			tiles.add(t);
		}
		firstBuild = false;
		updateCount();
	}

	private void layoutTiles() {
		float x = galleryBox.x, w = galleryBox.w;
		float tw = (w - GAP * (columns - 1)) / columns;
		float th = Math.round(tw * 9 / 16f);
		for (int i = 0; i < tiles.size(); i++) {
			int col = i % columns, row = i / columns;
			tiles.get(i).bounds(x + col * (tw + GAP), galleryBox.y + row * (th + GAP), tw, th);
		}
		gallery.fitContent();
	}

	/** Shows or hides the preview side and its buttons for the selection. */
	private void updateSelection() {
		boolean any = selected != null;
		empty.visible = files.isEmpty();
		gallery.visible = !files.isEmpty();
		preview.visible = details.visible = copy.visible = edit.visible = open.visible = delete.visible = any;
		ShotLocations.Location loc = any ? ShotLocations.get(selected.getName()) : null;
		addWaypoint.visible = loc != null && !Modules.STREAMER.hidesCoords() && ShotLocations.here(loc);
		if (addWaypoint.visible) {
			float lw = addWaypoint.prefWidth();
			addWaypoint.bounds(details.right() - lw + 6, details.y + details.h - TextRole.SMALL.lineHeight() - 4, lw, TextRole.SMALL.lineHeight() + 6);
		}
	}

	private void choose(File f) {
		if (f == null || f.equals(selected)) return;
		selected = f;
		preview.swap();
		updateSelection();
		int i = files.indexOf(f);
		if (i >= 0 && i < tiles.size()) {
			Tile t = tiles.get(i);
			gallery.reveal(t.y - 2, t.bottom() + 2);
		}
	}

	// ------------------------------------------------------------------ actions

	private void openEditor() {
		if (selected == null) return;
		Sfx.transition();
		minecraft.gui.setScreen(new StudioEditorScreen(this, selected));
	}

	private void addWaypoint() {
		ShotLocations.Location loc = selected == null ? null : ShotLocations.get(selected.getName());
		if (loc == null) return;
		com.stellarclient.waypoints.Waypoints.add(minecraft, "Screenshot", loc.x(), loc.y(), loc.z());
		root.toast(Toast.success("Waypoint added", "\"Screenshot\" at " + loc.x() + ", " + loc.y() + ", " + loc.z()));
	}

	private void copy(File file) {
		if (file == null) return;
		Util.ioPool().execute(() -> {
			boolean ok = Screenshots.copy(file);
			minecraft.execute(() -> root.toast(ok ? Toast.success("Copied", "The screenshot is on your clipboard.")
				: Toast.error("Couldn't copy", "This system's clipboard doesn't take images.")));
		});
	}

	private void confirmDelete() {
		if (selected == null) return;
		File gone = selected;
		Modal.confirmDanger(root, "Delete screenshot?", gone.getName() + " will be deleted from your screenshots folder. You can't undo this.",
			"Delete", () -> delete(gone));
	}

	private void delete(File gone) {
		int index = files.indexOf(gone);
		if (!Screenshots.delete(gone)) {
			root.toast(Toast.error("Couldn't delete", gone.getName()));
			return;
		}
		ShotLocations.forget(gone.getName());
		thumbs.forget(gone);
		large.forget(gone);
		files = Screenshots.list();
		rebuildTiles();
		selected = files.isEmpty() ? null : files.get(Math.max(0, Math.min(index, files.size() - 1)));
		layoutTiles();
		preview.swap();
		updateSelection();
	}

	/** For tests: the screenshot shown in the preview. */
	public File testSelected() {
		return selected;
	}

	/** For tests: asks to delete the selected screenshot (the dialog stays open). */
	public void testConfirmDelete() {
		confirmDelete();
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!root.hasOverlay() && selected != null && !files.isEmpty()) {
			int i = files.indexOf(selected);
			int key = event.key();
			int next = key == InputConstants.KEY_RIGHT ? i + 1 : key == InputConstants.KEY_LEFT ? i - 1
				: key == InputConstants.KEY_DOWN ? i + columns : key == InputConstants.KEY_UP ? i - columns : -2;
			if (next != -2) {
				choose(files.get(Math.max(0, Math.min(files.size() - 1, next))));
				return true;
			}
			if (key == InputConstants.KEY_C && Ui.ctrl(event)) {
				copy(selected);
				return true;
			}
			if (key == InputConstants.KEY_DELETE) {
				confirmDelete();
				return true;
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		thumbs.close();
		large.close();
	}

	@Override
	public void onClose() {
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	// ------------------------------------------------------------------ drawing helpers

	/** Draws an image scaled to cover (crop) or fit (letterbox) a box. */
	private static void drawImage(GuiGraphicsExtractor g, Thumbnails.Thumb t, float x, float y, float w, float h, float r, boolean cover, int tint) {
		float ia = t.width() / (float) t.height();
		float ba = w / h;
		if (cover) {
			float u0 = 0, u1 = 1, v0 = 0, v1 = 1;
			if (ia > ba) {
				float f = ba / ia;
				u0 = (1 - f) / 2f;
				u1 = 1 - u0;
			} else {
				float f = ia / ba;
				v0 = (1 - f) / 2f;
				v1 = 1 - v0;
			}
			Paint.image(g, t.id(), x, y, w, h, r, u0, v0, u1, v1, tint);
		} else {
			float dw = ia > ba ? w : h * ia;
			float dh = ia > ba ? w / ia : h;
			Paint.image(g, t.id(), x + (w - dw) / 2f, y + (h - dh) / 2f, dw, dh, r, 0, 0, 1, 1, tint);
		}
	}

	/** One screenshot in the gallery: click to preview, double-click to edit. */
	private final class Tile extends Node {
		final File file;
		private long lastClick;

		Tile(File file) {
			this.file = file;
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
			long now = System.currentTimeMillis();
			boolean twice = now - lastClick < 350 && file.equals(selected);
			lastClick = now;
			if (twice) {
				openEditor();
				return;
			}
			if (!file.equals(selected)) Sfx.click();
			choose(file);
		}

		@Override
		protected void draw(Ctx c) {
			boolean sel = file.equals(selected);
			float hv = hoverAmount();
			float r = Tokens.R_CONTROL;
			Paint.rect(c.g, x, y, w, h, r, Tokens.RAISED);
			Thumbnails.Thumb t = thumbs.get(file);
			if (t != null) {
				int shade = Math.round(200 + 55 * Math.max(hv, sel ? 1 : 0));
				drawImage(c.g, t, x, y, w, h, r, true, 0xFF000000 | shade << 16 | shade << 8 | shade);
			} else {
				Icons.drawCentered(c.g, "images", Icons.Weight.BOLD, x + w / 2f, y + h / 2f, Tokens.ICON_MD, Tokens.TEXT_FAINT);
			}
			if (sel) {
				Paint.outline(c.g, x - 1, y - 1, w + 2, h + 2, r + 1, 1.5f, Tokens.accent());
			} else if (hv > 0.01f) {
				Paint.outline(c.g, x, y, w, h, r, 1, Theme.withAlpha(0xFFFFFF, Math.round(0x50 * hv)));
			}
		}
	}

	/** The selected screenshot, large, letterboxed on a dark card. */
	private final class Preview extends Node {
		private final Tween fade = new Tween(1);

		void swap() {
			fade.from(0.35f, 1, Tokens.PAGE_MS, Ease.OUT_CUBIC);
		}

		@Override
		protected void draw(Ctx c) {
			if (selected == null) return;
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.SURFACE);
			Thumbnails.Thumb t = large.get(selected);
			if (t == null) t = thumbs.get(selected);
			if (t != null) {
				Paint.pushAlpha(fade.update(c.dt));
				drawImage(c.g, t, x, y, w, h, Tokens.R_CONTROL, false, 0xFFFFFFFF);
				Paint.popAlpha();
			} else {
				Text.drawCentered(c.g, TextRole.SMALL, "Loading...", x + w / 2f, y + h / 2f, Tokens.TEXT_FAINT);
			}
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
		}
	}

	/** Name, date and size, and where it was taken. */
	private final class Details extends Node {
		@Override
		protected void draw(Ctx c) {
			if (selected == null) return;
			float ty = y;
			Text.drawEllipsized(c.g, TextRole.SUBTITLE, selected.getName(), x, ty + TextRole.SUBTITLE.lineHeight() / 2f, w, Tokens.TEXT);
			ty += TextRole.SUBTITLE.lineHeight() + 2;
			String meta = DATE.format(new Date(selected.lastModified())) + "  ·  " + Math.max(1, selected.length() / 1024) + " KB";
			Text.drawEllipsized(c.g, TextRole.SMALL, meta, x, ty + TextRole.SMALL.lineHeight() / 2f, w, Tokens.TEXT_LABEL);
			ty += TextRole.SMALL.lineHeight() + 2;
			ShotLocations.Location loc = ShotLocations.get(selected.getName());
			if (loc != null) {
				boolean hidden = Modules.STREAMER.hidesCoords();
				String where = (hidden ? "Hidden" : loc.x() + ", " + loc.y() + ", " + loc.z()) + "  ·  " + loc.dimensionName();
				float mid = ty + TextRole.SMALL.lineHeight() / 2f;
				Icons.draw(c.g, "map-pin", Icons.Weight.FILL, x, mid - Tokens.ICON_SM / 2f, Tokens.ICON_SM, Tokens.TEXT_MUTED);
				float maxW = (addWaypoint.visible ? addWaypoint.x - 6 : x + w) - x - Tokens.ICON_SM - 3;
				Text.drawEllipsized(c.g, TextRole.SMALL, where, x + Tokens.ICON_SM + 3, mid, maxW, Tokens.TEXT_MUTED);
			}
		}
	}

	/** Shown when the folder has no screenshots. */
	private final class EmptyState extends Node {
		@Override
		protected void draw(Ctx c) {
			if (!files.isEmpty()) return;
			float cx = x + w / 2f, cy = y + h / 2f;
			Paint.circle(c.g, cx, cy - 18, 15, Tokens.RAISED);
			Icons.drawCentered(c.g, "images", Icons.Weight.FILL, cx, cy - 18, Tokens.ICON_LG, Tokens.TEXT_MUTED);
			Text.drawCentered(c.g, TextRole.SUBTITLE, "No screenshots yet", cx, cy + 6, Tokens.TEXT);
			String key = minecraft.options.keyScreenshot.getTranslatedKeyMessage().getString();
			Text.drawCentered(c.g, TextRole.SMALL, "Press " + key + " in game to take one.", cx, cy + 18, Tokens.TEXT_LABEL);
		}
	}
}
