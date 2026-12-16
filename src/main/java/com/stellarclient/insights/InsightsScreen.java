package com.stellarclient.insights;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.hud.Stats;
import com.stellarclient.hud.Theme;
import com.stellarclient.stats.StatGrid;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.Stack;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.Segmented;
import com.stellarclient.ui.widgets.TextBlock;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Stellar Insights: your recent fights on the left, the selected fight's report (or its replay) on the right. */
public class InsightsScreen extends UiScreen {
	private static final SimpleDateFormat TIME = new SimpleDateFormat("HH:mm", Locale.ROOT);
	private static final float LIST_W = 124;
	private static final float ROW_H = 24;

	private final Screen parent;
	private int selected;
	private boolean replay;
	private boolean playing = true;
	private float speed = 1;
	/** Replay time in ms. */
	private double replayTime;
	private Fight replayFight;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("INSIGHTS", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final Segmented mode;
	private final Node divider = root.tree.add(new Divider());
	private final EmptyState empty = root.tree.add(new EmptyState());

	private final ScrollPanel list = root.tree.add(new ScrollPanel());
	private final Stack rows = list.add(new Stack(4));
	private final Headline headline = root.tree.add(new Headline());

	private final ScrollPanel report = root.tree.add(new ScrollPanel());
	private final Stack reportStack = report.add(new Stack(8));
	private final Timeline timeline = new Timeline();
	private final StatGrid numbers = new StatGrid(this::cards, 3);
	private final TextBlock tipsTitle = new TextBlock("TIPS", TextRole.CAPTION, Tokens.TEXT_MUTED).tracking(0.6f);
	private final List<TextBlock> tips = new ArrayList<>();

	private final ReplayView replayView = root.tree.add(new ReplayView());
	private final Button play = root.tree.add(Button.primary("Pause", this::togglePlay));
	private final Button speedButton = root.tree.add(Button.secondary("1x", this::cycleSpeed));
	private final Scrubber scrubber = root.tree.add(new Scrubber());

	private int builtSize = -1;
	private Fight builtFirst;
	private Fight builtReport;

	public InsightsScreen(Screen parent) {
		super(Component.literal("Stellar Insights"));
		this.parent = parent;
		mode = root.tree.add(new Segmented(List.of("Report", "Replay"), () -> replay ? "Replay" : "Report", v -> {
			boolean r = v.equals("Replay");
			if (r == replay) return;
			replay = r;
			if (r) {
				playing = true;
				replayTime = 0;
			}
			if (width > 0) layout(width, height);
		}));
		speedButton.tooltip("Replay speed");
		list.autoFit = true;
		list.bottomPad = 2;
		report.autoFit = true;
		report.bottomPad = 4;
		reportStack.add(timeline);
		reportStack.add(numbers);
		reportStack.add(tipsTitle);
	}

	/** Opens on the replay, paused at a moment (ms into the fight). */
	public InsightsScreen showReplay(double ms) {
		replay = true;
		playing = false;
		replayTime = ms;
		replayFight = StellarInsights.fights().isEmpty() ? null : StellarInsights.fights().getFirst();
		return this;
	}

	private Fight current() {
		List<Fight> fights = StellarInsights.fights();
		if (fights.isEmpty()) return null;
		selected = Math.max(0, Math.min(selected, fights.size() - 1));
		return fights.get(selected);
	}

	// ------------------------------------------------------------------ building

	/** Rebuilds the fight list and report when the recorded fights or the selection change. */
	private void sync() {
		List<Fight> fights = StellarInsights.fights();
		Fight first = fights.isEmpty() ? null : fights.getFirst();
		if (fights.size() != builtSize || first != builtFirst) {
			builtSize = fights.size();
			builtFirst = first;
			rows.clearChildren();
			for (int i = 0; i < fights.size(); i++) {
				FightRow r = rows.add(new FightRow(i, fights.get(i)));
				r.enter(Math.min(i * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS));
			}
			if (width > 0) layout(width, height);
		}
		Fight f = current();
		if (f != builtReport) {
			builtReport = f;
			for (TextBlock t : tips) reportStack.remove(t);
			tips.clear();
			if (f != null) {
				for (String tip : StellarInsights.tips(f)) tips.add(reportStack.add(new TextBlock("•  " + tip, TextRole.SMALL, Tokens.TEXT_BODY).wrap()));
			}
			tipsTitle.visible = !tips.isEmpty();
			numbers.replay();
			report.scrollTo(0, true);
		}
	}

	private List<StatGrid.Card> cards() {
		Fight f = current();
		if (f == null) return List.of();
		Fight avg = StellarInsights.average(f);
		List<StatGrid.Card> out = new ArrayList<>();
		out.add(card("Hits", Integer.toString(f.hits), Tokens.SUCCESS, avg == null ? null : compare(f.hits, avg.hits, true)));
		out.add(card("Accuracy", Math.round(f.accuracy() * 100) + "%", Tokens.accent2(), avg == null ? null : compare(f.accuracy(), avg.accuracy(), true)));
		out.add(card("Misses", Integer.toString(f.misses()), Tokens.TEXT_FAINT, avg == null ? null : compare(f.misses(), avg.misses(), false)));
		out.add(card("Best combo", Integer.toString(f.longestCombo), Tokens.accent(), avg == null ? null : compare(f.longestCombo, avg.longestCombo, true)));
		out.add(card("Crit rate", Math.round(f.critRate() * 100) + "%", Tokens.WARNING, avg == null ? null : compare(f.critRate(), avg.critRate(), true)));
		out.add(card("Combos lost", Integer.toString(f.combosLost), Tokens.DANGER, avg == null ? null : compare(f.combosLost, avg.combosLost, false)));
		out.add(new StatGrid.Card("Dealt", String.format(Locale.ROOT, "%.1f hearts", f.damageDealt / 2), Tokens.SUCCESS, true));
		out.add(new StatGrid.Card("Taken", String.format(Locale.ROOT, "%.1f hearts", f.damageTaken / 2), Tokens.DANGER, false));
		out.add(new StatGrid.Card("Hotbar / min", Long.toString(Math.round(f.switchesPerMinute())), Tokens.TEXT_FAINT, false));
		return out;
	}

	private static StatGrid.Card card(String label, String value, int color, Object[] compare) {
		if (compare == null) return new StatGrid.Card(label, value, color, false);
		return new StatGrid.Card(label, value, color, false, (String) compare[0], (Integer) compare[1]);
	}

	/** "+12% vs usual" style comparison, coloured by whether higher is better. */
	private static Object[] compare(double value, double average, boolean higherIsBetter) {
		if (average <= 0 && value <= 0) return null;
		double diff = value - average;
		if (Math.abs(diff) < 1e-6) return new Object[] {"= usual", Tokens.TEXT_FAINT};
		String text = average > 0 ? (diff > 0 ? "+" : "-") + Math.round(Math.abs(diff) / average * 100) + "%" : "new best";
		boolean good = diff > 0 == higherIsBetter;
		return new Object[] {text, good ? Tokens.SUCCESS : Tokens.DANGER};
	}

	private void togglePlay() {
		Fight f = current();
		if (f == null || f.frames.isEmpty()) return;
		double end = f.frames.getLast()[0];
		if (!playing && replayTime >= end) replayTime = 0;
		playing = !playing;
	}

	private void cycleSpeed() {
		speed = speed == 1 ? 2 : speed == 2 ? 0.5f : 1;
	}

	// ------------------------------------------------------------------ layout and frame

	@Override
	protected void layout(int w, int h) {
		sync();
		float pw = Math.min(w - 20, 540);
		float ph = Math.min(h - 16, 320);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float px = panel.x + Tokens.PAD_PANEL;
		float cw = pw - Tokens.PAD_PANEL * 2;
		float hy = panel.y + 10;
		back.bounds(px, hy, Tokens.H_CONTROL, Tokens.H_CONTROL);
		title.bounds(back.right() + 8, hy + (Tokens.H_CONTROL - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		mode.bounds(px + cw - mode.prefWidth(), hy + (Tokens.H_CONTROL - Tokens.H_SMALL) / 2f, mode.prefWidth(), Tokens.H_SMALL);
		divider.bounds(panel.x, hy + Tokens.H_CONTROL + 8, pw, 1);
		float top = divider.y + 9;
		float bottom = panel.bottom() - 10;

		boolean any = !StellarInsights.fights().isEmpty();
		empty.visible = !any;
		mode.visible = list.visible = headline.visible = any;
		empty.bounds(panel.x, top, pw, bottom - top);
		report.visible = any && !replay;
		replayView.visible = play.visible = speedButton.visible = scrubber.visible = any && replay;
		if (!any) return;

		// Scroll areas reach 8 px past their content on the right, so the scrollbar sits in the gutter.
		list.bounds(px - 2, top, LIST_W + 10, bottom - top);
		rows.bounds(px, top, LIST_W, rows.prefHeight());

		float rx = px + LIST_W + 12;
		float rw = px + cw - rx;
		headline.bounds(rx, top, rw, 16);
		float by = headline.bottom() + 6;
		report.bounds(rx - 2, by, rw + 10, bottom - by);
		reportStack.bounds(rx, by, rw, reportStack.prefHeight());

		float ctrlY = bottom - Tokens.H_CONTROL;
		replayView.bounds(rx, by, rw, ctrlY - 8 - by);
		float playW = Math.max(56, play.prefWidth());
		play.bounds(rx, ctrlY, playW, Tokens.H_CONTROL);
		speedButton.bounds(play.right() + 4, ctrlY, 30, Tokens.H_CONTROL);
		scrubber.bounds(speedButton.right() + 10, ctrlY, rx + rw - speedButton.right() - 10, Tokens.H_CONTROL);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		sync();
		boolean any = !StellarInsights.fights().isEmpty();
		if (any != list.visible) layout(width, height);
		play.setText(playing ? "Pause" : "Play");
		speedButton.setText(speed == 1 ? "1x" : speed == 2 ? "2x" : "0.5x");
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	/** Advances the replay clock (called by the replay view while it draws). */
	private void advance(Fight f, float dt) {
		if (replayFight != f) {
			replayFight = f;
			replayTime = 0;
		}
		double end = f.frames.isEmpty() ? 0 : f.frames.getLast()[0];
		if (playing) replayTime += dt * 1000.0 * speed;
		if (replayTime > end) {
			replayTime = end;
			playing = false;
		}
	}

	@Override
	public void onClose() {
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	private static int resultColor(Fight f) {
		return f.result.equals("win") ? Tokens.SUCCESS : f.result.equals("loss") ? Tokens.DANGER : Tokens.TEXT_FAINT;
	}

	// ------------------------------------------------------------------ nodes

	static final class Divider extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.hline(c.g, x, y, w, 1, Tokens.HAIRLINE);
		}
	}

	/** Nothing recorded yet. */
	static final class EmptyState extends Node {
		@Override
		protected void draw(Ctx c) {
			float cx = x + w / 2f;
			float cy = y + h / 2f;
			Paint.circle(c.g, cx, cy - 22, 17, Tokens.RAISED);
			Icons.drawCentered(c.g, "chart-line", Icons.Weight.BOLD, cx, cy - 22, 16, Tokens.TEXT_MUTED);
			Text.drawCentered(c.g, TextRole.SUBTITLE, "No fights recorded yet", cx, cy + 6, Tokens.TEXT);
			Text.drawCentered(c.g, TextRole.SMALL, "Fight someone (or a bot in Stellar Practice)", cx, cy + 19, Tokens.TEXT_LABEL);
			Text.drawCentered(c.g, TextRole.SMALL, "and your report shows up here.", cx, cy + 28, Tokens.TEXT_LABEL);
		}
	}

	/** One fight in the list. */
	final class FightRow extends Node {
		private final int index;
		private final Fight fight;
		private final String name;
		private final String when;

		FightRow(int index, Fight fight) {
			this.index = index;
			this.fight = fight;
			this.name = fight.opponent.isEmpty() ? "Fight" : fight.opponent;
			this.when = TIME.format(new Date(fight.startedAt));
			this.h = ROW_H;
		}

		@Override
		public float prefHeight() {
			return ROW_H;
		}

		@Override
		public boolean interactive() {
			return true;
		}

		@Override
		public boolean focusable() {
			return true;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return button == 0;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (inside) activate();
		}

		@Override
		public void activate() {
			if (selected == index) return;
			Sfx.tab();
			selected = index;
			replayTime = 0;
			playing = replay;
		}

		@Override
		protected void draw(Ctx c) {
			boolean sel = selected == index;
			float hv = hoverAmount();
			int fill = sel ? Tokens.accentDim() : Theme.mix(Tokens.RAISED, Tokens.RAISED_HOVER, hv);
			Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, fill);
			if (sel) Paint.outline(c.g, x, y, w, h, Tokens.R_CONTROL, 1, Theme.withAlpha(Tokens.accent(), 0xAA));
			Paint.circle(c.g, x + 9, y + h / 2f, 2.5f, resultColor(fight));
			float tw = Text.width(TextRole.CAPTION, when);
			Text.drawEllipsized(c.g, TextRole.LABEL, name, x + 17, y + h / 2f, w - 17 - tw - 12, sel ? Tokens.TEXT : Tokens.TEXT_BODY);
			Text.drawRight(c.g, TextRole.CAPTION, when, x + w - 7, y + h / 2f, Tokens.TEXT_MUTED);
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, Tokens.R_CONTROL + 1.5f, 1, Tokens.accent());
		}
	}

	/** "Victory  vs Name · 12s" above the report or replay. */
	final class Headline extends Node {
		@Override
		protected void draw(Ctx c) {
			Fight f = current();
			if (f == null) return;
			String outcome = f.result.equals("win") ? "Victory" : f.result.equals("loss") ? "Defeat" : "Fight";
			int oc = f.result.equals("win") ? Tokens.SUCCESS : f.result.equals("loss") ? Tokens.DANGER : Tokens.TEXT;
			float mid = y + h / 2f;
			Text.drawMid(c.g, TextRole.TITLE, outcome, x, mid, oc);
			float ox = x + Text.width(TextRole.TITLE, outcome) + 8;
			String vs = (f.opponent.isEmpty() ? "" : "vs " + f.opponent + "  ·  ") + Stats.duration(f.durationMs);
			Text.drawEllipsized(c.g, TextRole.SMALL, vs, ox, mid, x + w - ox, Tokens.TEXT_LABEL);
		}
	}

	/** Your hits above the line, theirs below. */
	final class Timeline extends Node {
		@Override
		public float prefHeight() {
			return 34;
		}

		@Override
		protected void draw(Ctx c) {
			Fight f = current();
			if (f == null) return;
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.RAISED);
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
			float mid = y + h / 2f;
			float left = x + 30;
			float right = x + w - 8;
			Paint.hline(c.g, left, mid, right - left, 1, 0x26FFFFFF);
			Text.drawMid(c.g, TextRole.CAPTION, "You", x + 7, y + h * 0.27f, Tokens.SUCCESS);
			Text.drawMid(c.g, TextRole.CAPTION, "Them", x + 7, y + h * 0.73f, Tokens.DANGER);
			long span = Math.max(1, f.durationMs);
			for (Fight.Event e : f.events) {
				float ex = left + (right - left - 1) * (float) Math.min(1, e.t / (double) span);
				switch (e.type) {
					case "hit" -> Paint.rect(c.g, ex, y + 6, 1, mid - y - 7, Tokens.SUCCESS);
					case "crit" -> Paint.rect(c.g, ex, y + 4, 1.5f, mid - y - 5, Tokens.WARNING);
					case "hurt" -> Paint.rect(c.g, ex, mid + 1, 1, mid - y - 7, Tokens.DANGER);
					case "combo_lost" -> Paint.circle(c.g, ex + 0.5f, y + h - 4, 1.5f, Tokens.accent());
					default -> {
					}
				}
			}
		}
	}

