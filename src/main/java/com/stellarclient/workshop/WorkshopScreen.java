package com.stellarclient.workshop;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.Starfield;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.social.SocialClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Stellar Workshop: browse what other players share, install it in one click, or share your own. */
public class WorkshopScreen extends Screen {
	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private enum Field { NONE, SEARCH, NAME, DESCRIPTION }

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();
	private Workshop.Kind kind = Workshop.Kind.HUD;
	private boolean newest;
	private boolean mine;
	private boolean sharing;
	private Field focus = Field.NONE;
	private String search = "";
	private String shareName = "";
	private String shareDescription = "";
	private int scroll;
	private int maxScroll;
	private boolean requested;

	public WorkshopScreen(Screen parent) {
		super(Component.literal("Stellar Workshop"));
		this.parent = parent;
	}

	public WorkshopScreen kind(Workshop.Kind kind) {
		this.kind = kind;
		return this;
	}

	private void refresh() {
		scroll = 0;
		requested = SocialClient.online();
		Workshop.list(kind, newest, search, mine);
	}

	@Override
	protected void init() {
		refresh();
	}

	@Override
	public void tick() {
		// Ask again once Stellar Social connects.
		if (!requested && SocialClient.online()) refresh();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);
		int pw = Math.min(width - 24, 520);
		int ph = Math.min(height - 16, 300);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));
		int cx = px + 12;
		int cw = pw - 24;
		button(g, mx, my, cx, py + 9, 40, 14, "‹ Back", false, this::onClose);
		g.text(font, "✦ Stellar Workshop", cx + 48, py + 12, Theme.TEXT, true);
		boolean online = SocialClient.online();
		if (online) button(g, mx, my, cx + cw - 90, py + 9, 90, 14, "Share yours", true, () -> {
			sharing = true;
			focus = Field.NAME;
		});

		// Kinds, sort and search.
		int y = py + 30;
		int tx = cx;
		for (Workshop.Kind k : Workshop.Kind.values()) {
			int w = font.width(k.displayName) + 10;
			button(g, mx, my, tx, y, w, 16, k.displayName, k == kind, () -> {
				kind = k;
				refresh();
			});
			tx += w + 4;
		}
		int bx = tx + 4;
		button(g, mx, my, bx, y, 52, 16, newest ? "Newest" : "Popular", false, () -> {
			newest = !newest;
			refresh();
		});
		button(g, mx, my, bx + 56, y, 34, 16, mine ? "Mine" : "All", mine, () -> {
			mine = !mine;
			refresh();
		});
		int sx = bx + 94;
		int sw = Math.max(40, cx + cw - sx);
		field(g, sx, y, sw, search, "Search", Field.SEARCH);

		int top = y + 24;
		int listH = py + ph - 10 - top;
		if (!online) {
			g.centeredText(font, "Stellar Social is offline.", px + pw / 2, top + listH / 2 - 10, Theme.TEXT_DIM);
			g.centeredText(font, "The Workshop needs it to browse and share.", px + pw / 2, top + listH / 2 + 2, Theme.TEXT_FAINT);
		} else if (Workshop.items.isEmpty()) {
			g.centeredText(font, Workshop.loading ? "Loading…" : mine ? "You haven't shared any " + kind.displayName.toLowerCase() + " yet."
				: "Nothing here yet. Be the first to share one!", px + pw / 2, top + listH / 2 - 4, Theme.TEXT_FAINT);
		} else {
			drawItems(g, mx, my, cx, top, cw, listH);
		}
		if (!Workshop.status.isEmpty()) g.text(font, Workshop.status, cx, py + ph - 9, Theme.CYAN, false);
		if (sharing) drawShare(g, mx, my);
		com.stellarclient.gui.ClickFx.draw(g);
	}

	private void drawItems(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		int gap = 6, cardH = 46;
		int cardW = (w - gap) / 2;
		List<Workshop.Item> items = Workshop.items;
		int rows = (items.size() + 1) / 2;
		maxScroll = Math.max(0, rows * (cardH + gap) - gap - h);
		scroll = Math.max(0, Math.min(scroll, maxScroll));
		g.enableScissor(x, y, x + w, y + h);
		for (int i = 0; i < items.size(); i++) {
			Workshop.Item item = items.get(i);
			int ix = x + (i % 2) * (cardW + gap), iy = y + (i / 2) * (cardH + gap) - scroll;
			if (iy + cardH < y || iy > y + h) continue;
			boolean visible = iy >= y && iy + cardH <= y + h;
			Theme.rounded(g, ix, iy, cardW, cardH, 2, 0x55000000);
			g.text(font, Ui.ellipsize(font, item.name(), cardW - 90), ix + 7, iy + 6, Theme.TEXT, false);
			g.text(font, Ui.ellipsize(font, "by " + item.author(), 80), ix + cardW - 7 - Math.min(80, font.width("by " + item.author())), iy + 6, Theme.TEXT_FAINT, false);
			g.text(font, Ui.ellipsize(font, item.description().isEmpty() ? "No description." : item.description(), cardW - 14), ix + 7, iy + 18,
				Theme.TEXT_DIM, false);
			String heart = (item.liked() ? "❤ " : "♡ ") + item.likes();
			int heartW = font.width(heart) + 10;
			int by = iy + cardH - 17;
			if (visible) {
				button(g, mx, my, ix + 6, by, heartW, 13, heart, item.liked(), () -> Workshop.like(item));
			}
			g.text(font, "⬇ " + item.downloads(), ix + 12 + heartW, by + 3, Theme.TEXT_FAINT, false);
			if (visible) {
				if (item.mine()) button(g, mx, my, ix + cardW - 112, by, 50, 13, "Delete", false, () -> Workshop.delete(item));
				button(g, mx, my, ix + cardW - 58, by, 52, 13, "Install", true, () -> Workshop.install(item));
			}
		}
		g.disableScissor();
	}

	private void drawShare(GuiGraphicsExtractor g, int mx, int my) {
		hits.clear(); // the share panel is modal
		g.fill(0, 0, width, height, 0x99000000);
		int w = Math.min(width - 40, 300), h = 132;
		int x = (width - w) / 2, y = (height - h) / 2;
		Theme.rounded(g, x, y, w, h, 3, 0xF0141420);
		g.outline(x, y, w, h, Theme.withAlpha(Theme.PRIMARY, 0x66));
		g.text(font, "Share your " + switch (kind) {
			case HUD -> "HUD layout";
			case CROSSHAIR -> "crosshair";
			case THEME -> "theme";
			case CONFIG -> "whole config";
		}, x + 10, y + 9, Theme.TEXT, false);
		g.text(font, Ui.ellipsize(font, "Shares what you're using right now. Anyone can install it.", w - 20), x + 10, y + 21, Theme.TEXT_FAINT, false);
		field(g, x + 10, y + 36, w - 20, shareName, "Name", Field.NAME);
		field(g, x + 10, y + 58, w - 20, shareDescription, "Short description (optional)", Field.DESCRIPTION);
		int bw = (w - 26) / 2;
		button(g, mx, my, x + 10, y + h - 26, bw, 16, "Cancel", false, () -> sharing = false);
		button(g, mx, my, x + 16 + bw, y + h - 26, bw, 16, "Share", true, this::share);
	}

	private void share() {
		if (shareName.isBlank()) {
			focus = Field.NAME;
			return;
		}
		Workshop.publish(kind, shareName.trim(), shareDescription.trim());
		sharing = false;
		shareName = "";
		shareDescription = "";
		focus = Field.NONE;
	}

	private void field(GuiGraphicsExtractor g, int x, int y, int w, String text, String placeholder, Field which) {
		boolean focused = focus == which;
		Theme.rounded(g, x, y, w, 16, 2, 0x66000000);
		g.outline(x, y, w, 16, focused ? Theme.withAlpha(Theme.PRIMARY, 0x99) : 0x1FFFFFFF);
		boolean caret = focused && (System.currentTimeMillis() / 500) % 2 == 0;
		String shown = text.isEmpty() && !focused ? placeholder : text;
		String clipped = shown;
		if (text.isEmpty() && !focused) clipped = Ui.ellipsize(font, placeholder, w - 10);
		else while (font.width(clipped + "_") > w - 10 && !clipped.isEmpty()) clipped = clipped.substring(1);
		g.text(font, clipped + (caret ? "_" : ""), x + 5, y + 4, text.isEmpty() && !focused ? Theme.TEXT_FAINT : Theme.TEXT, false);
		hits.add(new Hit(x, y, w, 16, () -> focus = which));
	}

	private String text() {
		return switch (focus) {
			case SEARCH -> search;
			case NAME -> shareName;
			case DESCRIPTION -> shareDescription;
			default -> null;
		};
	}

	private void setText(String value) {
		switch (focus) {
			case SEARCH -> search = value;
			case NAME -> shareName = value;
			case DESCRIPTION -> shareDescription = value;
			default -> {
			}
		}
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
		if (!sharing) focus = Field.NONE;
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		scroll = (int) Math.max(0, Math.min(maxScroll, scroll - scrollY * 26));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		String text = text();
		if (text != null) {
			if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
				if (focus == Field.SEARCH) refresh();
				else share();
				return true;
			}
			if (event.key() == InputConstants.KEY_BACKSPACE && !text.isEmpty()) {
				setText(Ui.ctrl(event) ? "" : text.substring(0, text.length() - 1));
				return true;
			}
			if (event.key() == InputConstants.KEY_TAB && sharing) {
				focus = focus == Field.NAME ? Field.DESCRIPTION : Field.NAME;
				return true;
			}
		}
		if (event.key() == InputConstants.KEY_ESCAPE && sharing) {
			sharing = false;
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		String text = text();
		if (text != null && event.isAllowedChatCharacter()) {
			int max = focus == Field.DESCRIPTION ? 120 : focus == Field.NAME ? 32 : 40;
			if (text.length() < max) setText(text + event.codepointAsString());
			return true;
		}
		return super.charTyped(event);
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
