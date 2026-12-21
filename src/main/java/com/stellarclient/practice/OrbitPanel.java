package com.stellarclient.practice;

import com.stellarclient.practice.dojo.OrbitPrefs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Stellar Orbit's practice text as a scoreboard-style panel on the right of the screen, when its Info text setting
 * is "Side panel" (OrbitPrefs): Minecraft's sidebar look (title bar, dim body, against the right edge a little
 * below the middle), with the running drill's name and stats on top and the latest practice message under them.
 * A message goes after a few seconds; the drill's lines stay while it runs.
 */
public final class OrbitPanel {
	private static final int LINE = 9;
	private static final long MESSAGE_MS = 8000;

	private OrbitPanel() {
	}

	/** Called from StellarHud's layer every frame. */
	private static int clear(Minecraft mc, int w, int h, int left, int right, int top, int height) {
		int start = top;
		for (int pass = 0; pass < 4; pass++) {
			boolean moved = false;
			for (com.stellarclient.hud.HudModule m : com.stellarclient.hud.StellarHud.MODULES) {
				if (!m.enabled || com.stellarclient.module.Modules.FOCUS.hides(m) || !m.shouldRender(mc)) continue;
				int ml = m.screenLeft(mc, w), mt = m.screenTop(mc, h);
				int mr = ml + m.screenWidth(mc), mb = mt + m.screenHeight(mc);
				if (mr <= left || ml >= right || mb <= top || mt >= top + height) continue;
				top = mb + 2;
				moved = true;
			}
			if (!moved) break;
		}
		// No room below it: keep the usual spot rather than cover the hotbar.
		return top + height > h - 40 ? start : top;
	}

	public static void render(GuiGraphicsExtractor g, Minecraft mc) {
		var server = mc.getSingleplayerServer();
		if (server == null || mc.player == null) return;
		OrbitPrefs.Panel panel = OrbitPrefs.panel(server);
		if (panel == null) return;
		List<Component> lines = new ArrayList<>(panel.top());
		if (!panel.message().isEmpty() && System.currentTimeMillis() - panel.at() < MESSAGE_MS) {
			if (!lines.isEmpty()) lines.add(Component.empty());
			lines.addAll(panel.message());
		}
		if (lines.isEmpty()) return;
		Font font = mc.font;
		Component title = Component.literal(panel.title()).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE, net.minecraft.ChatFormatting.BOLD);
		int width = font.width(title);
		for (Component l : lines) width = Math.max(width, font.width(l));
		width = Math.min(width, g.guiWidth() / 3);
		int n = lines.size();
		int height = LINE + 1 + n * LINE;
		int right = g.guiWidth() - 1;
		int left = right - width - 4;
		int bottom = g.guiHeight() / 2 + n * LINE / 3 + LINE;
		int top = bottom - height;
		// Below anything of the HUD already on the right there (the minimap, its coordinates), like moving a
		// scoreboard out of the way; never into the hotbar's rows.
		top = clear(mc, g.guiWidth(), g.guiHeight(), left, right, top, height);
		bottom = top + height;
		g.fill(left, top, right, top + LINE, 0x66000000);
		g.fill(left, top + LINE, right, bottom, 0x4D000000);
		g.text(font, title, left + 2 + width / 2 - font.width(title) / 2, top + 1, 0xFFFFFFFF, false);
		for (int i = 0; i < n; i++) {
			Component l = lines.get(i);
			String plain = l.getString();
			// Too wide for a third of the screen: cut, the full text is in chat or above the hotbar elsewhere.
			if (font.width(l) > width) l = Component.literal(font.plainSubstrByWidth(plain, width - font.width("...")) + "...").withStyle(l.getStyle());
			g.text(font, l, left + 2, top + LINE + 1 + i * LINE, 0xFFFFFFFF, false);
		}
	}
}
