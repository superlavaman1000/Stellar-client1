package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.Presets;
import com.stellarclient.config.Profiles;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Stellar Profiles and PvP presets: save, switch and auto-link whole client setups. */
public class ProfilesScreen extends Screen {
	private static final int ROW_H = 30;

	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();
	private boolean presetsTab;
	private String name = "";
	private String toast;
	private long toastAt;
	private double scroll;
	private int maxScroll;
	private List<Profiles.Profile> profiles = Profiles.list();

	public ProfilesScreen(Screen parent) {
		super(Component.literal("Stellar Profiles"));
		this.parent = parent;
	}

	private void flash(String message) {
		toast = message;
		toastAt = System.currentTimeMillis();
		profiles = Profiles.list();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);

		int pw = Math.min(width - 24, 440);
		int ph = Math.min(height - 24, 300);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));

		// Header: back, title, tabs.
		int cx = px + 12;
		int cw = pw - 24;
		button(g, mx, my, cx, py + 9, 40, 14, "‹ Back", false, this::onClose);
		g.text(font, "Profiles", cx + 48, py + 12, Theme.TEXT, true);
		int tabW = 64;
		tab(g, mx, my, cx + cw - tabW * 2 - 4, py + 8, tabW, "My profiles", !presetsTab, () -> {
			presetsTab = false;
			scroll = 0;
		});
		tab(g, mx, my, cx + cw - tabW, py + 8, tabW, "PvP presets", presetsTab, () -> {
			presetsTab = true;
			scroll = 0;
		});

		if (presetsTab) drawPresets(g, mx, my, cx, py + 32, cw, ph - 40);
		else drawProfiles(g, mx, my, cx, py + 32, cw, ph - 40);

		if (toast != null && System.currentTimeMillis() - toastAt < 2200) {
			int tw = font.width(toast) + 16;
			Theme.rounded(g, (width - tw) / 2, py + ph - 24, tw, 16, 2, Theme.withAlpha(Theme.PRIMARY, 0xE6));
			g.centeredText(font, toast, width / 2, py + ph - 20, Theme.TEXT);
		}
		ClickFx.draw(g);
	}

	private void drawProfiles(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		String here = Profiles.currentKey(minecraft);
		String hereLabel = here == null ? null : here.equals(Profiles.SINGLEPLAYER) ? "singleplayer" : here;

		// New profile: type a name, then save.
		int bw = font.width("Save current setup") + 16;
		int fw = w - bw - 6;
		Theme.rounded(g, x, y, fw, 18, 2, 0x80000000);
		g.outline(x, y, fw, 18, name.isEmpty() ? 0x1FFFFFFF : Theme.withAlpha(Theme.PRIMARY, 0x80));
		boolean caret = (System.currentTimeMillis() / 500) % 2 == 0;
		g.text(font, name.isEmpty() ? "Type a profile name…" : name + (caret ? "_" : ""), x + 6, y + 5, name.isEmpty() ? Theme.TEXT_FAINT : Theme.TEXT, false);
		button(g, mx, my, x + fw + 6, y, bw, 18, "Save current setup", true, () -> {
			String n = name.isBlank() ? "Profile " + (profiles.size() + 1) : name.trim();
			Profiles.saveCurrent(n);
			name = "";
			flash("Saved " + n);
		});

		int listTop = y + 26;
		int listH = h - 26 - 22;
		if (profiles.isEmpty()) {
			g.centeredText(font, "No profiles yet. Name your current setup and save it.", x + w / 2, listTop + 20, Theme.TEXT_FAINT);
			g.centeredText(font, "Link a profile to a server and it switches on when you join.", x + w / 2, listTop + 34, Theme.TEXT_FAINT);
			return;
		}
		maxScroll = Math.max(0, profiles.size() * (ROW_H + 4) - listH);
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		g.enableScissor(x - 2, listTop, x + w + 2, listTop + listH);
		int ry = listTop - (int) scroll;
		for (Profiles.Profile p : profiles) {
			boolean active = p.name().equals(Profiles.active());
			Theme.rounded(g, x, ry, w, ROW_H, 2, active ? Theme.withAlpha(Theme.PRIMARY, 0x30) : 0xE0161624);
			if (active) g.fill(x, ry + 4, x + 1, ry + ROW_H - 4, Theme.LAVENDER);
			g.text(font, Ui.ellipsize(font, p.name(), w / 2 - 20), x + 8, ry + 6, Theme.TEXT, false);
			String sub = p.servers().isEmpty() ? (active ? "Active" : "Not linked to a server")
				: (active ? "Active · " : "") + "Auto: " + String.join(", ", p.servers());
			g.text(font, Ui.ellipsize(font, sub, w / 2 - 10), x + 8, ry + 17, Theme.TEXT_FAINT, false);

			boolean visible = ry + ROW_H > listTop && ry < listTop + listH;
			int bx = x + w - 6;
			bx = rowButton(g, mx, my, bx, ry + 7, "✕", visible, () -> {
				Profiles.delete(p.name());
				flash("Deleted " + p.name());
			});
			if (here != null) {
				boolean linked = p.linkedTo(here);
				bx = rowButton(g, mx, my, bx, ry + 7, linked ? "Unlink here" : "Link here", visible, () -> {
					Profiles.toggleLink(p.name(), here);
					flash((linked ? "Unlinked from " : "Linked to ") + hereLabel);
				});
			}
			bx = rowButton(g, mx, my, bx, ry + 7, "Save", visible, () -> {
				Profiles.saveCurrent(p.name());
				flash("Saved " + p.name());
			});
			if (!active) {
				rowButton(g, mx, my, bx, ry + 7, "Load", visible, () -> {
					Profiles.load(p.name());
					flash("Loaded " + p.name());
				});
			}
			ry += ROW_H + 4;
		}
		g.disableScissor();
	}

	private void drawPresets(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		g.text(font, "Presets turn on the HUD and PvP features for a game mode. Save a profile first to keep your layout.",
			x, y, Theme.TEXT_FAINT, false);
		int top = y + 14;
		int areaH = h - 14 - 22;
		int cols = 2;
		int gap = 6;
		int cardW = (w - gap) / cols;
		int cardH = 34;
		int rows = (Presets.ALL.size() + 1) / cols;
		maxScroll = Math.max(0, rows * (cardH + gap) - areaH);
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		g.enableScissor(x - 2, top, x + w + 2, top + areaH);
		for (int i = 0; i < Presets.ALL.size(); i++) {
			Presets.Preset preset = Presets.ALL.get(i);
			int cx = x + (i % cols) * (cardW + gap);
			int cy = top + (i / cols) * (cardH + gap) - (int) scroll;
			boolean visible = cy + cardH > top && cy < top + areaH;
			boolean hover = visible && my >= top && my < top + areaH && Ui.inside(mx, my, cx, cy, cardW, cardH);
			Theme.rounded(g, cx, cy, cardW, cardH, 2, hover ? 0xF0202034 : 0xE0161624);
			g.text(font, preset.name(), cx + 8, cy + 6, Theme.TEXT, false);
			g.text(font, Ui.ellipsize(font, preset.description(), cardW - 14), cx + 8, cy + 19, Theme.TEXT_FAINT, false);
			if (visible) {
				int clipTop = Math.max(cy, top);
				int clipBottom = Math.min(cy + cardH, top + areaH);
				hits.add(new Hit(cx, clipTop, cardW, clipBottom - clipTop, () -> {
					Profiles.applyPreset(preset);
					flash(preset.name() + " applied");
				}));
			}
		}
		g.disableScissor();
	}

	/** A small button laid out right-to-left; returns the x where the next one should end. */
	private int rowButton(GuiGraphicsExtractor g, int mx, int my, int right, int y, String label, boolean clickable, Runnable action) {
		int bw = font.width(label) + 12;
		int bx = right - bw;
		boolean hover = clickable && Ui.inside(mx, my, bx, y, bw, 16);
		Theme.rounded(g, bx, y, bw, 16, 2, hover ? 0x33FFFFFF : 0x1AFFFFFF);
		g.centeredText(font, label, bx + bw / 2, y + 4, hover ? Theme.TEXT : Theme.TEXT_DIM);
		if (clickable) hits.add(new Hit(bx, y, bw, 16, action));
		return bx - 4;
	}

	private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, boolean primary, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, h);
		int color = primary ? (hover ? Theme.PRIMARY_HOVER : Theme.PRIMARY) : (hover ? 0x33FFFFFF : 0);
		if (color != 0) Theme.rounded(g, x, y, w, h, 2, color);
		g.centeredText(font, label, x + w / 2, y + (h - 8) / 2, primary || hover ? Theme.TEXT : Theme.TEXT_DIM);
		hits.add(new Hit(x, y, w, h, action));
	}

	private void tab(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String label, boolean selected, Runnable action) {
		boolean hover = Ui.inside(mx, my, x, y, w, 16);
		Theme.rounded(g, x, y, w, 16, 2, selected ? Theme.withAlpha(Theme.PRIMARY, 0x55) : hover ? 0x1AFFFFFF : 0);
		g.centeredText(font, label, x + w / 2, y + 4, selected ? Theme.TEXT : Theme.TEXT_DIM);
		hits.add(new Hit(x, y, w, 16, action));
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
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		scroll = Math.max(0, Math.min(maxScroll, scroll - scrollY * 18));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!presetsTab && event.key() == InputConstants.KEY_BACKSPACE && !name.isEmpty()) {
			name = Ui.ctrl(event) ? "" : name.substring(0, name.length() - 1);
			return true;
		}
		if (!presetsTab && event.key() == InputConstants.KEY_RETURN && !name.isBlank()) {
			Profiles.saveCurrent(name.trim());
			flash("Saved " + name.trim());
			name = "";
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (!presetsTab && event.isAllowedChatCharacter() && name.length() < 24) {
			name += event.codepointAsString();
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