	/** A top-down replay of both fighters' movement, with hits flashing as they happen. */
	final class ReplayView extends Node {
		@Override
		protected void draw(Ctx c) {
			Fight f = current();
			if (f == null) return;
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.RAISED);
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
			if (f.frames.isEmpty()) {
				Text.drawCentered(c.g, TextRole.SMALL, "No movement was recorded for this fight.", x + w / 2f, y + h / 2f, Tokens.TEXT_LABEL);
				return;
			}
			advance(f, c.dt);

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
			float pad = 2;
			float rangeX = Math.max(6, maxX - minX + pad * 2), rangeZ = Math.max(6, maxZ - minZ + pad * 2);
			float scale = Math.min(w / rangeX, (h - 14) / rangeZ);
			float midX = (minX + maxX) / 2, midZ = (minZ + maxZ) / 2;
			float ox = x + w / 2f, oz = y + 7 + (h - 14) / 2f;
			c.g.enableScissor((int) x + 1, (int) y + 1, (int) (x + w) - 1, (int) (y + h) - 1);
			// One line per block-ish, so distances read at a glance.
			float step = scale >= 12 ? 1 : scale >= 5 ? 2 : 5;
			for (float bx = (float) Math.floor((midX - rangeX) / step) * step; bx < midX + rangeX; bx += step) {
				float sx = ox + (bx - midX) * scale;
				if (sx > x && sx < x + w) Paint.rect(c.g, sx, y, 1, h, 0x0CFFFFFF);
			}
			for (float bz = (float) Math.floor((midZ - rangeZ) / step) * step; bz < midZ + rangeZ; bz += step) {
				float sz = oz + (bz - midZ) * scale;
				if (sz > y && sz < y + h) Paint.rect(c.g, x, sz, w, 1, 0x0CFFFFFF);
			}

