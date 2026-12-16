package com.stellarclient.hud.editor;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.gui.StellarSounds;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.Theme;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The quick-settings card that opens beside a HUD element in the editor (right-click, or the dots on
 * its name tag): size, background, opacity, lock, and reset / hide / all settings.
 */
public final class ElementPopover {
	/** What the popover asks the editor to do. */
	public interface Host {
		/** Called once before each change, so it becomes one undo step. */
		void beforeChange();

		/** Called after a change was made. */
		void changed();

		void setScale(HudModule m, double scale);

		void reset(HudModule m);

		void hide(HudModule m);

		void openFullSettings(HudModule m);

		void closePopover();
	}

	public static final int W = 140;
	private static final int PAD = 6;
	private static final int HEADER = 18;
	private static final int ROW = 15;
	private static final int BUTTONS = 20;
	public static final int H = HEADER + ROW * 4 + BUTTONS + PAD;

	public final HudModule module;
	private final Host host;
	private final long openedAt = System.currentTimeMillis();
	private int x, y;
	/** Which side of the card faces the element, for the grow-in pivot. */
	private int pivotX, pivotY;
	private boolean closing;
	private long closingAt;

	private NumberSetting draggingSlider;
	private long lastTick;
	private double lastTickValue = Double.NaN;

	public ElementPopover(HudModule module, Host host) {
		this.module = module;
		this.host = host;
	}

	/** Places the card next to the element's box, flipping sides to stay on screen. */
	public void layout(int screenW, int screenH, int el, int et, int ew, int eh) {
		if (el + ew + 8 + W <= screenW - 2) {
			x = el + ew + 8;
			pivotX = x;
		} else if (el - 8 - W >= 2) {
			x = el - 8 - W;
			pivotX = x + W;
		} else {
			x = Math.max(2, Math.min(screenW - W - 2, el));
			pivotX = x + W / 2;
		}
		y = Math.max(2, Math.min(screenH - H - 2, et));
		pivotY = Math.max(y, Math.min(y + H, et + eh / 2));
		if (pivotX == x + W / 2) {
			// Neither side had room: go below the element, or above it.
			y = et + eh + 8 + H <= screenH - 2 ? et + eh + 8 : Math.max(2, et - 8 - H);
			pivotY = y < et ? y + H : y;
		}
	}

	public boolean inside(double mx, double my) {
		return Ui.inside(mx, my, x, y, W, H);
	}

	public void close() {
		if (closing) return;
		closing = true;
		closingAt = System.currentTimeMillis();
	}

	/** True once the closing animation has finished and the editor can drop the card. */
	public boolean gone() {
		return closing && (!EditorFx.motion() || System.currentTimeMillis() - closingAt > 110);
	}

	public boolean closing() {
		return closing;
	}

	// ---------- rows ----------

	private int rowY(int i) {
		return y + HEADER + i * ROW;
	}

	private int sliderX() {
		return x + 58;
	}

	private int sliderW() {
		return W - 58 - 34;
	}

	private int buttonW() {
		return (W - PAD * 2 - 8) / 3;
	}

	private int buttonX(int i) {
		return x + PAD + i * (buttonW() + 4);
	}

	private int buttonY() {
		return y + HEADER + ROW * 4 + 3;
	}

	// ---------- drawing ----------

