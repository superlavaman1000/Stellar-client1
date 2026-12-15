package com.stellarclient.studio;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.Starfield;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.social.Notifications;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Stellar Studio: a gallery of your screenshots with a large preview, copy to clipboard, open and delete. */
public class StudioScreen extends Screen {
	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private static final SimpleDateFormat DATE = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.ROOT);
	private static final int COLUMNS = 3;

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();
	private final Thumbnails thumbs = new Thumbnails("thumb", 192);
	private final Thumbnails large = new Thumbnails("view", 720);
	private List<File> files = List.of();
	private File selected;
	private int scroll;
	private int maxScroll;
	private long deleteArmedAt;
	private String status = "";
	private long statusAt;

	public StudioScreen(Screen parent) {
		super(Component.literal("Stellar Studio"));
		this.parent = parent;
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

	@Override
	protected void init() {
		thumbs.reopen();
		large.reopen();
		files = Screenshots.list();
		if (selected == null || !files.contains(selected)) selected = files.isEmpty() ? null : files.getFirst();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);

		int pw = Math.min(width - 24, 560);
		int ph = Math.min(height - 24, 320);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));

		int cx = px + 12;
		int cw = pw - 24;
		button(g, mx, my, cx, py + 9, 40, 14, "‹ Back", false, this::onClose);
		g.text(font, "✦ Stellar Studio", cx + 48, py + 12, Theme.TEXT, true);
		String count = files.size() + (files.size() == 1 ? " screenshot" : " screenshots");
		g.text(font, count, cx + 48 + font.width("✦ Stellar Studio") + 8, py + 12, Theme.TEXT_FAINT, false);
		button(g, mx, my, cx + cw - 70, py + 9, 70, 14, "Open folder", false, Screenshots::openFolder);

		int top = py + 30;
		int galleryW = Math.min(250, cw / 2 - 4);
		drawGallery(g, mx, my, cx, top, galleryW, ph - 38);
		drawPreview(g, mx, my, cx + galleryW + 10, top, cw - galleryW - 10, ph - 38);
		com.stellarclient.gui.ClickFx.draw(g);
	}

	private void drawGallery(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		Theme.rounded(g, x, y, w, h, 2, 0x50000000);
		if (files.isEmpty()) {
			g.centeredText(font, "No screenshots yet.", x + w / 2, y + h / 2 - 10, Theme.TEXT_DIM);
			String key = minecraft.options.keyScreenshot.getTranslatedKeyMessage().getString();
			g.centeredText(font, "Press " + key + " in game to take one.", x + w / 2, y + h / 2 + 2, Theme.TEXT_FAINT);
			return;
		}
		int gap = 4;
		int tw = (w - 8 - gap * (COLUMNS - 1)) / COLUMNS;
		int th = tw * 9 / 16;
		int rows = (files.size() + COLUMNS - 1) / COLUMNS;
		maxScroll = Math.max(0, rows * (th + gap) - (h - 8));
		scroll = Math.max(0, Math.min(scroll, maxScroll));
		g.enableScissor(x, y + 2, x + w, y + h - 2);
		for (int i = 0; i < files.size(); i++) {
			int tx = x + 4 + (i % COLUMNS) * (tw + gap);
			int ty = y + 4 + (i / COLUMNS) * (th + gap) - scroll;
			if (ty + th < y || ty > y + h) continue;
			File f = files.get(i);
			boolean sel = f.equals(selected);
			boolean hover = Ui.inside(mx, my, tx, ty, tw, th) && my >= y && my < y + h;
			g.fill(tx - 1, ty - 1, tx + tw + 1, ty + th + 1, sel ? Theme.PRIMARY : hover ? 0x66FFFFFF : 0x22FFFFFF);
			drawImage(g, thumbs.get(f), tx, ty, tw, th);
			if (ty + th > y && ty < y + h) hits.add(new Hit(tx, Math.max(ty, y), tw, Math.min(ty + th, y + h) - Math.max(ty, y), () -> {
				selected = f;
				deleteArmedAt = 0;
			}));
		}
		g.disableScissor();
		if (maxScroll > 0) {
			int barH = Math.max(12, (h - 4) * (h - 8) / (h - 8 + maxScroll));
			int barY = y + 2 + (int) ((h - 4 - barH) * (scroll / (double) maxScroll));
			g.fill(x + w - 3, barY, x + w - 1, barY + barH, 0x66FFFFFF);
		}
	}

	/** Draws an image letterboxed into the box, or a loading placeholder. */
	private void drawImage(GuiGraphicsExtractor g, Thumbnails.Thumb t, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, 0xFF101018);
		if (t == null) {
			g.centeredText(font, "…", x + w / 2, y + h / 2 - 4, Theme.TEXT_FAINT);
			return;
		}
		double s = Math.min(w / (double) t.width(), h / (double) t.height());
		int dw = (int) (t.width() * s), dh = (int) (t.height() * s);
		int dx = x + (w - dw) / 2, dy = y + (h - dh) / 2;
		g.blit(RenderPipelines.GUI_TEXTURED, t.id(), dx, dy, 0, 0, dw, dh, t.width(), t.height(), t.width(), t.height());
	}

	private void drawPreview(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		if (selected == null) return;
		int ih = Math.min(h - 70, w * 9 / 16);
		drawImage(g, large.get(selected), x, y, w, ih);
		int ty = y + ih + 6;
		g.text(font, Ui.ellipsize(font, selected.getName(), w), x, ty, Theme.TEXT, false);
		String meta = DATE.format(new Date(selected.lastModified())) + "  ·  " + Math.max(1, selected.length() / 1024) + " KB";
		g.text(font, Ui.ellipsize(font, meta, w), x, ty + 11, Theme.TEXT_FAINT, false);
		ShotLocations.Location loc = ShotLocations.get(selected.getName());
		if (loc != null) {
			boolean hidden = com.stellarclient.module.Modules.STREAMER.hidesCoords();
			String where = "⚑ " + (hidden ? "Hidden" : loc.x() + ", " + loc.y() + ", " + loc.z()) + "  ·  " + loc.dimensionName();
			boolean canMark = !hidden && ShotLocations.here(loc);
			boolean hover = canMark && Ui.inside(mx, my, x, ty + 21, Math.min(w, font.width(where)), 10);
			String text = canMark ? where + (hover ? "  · add waypoint" : "") : where;
			g.text(font, Ui.ellipsize(font, text, w), x, ty + 22, hover ? Theme.CYAN : Theme.TEXT_DIM, false);
			if (canMark) {
				hits.add(new Hit(x, ty + 21, Math.min(w, font.width(where)), 10, () -> {
					com.stellarclient.waypoints.Waypoints.add(minecraft, "Screenshot", loc.x(), loc.y(), loc.z());
					status = "Waypoint added";
					statusAt = System.currentTimeMillis();
				}));
			}
		}

		int by = y + h - 18;
		int bw = (w - 16) / 5;
		File editing = selected;
		button(g, mx, my, x, by, bw, 16, "Copy", true, () -> copy(selected));
		button(g, mx, my, x + bw + 4, by, bw, 16, "Edit", false, () -> minecraft.gui.setScreen(new StudioEditorScreen(this, editing)));
		button(g, mx, my, x + (bw + 4) * 2, by, bw, 16, "Open", false, () -> Screenshots.open(selected));
		button(g, mx, my, x + (bw + 4) * 3, by, bw, 16, "Show", false, Screenshots::openFolder);
		boolean armed = System.currentTimeMillis() - deleteArmedAt < 3000;
		button(g, mx, my, x + (bw + 4) * 4, by, w - (bw + 4) * 4, 16, armed ? "Sure?" : "Delete", false, this::delete);
		if (!status.isEmpty() && System.currentTimeMillis() - statusAt < 3000) {
			g.text(font, status, x, by - 12, Theme.CYAN, false);
		}
	}

	private void copy(File file) {
		status = "Copying…";
		statusAt = System.currentTimeMillis();
		Util.ioPool().execute(() -> {
			boolean ok = Screenshots.copy(file);
			minecraft.execute(() -> {
				status = ok ? "Copied to clipboard" : "Couldn't copy on this system";
				statusAt = System.currentTimeMillis();
			});
		});
	}

	private void delete() {
		if (System.currentTimeMillis() - deleteArmedAt > 3000) {
			deleteArmedAt = System.currentTimeMillis();
			return;
		}
		deleteArmedAt = 0;
		File gone = selected;
		int index = files.indexOf(gone);
		if (!Screenshots.delete(gone)) {
			Notifications.toast("Stellar Studio", "Couldn't delete " + gone.getName() + ".", Theme.BAD);
			return;
		}
		ShotLocations.forget(gone.getName());
		thumbs.forget(gone);
		large.forget(gone);
		files = Screenshots.list();
		selected = files.isEmpty() ? null : files.get(Math.min(index, files.size() - 1));
	}

	private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, boolean primary, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, h);
		int color = primary ? (hover ? Theme.PRIMARY_HOVER : Theme.PRIMARY) : (hover ? 0x33FFFFFF : 0x1AFFFFFF);
		Theme.rounded(g, x, y, w, h, 2, color);
		g.centeredText(font, label, x + w / 2, y + (h - 8) / 2, primary || hover ? Theme.TEXT : Theme.TEXT_DIM);
		hits.add(new Hit(x, y, w, h, action));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (Ui.inside(event.x(), event.y(), hit.x(), hit.y(), hit.w(), hit.h())) {
				hit.action().run();
				Ui.click();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		scroll = (int) Math.max(0, Math.min(maxScroll, scroll - scrollY * 24));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (selected != null && !files.isEmpty()) {
			int i = files.indexOf(selected);
			int key = event.key();
			int next = key == InputConstants.KEY_RIGHT ? i + 1 : key == InputConstants.KEY_LEFT ? i - 1
				: key == InputConstants.KEY_DOWN ? i + COLUMNS : key == InputConstants.KEY_UP ? i - COLUMNS : -2;
			if (next != -2) {
				selected = files.get(Math.max(0, Math.min(files.size() - 1, next)));
				return true;
			}
			if (key == InputConstants.KEY_C && Ui.ctrl(event)) {
				copy(selected);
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
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