			int cur = 0;
			while (cur + 1 < f.frames.size() && f.frames.get(cur + 1)[0] <= replayTime) cur++;
			for (int i = 0; i <= cur; i++) {
				float[] fr = f.frames.get(i);
				int alpha = 0x22 + (int) (0x77 * Math.max(0, 1 - (cur - i) / 25.0));
				Paint.circle(c.g, ox + (fr[1] - midX) * scale, oz + (fr[2] - midZ) * scale, 1, Theme.withAlpha(Tokens.SUCCESS, alpha));
				if (fr[4] != Fight.NONE) Paint.circle(c.g, ox + (fr[4] - midX) * scale, oz + (fr[5] - midZ) * scale, 1, Theme.withAlpha(Tokens.DANGER, alpha));
			}
			float[] now0 = f.frames.get(cur);
			float yx = ox + (now0[1] - midX) * scale, yz = oz + (now0[2] - midZ) * scale;
			// Facing: Minecraft yaw 0 looks toward +Z.
			double yaw = Math.toRadians(now0[3]);
			for (int i = 3; i < 11; i += 2) {
				Paint.circle(c.g, yx - (float) Math.sin(yaw) * i, yz + (float) Math.cos(yaw) * i, 0.8f, Theme.withAlpha(Tokens.SUCCESS, 0xAA));
			}
			Paint.glow(c.g, yx, yz, 7, 7, Theme.withAlpha(Tokens.SUCCESS, 0x40));
			Paint.circle(c.g, yx, yz, 2.5f, Tokens.SUCCESS);
			String gap = "";
			if (now0[4] != Fight.NONE) {
				float tx = ox + (now0[4] - midX) * scale, tz = oz + (now0[5] - midZ) * scale;
				Paint.glow(c.g, tx, tz, 7, 7, Theme.withAlpha(Tokens.DANGER, 0x40));
				Paint.circle(c.g, tx, tz, 2.5f, Tokens.DANGER);
				gap = String.format(Locale.ROOT, "%.1f blocks apart", Math.hypot(now0[4] - now0[1], now0[5] - now0[2]));
				for (Fight.Event e : f.events) {
					if (Math.abs(e.t - replayTime) > 250) continue;
					if (e.type.equals("hit") || e.type.equals("crit")) Paint.ring(c.g, tx, tz, 6, 1, e.type.equals("crit") ? Tokens.WARNING : Tokens.SUCCESS);
					else if (e.type.equals("hurt")) Paint.ring(c.g, yx, yz, 6, 1, Tokens.DANGER);
				}
			}
			c.g.disableScissor();
			float ly = y + 9;
			Paint.circle(c.g, x + 9, ly, 2, Tokens.SUCCESS);
			Text.drawMid(c.g, TextRole.CAPTION, "You", x + 14, ly, Tokens.TEXT_BODY);
			float tx = x + 14 + Text.width(TextRole.CAPTION, "You") + 10;
			Paint.circle(c.g, tx, ly, 2, Tokens.DANGER);
			Text.drawMid(c.g, TextRole.CAPTION, "Them", tx + 5, ly, Tokens.TEXT_BODY);
			if (!gap.isEmpty()) Text.drawRight(c.g, TextRole.CAPTION, gap, x + w - 8, ly, Tokens.TEXT_MUTED);
		}
	}

	/** The replay's timeline: event ticks, the playhead, click or drag to seek. */
	final class Scrubber extends Node {
		private boolean dragging;

		@Override
		public boolean interactive() {
			return true;
		}

		@Override
		public CursorType cursor() {
			return CursorTypes.POINTING_HAND;
		}

		private double end() {
			Fight f = current();
			return f == null || f.frames.isEmpty() ? 1 : Math.max(1, f.frames.getLast()[0]);
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			if (button != 0) return false;
			dragging = true;
			seek(lx);
			return true;
		}

		@Override
		public void mouseDrag(float lx, float ly, int button, double dx, double dy) {
			if (dragging) seek(lx);
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			dragging = false;
		}

		private void seek(float lx) {
			replayTime = Math.max(0, Math.min(end(), (lx - x) / Math.max(1, w) * end()));
		}

		@Override
		protected void draw(Ctx c) {
			Fight f = current();
			if (f == null) return;
			double end = end();
			float mid = y + h / 2f;
			float hv = Math.max(hoverAmount(), dragging ? 1 : 0);
			Paint.pill(c.g, x, mid - 2, w, 4, Tokens.SLIDER_TRACK);
			float head = x + (float) (w * Math.min(1, replayTime / end));
			Paint.pill(c.g, x, mid - 2, head - x, 4, Theme.withAlpha(Tokens.accent(), 0x99));
			for (Fight.Event e : f.events) {
				float ex = x + (float) (w * Math.min(1, e.t / end));
				int col = e.type.equals("hurt") ? Tokens.DANGER : e.type.equals("crit") ? Tokens.WARNING : e.type.equals("hit") ? Tokens.SUCCESS : Tokens.accent();
				Paint.rect(c.g, ex, mid - 5, 1, 3, col);
			}
			float r = 3.5f + hv;
			Paint.circle(c.g, head, mid, r + 1, 0x66000000);
			Paint.circle(c.g, head, mid, r, Tokens.TEXT);
		}
	}
}
