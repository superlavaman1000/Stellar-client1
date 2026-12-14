package com.stellarclient.insights;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.Starfield;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Stats;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Stellar Insights: your recent fights on the left, the selected fight's report on the right. */
public class InsightsScreen extends Screen {
	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private static final SimpleDateFormat TIME = new SimpleDateFormat("HH:mm", Locale.ROOT);

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();
	private int selected;
	private boolean replay;
	private boolean playing = true;
	private float speed = 1;
	/** Replay time in ms, and the real time it was last advanced. */
	private double replayTime;
	private long lastFrameAt;
	private Fight replayFight;

	public InsightsScreen(Screen parent) {
		super(Component.literal("Stellar Insights"));
		this.parent = parent;
	}

	/** Opens on the replay, paused at a moment (ms into the fight). */
	public InsightsScreen showReplay(double ms) {
		replay = true;
		playing = false;
		replayTime = ms;
		replayFight = StellarInsights.fights().isEmpty() ? null : StellarInsights.fights().getFirst();
		return this;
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
		g.text(font, "✦ Stellar Insights", cx + 48, py + 12, Theme.TEXT, true);

		List<Fight> fights = StellarInsights.fights();
		int top = py + 30;
		if (fights.isEmpty()) {
			g.centeredText(font, "No fights recorded yet.", px + pw / 2, py + ph / 2 - 10, Theme.TEXT_DIM);
			g.centeredText(font, "Fight someone (or a bot in Stellar Practice) and your report shows up here.", px + pw / 2, py + ph / 2 + 2, Theme.TEXT_FAINT);
			return;
		}
		selected = Math.max(0, Math.min(selected, fights.size() - 1));

		// Fight list.
		int listW = 118;
		int rows = Math.min(fights.size(), (ph - 40) / 22);
		for (int i = 0; i < rows; i++) {
			Fight f = fights.get(i);
			int ry = top + i * 22;
			boolean sel = i == selected;
			boolean hover = Ui.inside(mx, my, cx, ry, listW, 20);
			Theme.rounded(g, cx, ry, listW, 20, 2, sel ? Theme.withAlpha(Theme.PRIMARY, 0x66) : hover ? 0x33FFFFFF : 0x1AFFFFFF);
			int color = f.result.equals("win") ? Theme.GOOD : f.result.equals("loss") ? Theme.BAD : Theme.TEXT_FAINT;
			g.fill(cx, ry + 3, cx + 2, ry + 17, color);
			g.text(font, Ui.ellipsize(font, f.opponent.isEmpty() ? "Fight" : f.opponent, listW - 44), cx + 6, ry + 6, Theme.TEXT, false);
			String when = TIME.format(new Date(f.startedAt));
			g.text(font, when, cx + listW - 4 - font.width(when), ry + 6, Theme.TEXT_FAINT, false);
			int index = i;
			hits.add(new Hit(cx, ry, listW, 20, () -> {
				selected = index;
				replayTime = 0;
			}));
		}

		drawReport(g, mx, my, fights.get(selected), cx + listW + 10, top, cw - listW - 10, ph - 40);
	}

