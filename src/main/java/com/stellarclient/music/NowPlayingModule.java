package com.stellarclient.music;

import com.stellarclient.hud.HudModule;
import com.stellarclient.module.Category;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** HUD: the Custom Music track that's playing, with how far through it is. Hidden while nothing plays. */
public class NowPlayingModule extends HudModule {
	private static final int PAD_X = 5;
	private static final int PAD_Y = 3;
	private static final int MAX_TITLE = 150;

	public final BooleanSetting time = add(new BooleanSetting("time", "Show time", true));
	public final BooleanSetting bar = add(new BooleanSetting("bar", "Progress bar", true));

	public NowPlayingModule() {
		super("now_playing", "Now Playing", "The Custom Music track that's playing, and how far through it is.", Category.HUD, false, 4, 64, false, false);
	}

	/** In the HUD editor (nothing playing) a sample shows, so it can be placed. */
	private static String title(Minecraft mc) {
		Track t = CustomMusic.nowPlaying();
		String s = t == null ? "Track name" : t.title();
		return mc.font.width(s) > MAX_TITLE ? mc.font.plainSubstrByWidth(s, MAX_TITLE - mc.font.width("...")) + "..." : s;
	}

	private String timeText() {
		if (!time.get()) return "";
		if (CustomMusic.nowPlaying() == null) return "0:00";
		float d = CustomMusic.duration();
		String at = clock(Math.min(CustomMusic.elapsed(), d > 0 ? d : Float.MAX_VALUE));
		return d > 0 ? at + " / " + clock(d) : at;
	}

	static String clock(float seconds) {
		int s = Math.max(0, (int) seconds);
		return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return Modules.CUSTOM_MUSIC.enabled && CustomMusic.nowPlaying() != null;
	}

	@Override
	public int width(Minecraft mc) {
		String t = timeText();
		return PAD_X * 2 + mc.font.width("♪ ") + mc.font.width(title(mc)) + (t.isEmpty() ? 0 : 8 + mc.font.width(t));
	}

	@Override
	public int height(Minecraft mc) {
		return mc.font.lineHeight + PAD_Y * 2 - 1 + (bar.get() ? 3 : 0);
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		int w = width(mc);
		int h = height(mc);
		accentPanel(g, left, top, w, h);
		boolean paused = CustomMusic.paused();
		int x = left + PAD_X;
		g.text(mc.font, "♪", x, top + PAD_Y, paused ? 0xFF8A8D93 : accent(), true);
		x += mc.font.width("♪ ");
		g.text(mc.font, title(mc), x, top + PAD_Y, text(), true);
		String t = timeText();
		if (!t.isEmpty()) g.text(mc.font, t, left + w - PAD_X - mc.font.width(t), top + PAD_Y, 0xFFB4B6B9, true);
		if (bar.get()) {
			int bx = left + PAD_X;
			int bw = w - PAD_X * 2;
			int by = top + h - 4;
			g.fill(bx, by, bx + bw, by + 1, 0x40FFFFFF);
			float d = CustomMusic.duration();
			float p = d > 0 ? Math.max(0, Math.min(1, CustomMusic.elapsed() / d)) : 0;
			g.fill(bx, by, bx + Math.round(bw * p), by + 1, accent());
		}
	}
}
