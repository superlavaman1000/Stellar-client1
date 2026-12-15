package com.stellarclient.performance;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.Starfield;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Stellar Boost: your hardware, one-click optimize, the benchmark results and the seven presets. */
public class BoostScreen extends Screen {
	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private final Screen parent;
	private final List<Hit> hits = new ArrayList<>();

	public BoostScreen(Screen parent) {
		super(Component.literal("Stellar Boost"));
		this.parent = parent;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		super.extractRenderState(g, mx, my, partialTick);
		hits.clear();
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);

		int pw = Math.min(width - 24, 480);
		int ph = Math.min(height - 24, 300);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.rounded(g, px, py, pw, ph, 3, 0xEB0E0E18);
		g.fillGradient(px + 3, py, px + pw - 3, py + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));

		int cx = px + 12;
		int cw = pw - 24;
		button(g, mx, my, cx, py + 9, 40, 14, "‹ Back", false, this::onClose);
		g.text(font, "⚡ Stellar Boost", cx + 48, py + 12, Theme.TEXT, true);

		int top = py + 32;
		int leftW = Math.min(220, cw / 2);
		drawLeft(g, mx, my, cx, top, leftW, ph - 40);
		drawPresets(g, mx, my, cx + leftW + 10, top, cw - leftW - 10, ph - 40);
		com.stellarclient.gui.ClickFx.draw(g);
	}

	private void drawLeft(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		Hardware hw = StellarBoost.hardware();
		Theme.rounded(g, x, y, w, 52, 2, 0x80000000);
		g.text(font, "Your PC", x + 8, y + 6, Theme.TEXT_DIM, false);
		g.text(font, Ui.ellipsize(font, hw.gpu(), w - 16), x + 8, y + 18, Theme.TEXT, false);
		g.text(font, Ui.ellipsize(font, hw.summary(), w - 16), x + 8, y + 29, Theme.TEXT_FAINT, false);
		PerformancePreset rec = StellarBoost.recommend(StellarBoost.before != null ? StellarBoost.before : Benchmark.last());
		g.text(font, "Recommended: ", x + 8, y + 40, Theme.TEXT_FAINT, false);
		g.text(font, rec.displayName, x + 8 + font.width("Recommended: "), y + 40, Theme.CYAN, false);

		int by = y + 58;
		boolean inWorld = minecraft.level != null;
		if (inWorld) {
			button(g, mx, my, x, by, w, 20, "⚡ Run Stellar Boost", true, () -> StellarBoost.run(minecraft));
			int half = (w - 4) / 2;
			button(g, mx, my, x, by + 24, half, 16, "Benchmark only", false, () -> StellarBoost.benchmark(minecraft));
			if (StellarBoost.undo != null) {
				button(g, mx, my, x + half + 4, by + 24, w - half - 4, 16, "Undo", false, () -> StellarBoost.undo(minecraft));
			}
		} else {
			Theme.rounded(g, x, by, w, 40, 2, 0x40000000);
			g.centeredText(font, "Join a world to benchmark.", x + w / 2, by + 9, Theme.TEXT_FAINT);
			g.centeredText(font, "Presets work anywhere.", x + w / 2, by + 22, Theme.TEXT_FAINT);
		}

		// Results.
		int ry = by + 48;
		Benchmark.Result before = StellarBoost.before;
		Benchmark.Result after = StellarBoost.after;
		if (before != null && after != null) {
			g.text(font, "Before → After" + (StellarBoost.applied != null ? " (" + StellarBoost.applied.displayName + ")" : ""), x + 2, ry, Theme.TEXT_DIM, false);
			ry += 12;
			ry = compareRow(g, x, ry, w, "Average FPS", before.avgFps(), after.avgFps(), "%.0f", true);
			ry = compareRow(g, x, ry, w, "1% low FPS", before.lowFps(), after.lowFps(), "%.0f", true);
			ry = compareRow(g, x, ry, w, "Frame time", before.avgFrameMs(), after.avgFrameMs(), "%.1f ms", false);
			ry = compareRow(g, x, ry, w, "Consistency", before.consistency(), after.consistency(), "%.0f%%", true);
			compareRow(g, x, ry, w, "RAM used", before.ramUsedMb(), after.ramUsedMb(), "%.0f MB", false);
		} else if (Benchmark.last() != null) {
			Benchmark.Result r = Benchmark.last();
			g.text(font, "Last benchmark (" + r.renderDistance() + " chunks)", x + 2, ry, Theme.TEXT_DIM, false);
			ry += 12;
			ry = statRow(g, x, ry, w, "Average FPS", fmt("%.0f", r.avgFps()));
			ry = statRow(g, x, ry, w, "1% low FPS", fmt("%.0f", r.lowFps()));
			ry = statRow(g, x, ry, w, "Frame time", fmt("%.1f ms", r.avgFrameMs()));
			ry = statRow(g, x, ry, w, "Consistency", fmt("%.0f%%", r.consistency()));
			statRow(g, x, ry, w, "RAM used", r.ramUsedMb() + " / " + r.ramMaxMb() + " MB");
		} else if (inWorld) {
			g.text(font, "Boost measures your FPS, applies the", x + 2, ry, Theme.TEXT_FAINT, false);
			g.text(font, "best preset for this PC and measures", x + 2, ry + 11, Theme.TEXT_FAINT, false);
			g.text(font, "again, so you see the difference.", x + 2, ry + 22, Theme.TEXT_FAINT, false);
		}
	}

	private int statRow(GuiGraphicsExtractor g, int x, int y, int w, String label, String value) {
		g.text(font, label, x + 4, y, Theme.TEXT_FAINT, false);
		g.text(font, value, x + w - 4 - font.width(value), y, Theme.TEXT, false);
		return y + 11;
	}

	private int compareRow(GuiGraphicsExtractor g, int x, int y, int w, String label, double a, double b, String format, boolean higherIsBetter) {
		g.text(font, label, x + 4, y, Theme.TEXT_FAINT, false);
		String av = fmt(format, a);
		String bv = fmt(format, b);
		double change = a == 0 ? 0 : (b - a) / a * 100;
		boolean better = higherIsBetter ? b >= a : b <= a;
		int color = Math.abs(change) < 3 ? Theme.TEXT_DIM : better ? Theme.GOOD : Theme.BAD;
		String delta = Math.abs(change) < 1 ? "" : String.format(Locale.ROOT, " %+.0f%%", change);
		int right = x + w - 4;
		g.text(font, delta, right - font.width(delta), y, color, false);
		right -= font.width(delta);
		g.text(font, bv, right - font.width(bv), y, Theme.TEXT, false);
		right -= font.width(bv) + 4;
		String arrow = av + " →";
		g.text(font, arrow, right - font.width(arrow), y, Theme.TEXT_FAINT, false);
		return y + 11;
	}

	private static String fmt(String format, double v) {
		return String.format(Locale.ROOT, format, v);
	}

	private void drawPresets(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		g.text(font, "Performance presets", x + 2, y + 2, Theme.TEXT_DIM, false);
		PerformancePreset current = PerformancePreset.current(minecraft);
		PerformancePreset rec = StellarBoost.recommend(StellarBoost.before != null ? StellarBoost.before : Benchmark.last());
		int top = y + 14;
		int gap = 4;
		PerformancePreset[] presets = PerformancePreset.values();
		int cardH = Math.min(32, (h - 14 - gap * (presets.length - 1)) / presets.length);
		for (int i = 0; i < presets.length; i++) {
			PerformancePreset p = presets[i];
			int cy = top + i * (cardH + gap);
			boolean active = p == current;
			boolean hover = Ui.inside(mx, my, x, cy, w, cardH);
			Theme.rounded(g, x, cy, w, cardH, 2, active ? Theme.withAlpha(Theme.PRIMARY, 0x40) : hover ? 0xF0202034 : 0xE0161624);
			if (active) g.fill(x, cy + 3, x + 2, cy + cardH - 3, Theme.LAVENDER);
			int ty = cy + (cardH - 18) / 2;
			g.text(font, p.displayName, x + 9, ty, Theme.TEXT, false);
			String tag = active ? "Active" : p == rec ? "Recommended" : hover ? "Apply" : "";
			int textW = w - 14 - (tag.isEmpty() ? 0 : font.width(tag) + 16);
			g.text(font, Ui.ellipsize(font, p.description, textW), x + 9, ty + 10, Theme.TEXT_FAINT, false);
			if (!tag.isEmpty()) {
				int tw = font.width(tag) + 10;
				int color = active ? Theme.withAlpha(Theme.PRIMARY, 0x66) : p == rec ? Theme.withAlpha(Theme.CYAN, 0x40) : 0x26FFFFFF;
				Theme.rounded(g, x + w - tw - 6, cy + (cardH - 13) / 2, tw, 13, 2, color);
				g.centeredText(font, tag, x + w - tw / 2 - 6, cy + (cardH - 13) / 2 + 3, Theme.TEXT);
			}
			if (!active) hits.add(new Hit(x, cy, w, cardH, () -> StellarBoost.applyPreset(minecraft, p)));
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
