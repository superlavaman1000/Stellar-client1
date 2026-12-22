package com.stellarclient.performance;

import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Spring;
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
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Stellar Boost: your hardware, one-click optimize, the benchmark results and the seven presets. */
public class BoostScreen extends UiScreen {
	private static final float PRESET_H = 28;

	private final Screen parent;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("BOOST", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final TextBlock subtitle = root.tree.add(new TextBlock("Measure, optimize, compare", TextRole.SMALL, Tokens.TEXT_LABEL));
	private final Node divider = root.tree.add(new Divider());

	private final ScrollPanel left = root.tree.add(new ScrollPanel());
	private final Stack leftStack = left.add(new Stack(6));
	private final PcCard pc = leftStack.add(new PcCard());
	private final ActionRow actions = leftStack.add(new ActionRow());
	private final Button run;
	private final Button bench;
	private final IconButton undo;
	//? if >=26.2
	private final ApiCard api = leftStack.add(new ApiCard());
	private final Running running = leftStack.add(new Running());
	private final Notice notice = leftStack.add(new Notice());
	private final Results results = leftStack.add(new Results());

	private final TextBlock presetsTitle = root.tree.add(new TextBlock("PERFORMANCE PRESETS", TextRole.CAPTION, Tokens.TEXT_MUTED).tracking(0.6f));
	private final ScrollPanel presets = root.tree.add(new ScrollPanel());
	private final List<PresetCard> cards = new ArrayList<>();

	public BoostScreen(Screen parent) {
		super(Component.literal("Stellar Boost"));
		this.parent = parent;
		left.autoFit = true;
		left.bottomPad = 2;
		presets.autoFit = true;
		presets.bottomPad = 2;
		run = actions.add(Button.primary("Run Stellar Boost", () -> {
			Sfx.launch();
			StellarBoost.run(minecraft);
		}).icon("rocket-launch"));
		bench = actions.add(Button.secondary("Benchmark", () -> StellarBoost.benchmark(minecraft)).icon("gauge"));
		bench.tooltip("Measure the current settings only");
		undo = actions.add(new IconButton(Icons.RESET, () -> {
			StellarBoost.undo(minecraft);
			root.toast(Toast.info("Settings restored", "Your previous video settings are back."));
		}).tooltip("Undo: put the previous settings back"));
		for (PerformancePreset p : PerformancePreset.values()) cards.add(presets.add(new PresetCard(p)));
	}

	@Override
	protected void onOpened() {
		for (int i = 0; i < cards.size(); i++) cards.get(i).enter(Math.min(i * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS));
	}

	private static PerformancePreset recommended() {
		return StellarBoost.recommend(StellarBoost.before != null ? StellarBoost.before : Benchmark.last());
	}

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(w - 20, 500);
		float ph = Math.min(h - 16, 310);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float px = panel.x + Tokens.PAD_PANEL;
		float cw = pw - Tokens.PAD_PANEL * 2;
		float hy = panel.y + 10;
		back.bounds(px, hy, Tokens.H_CONTROL, Tokens.H_CONTROL);
		title.bounds(back.right() + 8, hy + (Tokens.H_CONTROL - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		subtitle.bounds(title.right() + 8, hy + (Tokens.H_CONTROL - TextRole.SMALL.lineHeight()) / 2f + 1, subtitle.prefWidth(), TextRole.SMALL.lineHeight());
		divider.bounds(panel.x, hy + Tokens.H_CONTROL + 8, pw, 1);
		float top = divider.y + 10;
		float bottom = panel.bottom() - 10;

		float leftW = Math.min(214, (cw - 12) / 2f);
		// Scroll areas reach 8 px past their content on the right, so the scrollbar sits in the gutter.
		left.bounds(px - 2, top, leftW + 10, bottom - top);
		leftStack.bounds(px, top, leftW, leftStack.prefHeight());

		float rx = px + leftW + 12;
		float rw = px + cw - rx;
		presetsTitle.bounds(rx, top, rw, TextRole.CAPTION.lineHeight());
		float py = presetsTitle.bottom() + 4;
		presets.bounds(rx - 2, py, rw + 10, bottom - py);
		for (int i = 0; i < cards.size(); i++) cards.get(i).bounds(rx, py + i * (PRESET_H + 4), rw, PRESET_H);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		boolean world = minecraft != null && minecraft.level != null;
		boolean busy = StellarBoost.phase() != StellarBoost.Phase.IDLE;
		actions.visible = world && !busy;
		running.visible = busy;
		notice.visible = !world && !busy;
		undo.visible = StellarBoost.undo != null;
		results.visible = results.prefHeight() > 0;
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	@Override
	public void onClose() {
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	private static String fmt(String format, double v) {
		return String.format(Locale.ROOT, format, v);
	}

	// ------------------------------------------------------------------ nodes

	static final class Divider extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.hline(c.g, x, y, w, 1, Tokens.HAIRLINE);
		}
	}

	/** Shared card look. */
	static void card(Ctx c, Node n) {
		Paint.rect(c.g, n.x, n.y, n.w, n.h, Tokens.R_PANEL, Tokens.RAISED);
		Paint.outline(c.g, n.x, n.y, n.w, n.h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
	}

	/** GPU, system summary and the recommended preset. */
	static final class PcCard extends Node {
		@Override
		public float prefHeight() {
			return 50;
		}

		@Override
		protected void draw(Ctx c) {
			card(c, this);
			Hardware hw = StellarBoost.hardware();
			Paint.rect(c.g, x + 8, y + 8, 20, 20, Tokens.R_CONTROL, Tokens.CHIP);
			Icons.drawCentered(c.g, "monitor", Icons.Weight.BOLD, x + 18, y + 18, 11, Tokens.accentHover());
			float tx = x + 35;
			float tw = w - 43;
			Text.drawEllipsized(c.g, TextRole.STRONG, hw.gpu(), tx, y + 13, tw, Tokens.TEXT);
			Text.drawEllipsized(c.g, TextRole.CAPTION, hw.summary(), tx, y + 23.5f, tw, Tokens.TEXT_LABEL);
			Paint.hline(c.g, x + 8, y + 33, w - 16, 1, Tokens.HAIRLINE);
			Text.drawMid(c.g, TextRole.CAPTION, "Recommended", x + 8, y + 42, Tokens.TEXT_MUTED);
			String rec = recommended().displayName;
			float cw = Text.width(TextRole.CAPTION, rec) + 10;
			Paint.pill(c.g, x + w - 8 - cw, y + 37, cw, 10, Theme.withAlpha(Tokens.accent2(), 0x33));
			Text.drawCentered(c.g, TextRole.CAPTION, rec, x + w - 8 - cw / 2f, y + 42, Tokens.accent2());
		}
	}

	/** Run / Benchmark / Undo on one line. */
	final class ActionRow extends Node {
		@Override
		public float prefHeight() {
			return Tokens.H_CONTROL;
		}

		@Override
		protected void layout() {
			float uw = undo.visible ? Tokens.H_CONTROL + 4 : 0;
			float bw = bench.prefWidth();
			float rw = w - bw - 4 - uw;
			// Short label when the full one would be cut off (small windows).
			String label = com.stellarclient.ui.text.Text.width(com.stellarclient.ui.text.TextRole.LABEL, "Run Stellar Boost") + 34 <= rw ? "Run Stellar Boost" : "Run Boost";
			if (!label.equals(run.text())) run.setText(label);
			run.bounds(x, y, rw, h);
			bench.bounds(run.right() + 4, y, bw, h);
			undo.bounds(x + w - Tokens.H_CONTROL, y, Tokens.H_CONTROL, h);
		}

		@Override
		protected void draw(Ctx c) {
			layout();
		}
	}

	//? if >=26.2 {
	/** Vulkan against OpenGL: what the last benchmark measured on each, and a button to start on the other next time. */
	final class ApiCard extends Node {
		private final Button swap = add(Button.secondary("Try " + GraphicsApi.other(), this::swap));

		@Override
		public float prefHeight() {
			return 34;
		}

		private void swap() {
			String waiting = GraphicsApi.afterRestart(minecraft);
			String next = waiting == null ? GraphicsApi.other() : GraphicsApi.current();
			GraphicsApi.choose(minecraft, next);
			swap.setText(waiting == null ? "Keep " + GraphicsApi.current() : "Try " + GraphicsApi.other());
			if (waiting == null) root.toast(Toast.info(next + " from the next start", "Restart Minecraft, then run the benchmark again to compare."));
		}

		@Override
		protected void layout() {
			if (minecraft != null && GraphicsApi.afterRestart(minecraft) != null) swap.setText("Keep " + GraphicsApi.current());
			float bw = swap.prefWidth();
			swap.bounds(x + w - bw - 7, y + (h - Tokens.H_CONTROL) / 2, bw, Tokens.H_CONTROL);
		}

		@Override
		protected void draw(Ctx c) {
			layout();
			card(c, this);
			// The button has the card's own fill, so it needs an edge to read as a button.
			Paint.outline(c.g, swap.x - 1, swap.y - 1, swap.w + 2, swap.h + 2, Tokens.R_CONTROL + 1, 1, Tokens.CARD_OUTLINE_HOVER);
			float tw = swap.x - x - 14;
			Text.drawEllipsized(c.g, TextRole.STRONG, "Running on " + GraphicsApi.current(), x + 8, y + 12, tw, Tokens.TEXT);
			double here = GraphicsApi.fps(GraphicsApi.current()), there = GraphicsApi.fps(GraphicsApi.other());
			String next = minecraft == null ? null : GraphicsApi.afterRestart(minecraft);
			String line = next != null ? next + " after a restart"
				: here > 0 && there > 0 ? fmt("%.0f FPS here, ", here) + fmt("%.0f on ", there) + GraphicsApi.other()
				: here > 0 ? fmt("%.0f FPS measured", here) : "Benchmark both to compare";
			Text.drawEllipsized(c.g, TextRole.CAPTION, line, x + 8, y + 23, tw, Tokens.TEXT_LABEL);
		}
	}
	//?}

	/** While Boost is measuring (only visible if a screen is opened between its steps). */
	static final class Running extends Node {
		private final Spring bar = Spring.smooth();

		@Override
		public float prefHeight() {
			return 32;
		}

		@Override
		protected void draw(Ctx c) {
			card(c, this);
			String what = switch (StellarBoost.phase()) {
				case BEFORE -> "Measuring your current settings";
				case SETTLING -> "Applying " + (StellarBoost.applied != null ? StellarBoost.applied.displayName : "") + "…";
				case AFTER -> "Measuring " + (StellarBoost.applied != null ? StellarBoost.applied.displayName : "the new settings");
				default -> "Benchmarking";
			};
			Text.drawEllipsized(c.g, TextRole.LABEL, what, x + 8, y + 12, w - 16, Tokens.TEXT_BODY);
			float p = bar.update(StellarBoost.phase() == StellarBoost.Phase.SETTLING ? 1 : Benchmark.progress(), c.dt);
			Paint.pill(c.g, x + 8, y + 22, w - 16, 3, Tokens.SLIDER_TRACK);
			Paint.pill(c.g, x + 8, y + 22, (w - 16) * p, 3, Tokens.accent());
		}
	}

	/** Outside a world: benchmarks need one. */
	static final class Notice extends Node {
		@Override
		public float prefHeight() {
			return 30;
		}

		@Override
		protected void draw(Ctx c) {
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.CHIP);
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
			Icons.drawCentered(c.g, Icons.INFO, Icons.Weight.BOLD, x + 13, y + h / 2f, 9, Tokens.TEXT_MUTED);
			Text.drawEllipsized(c.g, TextRole.LABEL, "Join a world to benchmark.", x + 24, y + 10.5f, w - 30, Tokens.TEXT_BODY);
			Text.drawEllipsized(c.g, TextRole.CAPTION, "Presets work anywhere.", x + 24, y + 20.5f, w - 30, Tokens.TEXT_LABEL);
		}
	}

	/** Before → after (after a Boost), the last benchmark, or a short explanation. */
	final class Results extends Node {
		private static final float ROW = 12;

		@Override
		public float prefHeight() {
			if (StellarBoost.before != null && StellarBoost.after != null) return 21 + ROW * 5 + 5;
			if (Benchmark.last() != null) return 21 + ROW * 5 + 5;
			return inWorld() ? 44 : 0;
		}

		@Override
		protected void draw(Ctx c) {
			card(c, this);
			Benchmark.Result before = StellarBoost.before;
			Benchmark.Result after = StellarBoost.after;
			float ry = y + 21;
			if (before != null && after != null) {
				String head = "BEFORE → AFTER";
				Text.drawTracked(c.g, TextRole.CAPTION, head, x + 8, y + 11, 0.6f, Tokens.TEXT_MUTED);
				if (StellarBoost.applied != null) {
					Text.drawRight(c.g, TextRole.CAPTION, StellarBoost.applied.displayName, x + w - 8, y + 11, Tokens.accentHover());
				}
				ry = compare(c, ry, "Average FPS", before.avgFps(), after.avgFps(), "%.0f", true);
				ry = compare(c, ry, "1% low FPS", before.lowFps(), after.lowFps(), "%.0f", true);
				ry = compare(c, ry, "Frame time", before.avgFrameMs(), after.avgFrameMs(), "%.1f ms", false);
				ry = compare(c, ry, "Consistency", before.consistency(), after.consistency(), "%.0f%%", true);
				compare(c, ry, "RAM used", before.ramUsedMb(), after.ramUsedMb(), "%.0f MB", false);
			} else if (Benchmark.last() != null) {
				Benchmark.Result r = Benchmark.last();
				Text.drawTracked(c.g, TextRole.CAPTION, "LAST BENCHMARK", x + 8, y + 11, 0.6f, Tokens.TEXT_MUTED);
				Text.drawRight(c.g, TextRole.CAPTION, r.renderDistance() + " chunks", x + w - 8, y + 11, Tokens.TEXT_MUTED);
				ry = stat(c, ry, "Average FPS", fmt("%.0f", r.avgFps()));
				ry = stat(c, ry, "1% low FPS", fmt("%.0f", r.lowFps()));
				ry = stat(c, ry, "Frame time", fmt("%.1f ms", r.avgFrameMs()));
				ry = stat(c, ry, "Consistency", fmt("%.0f%%", r.consistency()));
				stat(c, ry, "RAM used", r.ramUsedMb() + " / " + r.ramMaxMb() + " MB");
			} else {
				List<net.minecraft.util.FormattedCharSequence> lines = Text.wrap(TextRole.SMALL,
					"Boost measures your FPS, applies the best preset for this PC and measures again, so you see the difference.", w - 16);
				Text.drawWrapped(c.g, TextRole.SMALL, lines, x + 8, y + 6, Tokens.TEXT_LABEL);
			}
		}

		private float stat(Ctx c, float ry, String label, String value) {
			float mid = ry + ROW / 2f;
			Text.drawMid(c.g, TextRole.SMALL, label, x + 8, mid, Tokens.TEXT_LABEL);
			Text.drawRight(c.g, TextRole.LABEL, value, x + w - 8, mid, Tokens.TEXT);
			return ry + ROW;
		}

		private float compare(Ctx c, float ry, String label, double a, double b, String format, boolean higherIsBetter) {
			float mid = ry + ROW / 2f;
			Text.drawMid(c.g, TextRole.SMALL, label, x + 8, mid, Tokens.TEXT_LABEL);
			double change = a == 0 ? 0 : (b - a) / a * 100;
			boolean better = higherIsBetter ? b >= a : b <= a;
			int color = Math.abs(change) < 3 ? Tokens.TEXT_MUTED : better ? Tokens.SUCCESS : Tokens.DANGER;
			float right = x + w - 8;
			if (Math.abs(change) >= 1) {
				String delta = String.format(Locale.ROOT, "%+.0f%%", change);
				float dw = Math.max(26, Text.width(TextRole.CAPTION, delta) + 8);
				Paint.pill(c.g, right - dw, mid - 4.5f, dw, 9, Theme.withAlpha(color, 0x2A));
				Text.drawCentered(c.g, TextRole.CAPTION, delta, right - dw / 2f, mid, color);
				right -= dw + 5;
			} else {
				right -= 31;
			}
			String bv = fmt(format, b);
			Text.drawRight(c.g, TextRole.LABEL, bv, right, mid, Tokens.TEXT);
			right -= Text.width(TextRole.LABEL, bv) + 4;
			Text.drawRight(c.g, TextRole.SMALL, "→", right, mid, Tokens.TEXT_FAINT);
			right -= Text.width(TextRole.SMALL, "→") + 4;
			Text.drawRight(c.g, TextRole.SMALL, fmt(format, a), right, mid, Tokens.TEXT_MUTED);
			return ry + ROW;
		}
	}

	/** One preset: name, description, a state tag; click to apply. */
	final class PresetCard extends Node {
		private final PerformancePreset preset;

		PresetCard(PerformancePreset preset) {
			this.preset = preset;
			tooltip(preset.description);
		}

		private boolean active() {
			return minecraft != null && PerformancePreset.current(minecraft) == preset;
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
			return button == 0 && !active();
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (inside) activate();
		}

		@Override
		public void activate() {
			if (active()) return;
			Sfx.click();
			StellarBoost.applyPreset(minecraft, preset);
			root.toast(Toast.success(preset.displayName + " applied", "Undo puts your previous settings back."));
		}

		@Override
		protected void draw(Ctx c) {
			boolean active = active();
			boolean rec = preset == recommended();
			float hv = active ? 0 : hoverAmount();
			int fill = active ? Tokens.accentDim() : Theme.mix(Tokens.RAISED, Tokens.CARD_HOVER, hv);
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, fill);
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, active ? Theme.withAlpha(Tokens.accent(), 0xAA) : Theme.mix(Tokens.HAIRLINE, Tokens.CARD_OUTLINE_HOVER, hv));
			if (active) Paint.pill(c.g, x + 4, y + 7, 2, h - 14, Tokens.accent());
			String tag = active ? "Active" : rec ? "Recommended" : hv > 0.5f ? "Apply" : "";
			float tagW = tag.isEmpty() ? 0 : Text.width(TextRole.CAPTION, tag) + 12;
			float tx = x + 11;
			float tw = w - 22 - (tagW > 0 ? tagW + 6 : 0);
			Text.drawEllipsized(c.g, TextRole.STRONG, preset.displayName, tx, y + 9.5f, tw, Tokens.TEXT);
			Text.drawEllipsized(c.g, TextRole.CAPTION, preset.description, tx, y + 19.5f, tw, Tokens.TEXT_LABEL);
			if (tagW > 0) {
				int tc = active ? Tokens.accentHover() : rec ? Tokens.accent2() : Tokens.TEXT_BODY;
				int bg = active ? Theme.withAlpha(Tokens.accent(), 0x40) : rec ? Theme.withAlpha(Tokens.accent2(), 0x2A) : 0x1FFFFFFF;
				float bx = x + w - 8 - tagW;
				Paint.pill(c.g, bx, y + h / 2f - 5.5f, tagW, 11, bg);
				Text.drawCentered(c.g, TextRole.CAPTION, tag, bx + tagW / 2f, y + h / 2f, tc);
			}
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, Tokens.R_PANEL + 1.5f, 1, Tokens.accent());
		}
	}
}
