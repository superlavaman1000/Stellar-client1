package com.stellarclient.sync;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.Starfield;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.social.SocialClient;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Stellar Sync: back up now, restore, and automatic backups. */
public class SyncScreen extends Screen {
	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private static final SimpleDateFormat WHEN = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.ROOT);

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();
	private long restoreArmedAt;

	public SyncScreen(Screen parent) {
		super(Component.literal("Stellar Sync"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		StellarSync.refresh();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);
		int pw = Math.min(width - 24, 340);
		int ph = 190;
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));
		int cx = px + 12;
		int cw = pw - 24;
		button(g, mx, my, cx, py + 9, 40, 14, "‹ Back", false, this::onClose);
		g.text(font, "☁ Stellar Sync", cx + 48, py + 12, Theme.TEXT, true);

		int y = py + 34;
		for (var line : font.split(Component.literal("Your settings, HUD layout, profiles, waypoints, wardrobe and statistics, "
			+ "saved to your Stellar account. Restore them on any PC you play on."), cw)) {
			g.text(font, line, cx, y, Theme.TEXT_DIM, false);
			y += 10;
		}

		y += 8;
		boolean online = SocialClient.online();
		Theme.rounded(g, cx, y, cw, 30, 2, 0x66000000);
		g.fill(cx, y + 4, cx + 2, y + 26, online ? Theme.GOOD : Theme.BAD);
		g.text(font, online ? "Connected to Stellar Social" : "Stellar Social is offline", cx + 8, y + 5, Theme.TEXT, false);
		String last = StellarSync.cloudAt > 0 ? "Last backup: " + WHEN.format(new Date(StellarSync.cloudAt))
			: online ? "No backup yet" : "Connect to back up or restore";
		g.text(font, Ui.ellipsize(font, last, cw - 16), cx + 8, y + 17, Theme.TEXT_FAINT, false);

		y += 40;
		int bw = (cw - 6) / 2;
		boolean armed = System.currentTimeMillis() - restoreArmedAt < 3000;
		button(g, mx, my, cx, y, bw, 18, "Back up now", true, () -> StellarSync.push(false));
		button(g, mx, my, cx + bw + 6, y, bw, 18, armed ? "Replace my settings?" : "Restore from cloud", false, () -> {
			if (System.currentTimeMillis() - restoreArmedAt < 3000) {
				restoreArmedAt = 0;
				StellarSync.restore();
			} else {
				restoreArmedAt = System.currentTimeMillis();
			}
		});

		y += 28;
		Ui.toggle(g, cx, y, Modules.SYNC.auto.get());
		g.text(font, "Back up automatically every few minutes", cx + Ui.TOGGLE_W + 6, y + 1, Theme.TEXT_DIM, false);
		hits.add(new Hit(cx, y - 2, cw, Ui.TOGGLE_H + 4, () -> Modules.SYNC.auto.set(!Modules.SYNC.auto.get())));
		if (!StellarSync.status.isEmpty()) g.text(font, StellarSync.status, cx, py + ph - 14, Theme.CYAN, false);
		com.stellarclient.gui.ClickFx.draw(g);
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
}