	public void render(GuiGraphicsExtractor g, Font font, int mx, int my) {
		float t;
		if (closing) t = 1f - EditorFx.progress(closingAt, 110);
		else t = EditorFx.progress(openedAt, 160);
		if (t <= 0.01f) return;
		float s = 0.92f + 0.08f * t;
		g.pose().pushMatrix();
		g.pose().translate(pivotX, pivotY);
		g.pose().scale(s, s);
		g.pose().translate(-pivotX, -pivotY);

		if (t > 0.6f) Ui.shadow(g, x, y, W, H);
		Theme.rounded(g, x, y, W, H, 3, a(0xF2101019, t));
		g.outline(x, y, W, H, a(Theme.withAlpha(Theme.LAVENDER, 0x55), t));
		// Header: accent star, the element's name, close cross.
		int ac = module.accent();
		g.fill(x + PAD, y + 8, x + PAD + 5, y + 9, a(ac, t));
		g.fill(x + PAD + 2, y + 6, x + PAD + 3, y + 11, a(ac, t));
		g.text(font, Ui.ellipsize(font, module.name(), W - 40), x + PAD + 9, y + 5, a(Theme.TEXT, t), false);
		boolean overClose = !closing && Ui.inside(mx, my, x + W - 15, y + 3, 12, 12);
		float hc = Ui.approach("hudpop.close", overClose, 120f);
		if (hc > 0.01f) Theme.rounded(g, x + W - 15, y + 3, 12, 12, 2, a(Theme.withAlpha(0xFFFFFF, Math.round(0x20 * hc)), t));
		int cc = a(Theme.mix(Theme.TEXT_FAINT, Theme.TEXT, hc), t);
		for (int i = 0; i < 5; i++) {
			g.fill(x + W - 11 + i, y + 7 + i, x + W - 10 + i, y + 8 + i, cc);
			g.fill(x + W - 7 - i, y + 7 + i, x + W - 6 - i, y + 8 + i, cc);
		}
		g.fill(x + 1, y + HEADER - 2, x + W - 1, y + HEADER - 1, a(0x18FFFFFF, t));

		boolean bg = module.background.get();
		slider(g, font, 0, "Size", module.scale, Math.round(module.scale.get() * 100) + "%", true, mx, my, t);
		toggleRow(g, font, 1, "Background", bg, mx, my, t);
		slider(g, font, 2, "Opacity", module.backgroundOpacity, Math.round(module.backgroundOpacity.get()) + "%", bg, mx, my, t);
		toggleRow(g, font, 3, "Lock position", module.locked.get(), mx, my, t);

		String[] labels = {"Reset", "Hide", "More…"};
		for (int i = 0; i < 3; i++) {
			int bx = buttonX(i), by = buttonY(), bw = buttonW();
			boolean over = !closing && Ui.inside(mx, my, bx, by, bw, 13);
			float h = Ui.approach("hudpop.b" + i, over, 120f);
			int base = i == 2 ? Theme.withAlpha(Theme.PRIMARY, 0xB0) : 0x30FFFFFF;
			int hover = i == 2 ? Theme.PRIMARY_HOVER : 0x48FFFFFF;
			Theme.rounded(g, bx, by, bw, 13, 2, a(Theme.mix(base, hover, h), t));
			int tw = font.width(labels[i]);
			g.text(font, labels[i], bx + (bw - tw) / 2, by + 3, a(Theme.TEXT, t), false);
			if (over) g.requestCursor(CursorTypes.POINTING_HAND);
		}
		g.pose().popMatrix();
	}

	private void slider(GuiGraphicsExtractor g, Font font, int row, String label, NumberSetting setting, String value,
		boolean active, int mx, int my, float t) {
		int ry = rowY(row);
		int sx = sliderX(), sw = sliderW();
		boolean over = !closing && active && Ui.inside(mx, my, sx - 2, ry, sw + 4, ROW);
		float h = Ui.approach("hudpop.s" + row, over || draggingSlider == setting, 120f);
		float shown = Ui.approach("hudpop.sv" + row, (float) setting.fraction(), draggingSlider == setting ? 40f : 140f);
		int labelC = active ? Theme.TEXT_DIM : Theme.TEXT_FAINT;
		g.text(font, label, x + PAD, ry + 3, a(labelC, t), false);
		int trackY = ry + 6;
		Theme.rounded(g, sx, trackY, sw, 3, 1, a(0xFF2A2A3A, t));
		int fillW = Math.round(sw * shown);
		int col = active ? Theme.mix(Theme.PRIMARY, Theme.SECONDARY, shown) : 0xFF52525B;
		if (fillW > 0) Theme.rounded(g, sx, trackY, fillW, 3, 1, a(col, t));
		int kx = sx + fillW;
		int kr = 2 + Math.round(h);
		g.fill(kx - kr, trackY + 1 - kr, kx + kr, trackY + 2 + kr, a(active ? Theme.TEXT : 0xFF71717A, t));
		int vw = font.width(value);
		g.text(font, value, x + W - PAD - vw, ry + 3, a(active ? Theme.TEXT : Theme.TEXT_FAINT, t), false);
		if (over) g.requestCursor(CursorTypes.RESIZE_EW);
	}