	private void drawReport(GuiGraphicsExtractor g, int mx, int my, Fight f, int x, int y, int w, int h) {
		button(g, mx, my, x + w - 92, y - 3, 44, 13, "Report", !replay, () -> replay = false);
		button(g, mx, my, x + w - 46, y - 3, 46, 13, "Replay", replay, () -> {
			replay = true;
			playing = true;
			replayTime = 0;
		});
		w -= 96;
		String outcome = f.result.equals("win") ? "Victory" : f.result.equals("loss") ? "Defeat" : "Fight";
		int oc = f.result.equals("win") ? Theme.GOOD : f.result.equals("loss") ? Theme.BAD : Theme.TEXT;
		g.text(font, outcome, x, y, oc, false);
		String vs = (f.opponent.isEmpty() ? "" : "vs " + f.opponent + "  ·  ") + Stats.duration(f.durationMs);
		g.text(font, Ui.ellipsize(font, vs, w - font.width(outcome) - 8), x + font.width(outcome) + 8, y, Theme.TEXT_FAINT, false);
		w += 96;
		if (replay) {
			drawReplay(g, mx, my, f, x, y + 14, w, h - 14);
			return;
		}

		// Timeline: your hits above the line, theirs below.
		int ty = y + 14, th = 28;
		Theme.rounded(g, x, ty, w, th, 2, 0x66000000);
		g.fill(x + 3, ty + th / 2, x + w - 3, ty + th / 2 + 1, 0x33FFFFFF);
		long span = Math.max(1, f.durationMs);
		for (Fight.Event e : f.events) {
			int ex = x + 3 + (int) ((w - 7) * Math.min(1, e.t / (double) span));
			switch (e.type) {
				case "hit" -> g.fill(ex, ty + 4, ex + 1, ty + th / 2, Theme.GOOD);
				case "crit" -> g.fill(ex, ty + 2, ex + 2, ty + th / 2, Theme.WARN);
				case "hurt" -> g.fill(ex, ty + th / 2 + 1, ex + 1, ty + th - 4, Theme.BAD);
				case "combo_lost" -> g.fill(ex - 1, ty + th - 4, ex + 2, ty + th - 1, Theme.LAVENDER);
				default -> {
				}
			}
		}
		g.text(font, "you", x + w - 3 - font.width("you"), ty + 3, Theme.withAlpha(Theme.GOOD, 0xAA), false);
		g.text(font, "them", x + w - 3 - font.width("them"), ty + th - 10, Theme.withAlpha(Theme.BAD, 0xAA), false);

		// Numbers, with a comparison to your average.
		Fight avg = StellarInsights.average(f);
		int sy = ty + th + 8;
		int cw = (w - 8) / 3;
		stat(g, x, sy, cw, "Hits", Integer.toString(f.hits), avg == null ? null : compare(f.hits, avg.hits, true));
		stat(g, x + cw + 4, sy, cw, "Accuracy", Math.round(f.accuracy() * 100) + "%", avg == null ? null : compare(f.accuracy(), avg.accuracy(), true));
		stat(g, x + (cw + 4) * 2, sy, cw, "Misses", Integer.toString(f.misses()), avg == null ? null : compare(f.misses(), avg.misses(), false));
		sy += 32;
		stat(g, x, sy, cw, "Best combo", Integer.toString(f.longestCombo), avg == null ? null : compare(f.longestCombo, avg.longestCombo, true));
		stat(g, x + cw + 4, sy, cw, "Crit rate", Math.round(f.critRate() * 100) + "%", avg == null ? null : compare(f.critRate(), avg.critRate(), true));
		stat(g, x + (cw + 4) * 2, sy, cw, "Combos lost", Integer.toString(f.combosLost), avg == null ? null : compare(f.combosLost, avg.combosLost, false));
		sy += 32;
		stat(g, x, sy, cw, "Dealt ~", String.format(Locale.ROOT, "%.1f ❤", f.damageDealt / 2), null);
		stat(g, x + cw + 4, sy, cw, "Taken", String.format(Locale.ROOT, "%.1f ❤", f.damageTaken / 2), null);
		stat(g, x + (cw + 4) * 2, sy, cw, "Hotbar / min", Long.toString(Math.round(f.switchesPerMinute())), null);

		// Tips.
		sy += 36;
		g.text(font, "Tips", x, sy, Theme.TEXT_DIM, false);
		int line = sy + 11;
		for (String tip : StellarInsights.tips(f)) {
			for (var part : font.split(Component.literal("• " + tip), w)) {
				if (line > y + h - 9) return;
				g.text(font, part, x, line, Theme.TEXT_FAINT, false);
				line += 10;
			}
		}
	}

