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

/** Stellar Practice: opens Combat Hub, and inside it offers shortcuts to its kits, arenas and bot. */
public class PracticeScreen extends Screen {
	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();

	public PracticeScreen(Screen parent) {
		super(Component.literal("Stellar Practice"));
		this.parent = parent;
	}

	private String status = "";

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);

		int pw = Math.min(width - 24, 440);
		int ph = Math.min(height - 16, 226);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));
		int cx = px + 12;
		int cw = pw - 24;
		button(g, mx, my, cx, py + 9, 40, 14, "‹ Back", false, this::onClose);
		g.text(font, "⚔ Stellar Practice", cx + 48, py + 12, Theme.TEXT, true);
		g.text(font, "Combat Hub", cx + 48 + font.width("⚔ Stellar Practice") + 8, py + 12, Theme.LAVENDER, false);

		boolean here = PracticeWorld.inPracticeWorld(minecraft);
		int y = py + 32;
		if (!here) {
			String[] lines = {
				"A practice world of its own, so your survival inventory stays safe.",
				"31 ready-made kits (Crystal, Sword, UHC, Pot, Mace and more) you can edit,",
				"a kit room and forge, a sparring bot you set up on the wall, and four arenas:",
				"Netherite, Mushroom, Sand and Forest. Arenas reset after every fight."};
			for (String line : lines) {
				g.text(font, Ui.ellipsize(font, line, cw), cx, y, Theme.TEXT_DIM, false);
				y += 11;
			}
			y += 8;
			button(g, mx, my, cx, y, 150, 20, PracticeWorld.installed(minecraft) ? "Play Combat Hub" : "Install & play", true, () -> {
				com.stellarclient.config.StellarConfig.save();
				minecraft.gui.setScreen(null);
				PracticeWorld.open(minecraft);
			});
			if (PracticeWorld.installed(minecraft)) {
				button(g, mx, my, cx + 156, y, 150, 20, "Reset map (keeps backup)", false, () -> {
					try {
						String backup = PracticeWorld.reset(minecraft);
						status = backup == null ? "Fresh copy installed." : "Fresh copy installed. Old one saved as \"" + backup + "\".";
					} catch (java.io.IOException e) {
						status = "Couldn't reset: " + e.getMessage();
					}
				});
			}
			y += 30;
			if (!status.isEmpty()) g.text(font, Ui.ellipsize(font, status, cw), cx, y, Theme.GOOD, false);
			g.text(font, "Tip: the launcher's Practice button opens it straight away.", cx, py + ph - 16, Theme.TEXT_FAINT, false);
			return;
		}

		// In Combat Hub: shortcuts for its commands.
		int bw = (cw - 12) / 4;
		y = row(g, mx, my, cx, y, bw, "Kits", new String[][] {{"Kit menu", "kits"}, {"Kit room", "kitroom"}, {"Top up held", "more"}, {"Back to hub", "hub"}});
		y = row(g, mx, my, cx, y, bw, "Arenas", new String[][] {{"Netherite", "arena netherite"}, {"Mushroom", "arena mushroom"},
			{"Sand", "arena sand"}, {"Forest", "arena forest"}});
		y = row(g, mx, my, cx, y, bw, "Bot", new String[][] {{"Spawn bot", "spawnbot"}, {"Remove bot", "removebot"}, {"Bot options", "bot"},
			{"Session stats", "bot stats"}});
		y = row(g, mx, my, cx, y, bw, "Arena", new String[][] {{"Reset arena", "resetarena"}, {"Resistance on", "resistance on"},
			{"Resistance off", "resistance off"}, {"Dummy bot", "bot dummy"}});
		g.text(font, Ui.ellipsize(font, "Bot settings are the buttons on the hub's east wall. Kits: /kit 1-31 or /kit uhc.", cw), cx, y + 2, Theme.TEXT_FAINT, false);
	}

	/** A labelled row of four command buttons. */
	private int row(GuiGraphicsExtractor g, int mx, int my, int x, int y, int bw, String label, String[][] buttons) {
		g.text(font, label, x, y, Theme.TEXT_DIM, false);
		for (int i = 0; i < buttons.length; i++) {
			String command = buttons[i][1];
			button(g, mx, my, x + i * (bw + 4), y + 10, bw, 18, buttons[i][0], false, () -> {
				minecraft.gui.setScreen(null);
				PracticeWorld.command(minecraft, command);
			});
		}
		return y + 36;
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