	private void toggleRow(GuiGraphicsExtractor g, Font font, int row, String label, boolean on, int mx, int my, float t) {
		int ry = rowY(row);
		boolean over = !closing && Ui.inside(mx, my, x + 2, ry, W - 4, ROW);
		float h = Ui.approach("hudpop.t" + row, over, 120f);
		if (h > 0.01f) Theme.rounded(g, x + 2, ry, W - 4, ROW, 2, a(Theme.withAlpha(0xFFFFFF, Math.round(0x12 * h)), t));
		g.text(font, label, x + PAD, ry + 3, a(Theme.TEXT_DIM, t), false);
		float k = Ui.approach("hudpop.tv" + row, on, 160f);
		// Ui.toggle draws opaque colors; skip it until the card is mostly in.
		if (t > 0.5f) Ui.toggle(g, x + W - PAD - Ui.TOGGLE_W, ry + 2, k);
		if (over) g.requestCursor(CursorTypes.POINTING_HAND);
	}

	private static int a(int color, float t) {
		int alpha = Math.round((color >>> 24) * Math.max(0f, Math.min(1f, t)));
		return Math.max(4, alpha) << 24 | (color & 0xFFFFFF);
	}

	// ---------- input ----------

	/** Returns true when the click landed on the card. */
	public boolean mouseClicked(double mx, double my) {
		if (closing || !inside(mx, my)) return false;
		if (Ui.inside(mx, my, x + W - 15, y + 3, 12, 12)) {
			StellarSounds.play(StellarSounds.CLOSE, 1.3f, 0.35f);
			host.closePopover();
			return true;
		}
		for (int row = 0; row < 4; row++) {
			int ry = rowY(row);
			if (!Ui.inside(mx, my, x, ry, W, ROW)) continue;
			switch (row) {
				case 0 -> {
					if (mx >= sliderX() - 2) startSlider(module.scale, mx);
				}
				case 2 -> {
					if (module.background.get() && mx >= sliderX() - 2) startSlider(module.backgroundOpacity, mx);
				}
				case 1 -> {
					host.beforeChange();
					module.background.toggle();
					StellarSounds.toggle(module.background.get());
					host.changed();
				}
				case 3 -> {
					host.beforeChange();
					module.locked.toggle();
					StellarSounds.toggle(module.locked.get());
					host.changed();
				}
				default -> {
				}
			}
			return true;
		}
		for (int i = 0; i < 3; i++) {
			if (!Ui.inside(mx, my, buttonX(i), buttonY(), buttonW(), 13)) continue;
			Ui.click();
			switch (i) {
				case 0 -> host.reset(module);
				case 1 -> host.hide(module);
				default -> host.openFullSettings(module);
			}
			return true;
		}
		return true;
	}

	private void startSlider(NumberSetting setting, double mx) {
		if (setting == module.scale && module.locked.get()) {
			StellarSounds.play(StellarSounds.HOVER, 0.6f, 0.4f);
			return;
		}
		host.beforeChange();
		draggingSlider = setting;
		dragSlider(mx);
	}

	private void dragSlider(double mx) {
		NumberSetting s = draggingSlider;
		double f = (mx - sliderX()) / (double) sliderW();
		f = Math.max(0, Math.min(1, f));
		double value = s.min() + f * (s.max() - s.min());
		if (s == module.scale) host.setScale(module, value);
		else s.setFraction(f);
		double now = s.get();
		if (now != lastTickValue) {
			long ms = System.currentTimeMillis();
			if (!Double.isNaN(lastTickValue) && ms - lastTick > 35) {
				StellarSounds.play(StellarSounds.HOVER, 0.75f + (float) s.fraction() * 0.7f, 0.22f);
				lastTick = ms;
			}
			lastTickValue = now;
		}
	}

	public boolean mouseDragged(double mx) {
		if (draggingSlider == null) return false;
		dragSlider(mx);
		return true;
	}

	public boolean mouseReleased() {
		if (draggingSlider == null) return false;
		draggingSlider = null;
		lastTickValue = Double.NaN;
		host.changed();
		return true;
	}
}
