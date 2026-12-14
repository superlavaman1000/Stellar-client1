package com.stellarclient.practice;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.Starfield;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Stellar Practice: pick a kit, a bot and an arena, then fight. */
public class PracticeScreen extends Screen {
	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	/** A color for each arena's swatch. */
	private static final int[] ARENA_COLORS = {0xFF9CA3AF, 0xFFE3C78A, 0xFF5A8F3C, 0xFFE8F4FF, 0xFF8B2E2E, 0xFFDCDCA0};

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();

	public PracticeScreen(Screen parent) {
		super(Component.literal("Stellar Practice"));
		this.parent = parent;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);
		PracticeModule m = Modules.PRACTICE;

		int pw = Math.min(width - 24, 470);
		int ph = Math.min(height - 16, 218);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));
		int cx = px + 12;
		int cw = pw - 24;
		button(g, mx, my, cx, py + 9, 40, 14, "‹ Back", false, this::onClose);
		g.text(font, "⚔ Stellar Practice", cx + 48, py + 12, Theme.TEXT, true);
		boolean here = PracticeWorld.inPracticeWorld(minecraft);
		if (!here) {
			int nx = cx + 48 + font.width("⚔ Stellar Practice") + 10;
			g.text(font, Ui.ellipsize(font, "Runs in its own world, so your inventory stays safe.", cx + cw - nx), nx, py + 12, Theme.TEXT_FAINT, false);
		}

		// Kits.
		int y = py + 30;
		g.text(font, "Kit", cx, y, Theme.TEXT_DIM, false);
		PracticeKit[] kits = PracticeKit.values();
		int kw = (cw - 8) / 3, kh = 26;
		for (int i = 0; i < kits.length; i++) {
			PracticeKit k = kits[i];
			int kx = cx + (i % 3) * (kw + 4), ky = y + 10 + (i / 3) * (kh + 4);
			boolean sel = m.kit.get().equals(k.displayName);
			boolean hover = Ui.inside(mx, my, kx, ky, kw, kh);
			Theme.rounded(g, kx, ky, kw, kh, 2, sel ? Theme.withAlpha(Theme.PRIMARY, 0x66) : hover ? 0x33FFFFFF : 0x1AFFFFFF);
			if (sel) g.outline(kx, ky, kw, kh, Theme.PRIMARY);
			g.text(font, k.displayName, kx + 6, ky + 4, Theme.TEXT, false);
			g.text(font, Ui.ellipsize(font, k.description, kw - 12), kx + 6, ky + 15, Theme.TEXT_FAINT, false);
			hits.add(new Hit(kx, ky, kw, kh, () -> m.kit.set(k.displayName)));
		}

		// Bot difficulty.
		y += 10 + 2 * (kh + 4) + 2;
		g.text(font, "Bot", cx, y, Theme.TEXT_DIM, false);
		BotDifficulty[] diffs = BotDifficulty.values();
		int dw = (cw - 12) / 4;
		for (int i = 0; i < diffs.length; i++) {
			BotDifficulty d = diffs[i];
			button(g, mx, my, cx + i * (dw + 4), y + 10, dw, 16, d.displayName, m.difficulty.get().equals(d.displayName), () -> m.difficulty.set(d.displayName));
		}
		g.text(font, Ui.ellipsize(font, BotDifficulty.byName(m.difficulty.get()).description, cw), cx, y + 29, Theme.TEXT_FAINT, false);

		// Arenas.
		y += 42;
		g.text(font, "Arena", cx, y, Theme.TEXT_DIM, false);
		PracticeArena[] arenas = PracticeArena.values();
		int aw = (cw - 20) / 6;
		for (int i = 0; i < arenas.length; i++) {
			PracticeArena a = arenas[i];
			int ax = cx + i * (aw + 4), ay = y + 10;
			boolean sel = m.arena.get().equals(a.displayName);
			boolean hover = Ui.inside(mx, my, ax, ay, aw, 24);
			Theme.rounded(g, ax, ay, aw, 24, 2, sel ? Theme.withAlpha(Theme.PRIMARY, 0x66) : hover ? 0x33FFFFFF : 0x1AFFFFFF);
			if (sel) g.outline(ax, ay, aw, 24, Theme.PRIMARY);
			g.fill(ax + 4, ay + 4, ax + aw - 4, ay + 9, ARENA_COLORS[i]);
			g.centeredText(font, a.displayName, ax + aw / 2, ay + 13, sel || hover ? Theme.TEXT : Theme.TEXT_DIM);
			hits.add(new Hit(ax, ay, aw, 24, () -> m.arena.set(a.displayName)));
		}

		// Options.
		y += 40;
		toggle(g, mx, my, cx, y, "Bot has infinite totems", m.infiniteTotems.get(), () -> m.infiniteTotems.set(!m.infiniteTotems.get()));
		toggle(g, mx, my, cx, y + 14, "Next round starts by itself", m.autoRestart.get(), () -> m.autoRestart.set(!m.autoRestart.get()));

		// Start.
		int by = y + 3;
		boolean running = here && PracticeMatch.running();
		if (running) {
			int[] s = PracticeMatch.score();
			String score = "You " + s[0] + " – " + s[1] + " Bot";
			g.text(font, score, cx + cw - 196 - font.width(score), by + 5, Theme.TEXT, false);
			button(g, mx, my, cx + cw - 190, by, 90, 18, "Stop", false, () -> {
				PracticeWorld.stop(minecraft);
				onClose();
			});
		}
		button(g, mx, my, cx + cw - 96, by, 96, 18, running ? "Restart" : here ? "Start" : "Open Practice", true, () -> {
			com.stellarclient.config.StellarConfig.save();
			minecraft.gui.setScreen(null);
			PracticeWorld.open(minecraft);
		});
	}

	private void toggle(GuiGraphicsExtractor g, int mx, int my, int x, int y, String label, boolean on, Runnable action) {
		Ui.toggle(g, x, y, on);
		g.text(font, label, x + Ui.TOGGLE_W + 6, y + 1, Theme.TEXT_DIM, false);
		hits.add(new Hit(x, y - 2, Ui.TOGGLE_W + 8 + font.width(label), Ui.TOGGLE_H + 4, action));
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
	public void onClose() {
		com.stellarclient.config.StellarConfig.save();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