	/** A top-down replay of both fighters' movement, with hits flashing as they happen. */
	private void drawReplay(GuiGraphicsExtractor g, int mx, int my, Fight f, int x, int y, int w, int h) {
		if (f.frames.isEmpty()) {
			g.centeredText(font, "No movement was recorded for this fight.", x + w / 2, y + h / 2 - 4, Theme.TEXT_FAINT);
			return;
		}
		if (replayFight != f) {
			replayFight = f;
			replayTime = 0;
		}
		long now = System.currentTimeMillis();
		double end = f.frames.getLast()[0];
		if (playing && lastFrameAt > 0) replayTime += (now - lastFrameAt) * speed;
		lastFrameAt = now;
		if (replayTime > end) {
			replayTime = end;
			playing = false;
		}

		// Fit both paths into the view.
		float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
		for (float[] fr : f.frames) {
			minX = Math.min(minX, fr[1]);
			maxX = Math.max(maxX, fr[1]);
			minZ = Math.min(minZ, fr[2]);
			maxZ = Math.max(maxZ, fr[2]);
			if (fr[4] != Fight.NONE) {
				minX = Math.min(minX, fr[4]);
				maxX = Math.max(maxX, fr[4]);
				minZ = Math.min(minZ, fr[5]);
				maxZ = Math.max(maxZ, fr[5]);
			}
		}
		int viewH = h - 30;
		float pad = 2;
		float rangeX = Math.max(6, maxX - minX + pad * 2), rangeZ = Math.max(6, maxZ - minZ + pad * 2);
		float scale = Math.min(w / rangeX, viewH / rangeZ);
		float midX = (minX + maxX) / 2, midZ = (minZ + maxZ) / 2;
		int ox = x + w / 2, oz = y + viewH / 2;
		Theme.rounded(g, x, y, w, viewH, 2, 0x66000000);
		g.enableScissor(x, y, x + w, y + viewH);
		// One line per block-ish, so distances read at a glance.
		float step = scale >= 12 ? 1 : scale >= 5 ? 2 : 5;
		for (float bx = (float) Math.floor((midX - rangeX) / step) * step; bx < midX + rangeX; bx += step) {
			int sx = ox + Math.round((bx - midX) * scale);
			g.fill(sx, y, sx + 1, y + viewH, 0x0FFFFFFF);
		}
		for (float bz = (float) Math.floor((midZ - rangeZ) / step) * step; bz < midZ + rangeZ; bz += step) {
			int sz = oz + Math.round((bz - midZ) * scale);
			g.fill(x, sz, x + w, sz + 1, 0x0FFFFFFF);
		}

		int cur = 0;
		while (cur + 1 < f.frames.size() && f.frames.get(cur + 1)[0] <= replayTime) cur++;
		for (int i = 0; i <= cur; i++) {
			float[] fr = f.frames.get(i);
			int alpha = 0x22 + (int) (0x77 * Math.max(0, 1 - (cur - i) / 25.0));
			dot(g, ox + (fr[1] - midX) * scale, oz + (fr[2] - midZ) * scale, 1, Theme.withAlpha(Theme.GOOD, alpha));
			if (fr[4] != Fight.NONE) dot(g, ox + (fr[4] - midX) * scale, oz + (fr[5] - midZ) * scale, 1, Theme.withAlpha(Theme.BAD, alpha));
		}
		float[] now0 = f.frames.get(cur);
		float yx = ox + (now0[1] - midX) * scale, yz = oz + (now0[2] - midZ) * scale;
		// Facing: Minecraft yaw 0 looks toward +Z.
		double yaw = Math.toRadians(now0[3]);
		for (int i = 2; i < 10; i++) dot(g, yx - (float) Math.sin(yaw) * i, yz + (float) Math.cos(yaw) * i, 0, Theme.withAlpha(Theme.GOOD, 0xAA));
		dot(g, yx, yz, 2, Theme.GOOD);
		String gap = "";
		if (now0[4] != Fight.NONE) {
			float tx = ox + (now0[4] - midX) * scale, tz = oz + (now0[5] - midZ) * scale;
			dot(g, tx, tz, 2, Theme.BAD);
			gap = String.format(Locale.ROOT, "%.1f blocks apart", Math.hypot(now0[4] - now0[1], now0[5] - now0[2]));
			for (Fight.Event e : f.events) {
				if (Math.abs(e.t - replayTime) > 250) continue;
				if (e.type.equals("hit") || e.type.equals("crit")) ring(g, tx, tz, e.type.equals("crit") ? Theme.WARN : Theme.GOOD);
				else if (e.type.equals("hurt")) ring(g, yx, yz, Theme.BAD);
			}
		}
		g.disableScissor();
		g.text(font, "● you", x + 5, y + 4, Theme.GOOD, false);
		g.text(font, "● them", x + 5 + font.width("● you  "), y + 4, Theme.BAD, false);
		if (!gap.isEmpty()) g.text(font, gap, x + w - 5 - font.width(gap), y + 4, Theme.TEXT_FAINT, false);

		// Controls and scrubber.
		int by = y + viewH + 6;
		button(g, mx, my, x, by, 40, 16, playing ? "Pause" : "Play", true, () -> {
			if (!playing && replayTime >= end) replayTime = 0;
			playing = !playing;
		});
		button(g, mx, my, x + 44, by, 30, 16, speed == 1 ? "1x" : speed == 2 ? "2x" : "½x", false,
			() -> speed = speed == 1 ? 2 : speed == 2 ? 0.5f : 1);
		int sx = x + 80, sw = w - 80;
		Theme.rounded(g, sx, by + 5, sw, 6, 2, 0x44FFFFFF);
		for (Fight.Event e : f.events) {
			int ex = sx + (int) (sw * Math.min(1, e.t / Math.max(1, end)));
			int c = e.type.equals("hurt") ? Theme.BAD : e.type.equals("crit") ? Theme.WARN : e.type.equals("hit") ? Theme.GOOD : Theme.LAVENDER;
			g.fill(ex, by + 3, ex + 1, by + 13, c);
		}
		int head = sx + (int) (sw * (replayTime / Math.max(1, end)));
		g.fill(head - 1, by + 1, head + 2, by + 15, Theme.TEXT);
		hits.add(new Hit(sx, by, sw, 16, () -> {
			double mouse = minecraft.mouseHandler.xpos() * width / minecraft.getWindow().getScreenWidth();
			replayTime = Math.max(0, Math.min(end, (mouse - sx) / sw * end));
		}));
	}

	private static void dot(GuiGraphicsExtractor g, float x, float y, int r, int color) {
		int ix = Math.round(x), iy = Math.round(y);
		g.fill(ix - r, iy - r, ix + r + 1, iy + r + 1, color);
	}

	private static void ring(GuiGraphicsExtractor g, float x, float y, int color) {
		int ix = Math.round(x), iy = Math.round(y);
		g.outline(ix - 5, iy - 5, 11, 11, color);
	}

	/** "+12%" style comparison, colored by whether higher is better. */
	private static String[] compare(double value, double average, boolean higherIsBetter) {
		if (average <= 0 && value <= 0) return null;
		double diff = value - average;
		if (Math.abs(diff) < 1e-6) return new String[] {"= usual", Integer.toString(Theme.TEXT_FAINT)};
		String text = average > 0 ? (diff > 0 ? "+" : "−") + Math.round(Math.abs(diff) / average * 100) + "% vs usual" : "new best";
		boolean good = diff > 0 == higherIsBetter;
		return new String[] {text, Integer.toString(good ? Theme.GOOD : Theme.BAD)};
	}

	private void stat(GuiGraphicsExtractor g, int x, int y, int w, String label, String value, String[] compare) {
		Theme.rounded(g, x, y, w, 28, 2, 0x66000000);
		g.text(font, Ui.ellipsize(font, label, w - 8), x + 5, y + 4, Theme.TEXT_FAINT, false);
		g.text(font, value, x + 5, y + 15, Theme.TEXT, false);
		if (compare != null) {
			String c = Ui.ellipsize(font, compare[0], w - 14 - font.width(value));
			g.text(font, c, x + w - 4 - font.width(c), y + 15, Integer.parseInt(compare[1]), false);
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
		return super.mouseClicked(event, doubleClick);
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
