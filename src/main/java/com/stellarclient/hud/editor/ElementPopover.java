package com.stellarclient.hud.editor;

import com.stellarclient.hud.HudModule;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Overlay;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Slider;
import com.stellarclient.ui.widgets.Toggle;
import java.util.Locale;

/**
 * The quick-options card that opens beside a HUD element in the editor (right-click it): size,
 * background, opacity and lock, plus Reset, Hide and the element's full settings page. A toolkit
 * {@link Overlay}, so it looks, moves and sounds like every other Stellar popover.
 */
public final class ElementPopover extends Overlay {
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

		/** The element's box on screen now: {x, y, w, h}. */
		int[] box(HudModule m);
	}

	public static final float W = 196;
	private static final float PAD = 10;
	private static final float HEADER = 24;
	private static final float ROW = Tokens.ROW + 2;
	private static final int ROWS = 4;
	public static final float H = PAD + HEADER + ROW * ROWS + 8 + Tokens.H_CONTROL + PAD;
	/** Changes closer together than this count as one undo step (dragging a slider). */
	private static final long BURST_MS = 700;

	public final HudModule module;
	private final Host host;
	private final IconButton close;
	private final Slider size;
	private final Toggle background;
	private final Slider opacity;
	private final Toggle lock;
	private final Button reset;
	private final Button hide;
	private final Button more;
	private long lastChange;

	public ElementPopover(HudModule module, Host host) {
		this.module = module;
		this.host = host;
		this.dismissOnOutside = false; // the editor closes it, then the click still does its job
		close = add(new IconButton(Icons.CLOSE, this::close).style(IconButton.Style.GHOST).tooltip("Close"));
		size = add(new Slider(module.scale.min(), module.scale.max(), module.scale.step(), module.scale::get,
			v -> change(() -> host.setScale(module, v))).format(v -> Math.round(v * 100) + "%"));
		background = add(new Toggle(module.background::get, v -> change(() -> module.background.set(v))));
		opacity = add(new Slider(module.backgroundOpacity.min(), module.backgroundOpacity.max(), module.backgroundOpacity.step(),
			module.backgroundOpacity::get, v -> change(() -> module.backgroundOpacity.set(v)))
			.format(v -> String.format(Locale.ROOT, "%d%%", Math.round(v))));
		lock = add(new Toggle(module.locked::get, v -> change(() -> module.locked.set(v))));
		reset = add(Button.secondary("Reset", () -> host.reset(module)).icon(Icons.RESET));
		reset.tooltip("Put it back where it started (R)");
		hide = add(Button.danger("Hide", () -> host.hide(module)).icon("eye-slash"));
		hide.tooltip("Turn this element off (H). Ctrl+Z brings it back.");
		more = add(Button.primary("Settings", () -> host.openFullSettings(module)).icon(Icons.GEAR));
		more.tooltip("Open " + module.name() + "'s settings page");
	}

	private void change(Runnable r) {
		long now = System.currentTimeMillis();
		if (now - lastChange > BURST_MS) host.beforeChange();
		lastChange = now;
		r.run();
		host.changed();
	}

	@Override
	public void relayout(int screenW, int screenH) {
		int[] b = host.box(module);
		float gap = 8;
		float px;
		float py = Math.max(6, Math.min(screenH - H - 6, b[1]));
		if (b[0] + b[2] + gap + W <= screenW - 6) {
			px = b[0] + b[2] + gap;
		} else if (b[0] - gap - W >= 6) {
			px = b[0] - gap - W;
		} else {
			// Neither side has room: below the element, or above it.
			px = Math.max(6, Math.min(screenW - W - 6, b[0]));
			py = b[1] + b[3] + gap + H <= screenH - 6 ? b[1] + b[3] + gap : Math.max(6, b[1] - gap - H);
		}
		bounds(Math.round(px), Math.round(py), W, H);
	}

	@Override
	protected void layout() {
		close.bounds(x + w - PAD - 12 + 3, y + PAD - 2, 12, 12);
		float cx = x + w - PAD;
		float top = y + PAD + HEADER;
		float sw = Tokens.SLIDER_CHIP_W + 6 + 62;
		size.bounds(cx - sw, top, sw, ROW);
		background.bounds(cx - Tokens.TOGGLE_W, top + ROW, Tokens.TOGGLE_W, ROW);
		opacity.bounds(cx - sw, top + ROW * 2, sw, ROW);
		lock.bounds(cx - Tokens.TOGGLE_W, top + ROW * 3, Tokens.TOGGLE_W, ROW);
		float by = top + ROW * ROWS + 8;
		float gap = 4;
		float rw = reset.prefWidth();
		float hw = hide.prefWidth();
		float mw = w - PAD * 2 - rw - hw - gap * 2;
		reset.bounds(x + PAD, by, rw, Tokens.H_CONTROL);
		hide.bounds(x + PAD + rw + gap, by, hw, Tokens.H_CONTROL);
		more.bounds(x + w - PAD - mw, by, mw, Tokens.H_CONTROL);
	}

	@Override
	protected void draw(Ctx c) {
		boolean locked = module.locked.get();
		size.enabled = !locked;
		opacity.enabled = module.background.get();
		reset.enabled = !locked;

		Paint.shadow(c.g, x, y, w, h, Tokens.R_PANEL, 14, 4, Tokens.SHADOW);
		Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, 0xF7111418);
		Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);

		float midY = y + PAD + 4;
		Icons.drawCentered(c.g, Icons.module(module), Icons.Weight.FILL, x + PAD + 5, midY, 10, Tokens.accent());
		Text.drawEllipsized(c.g, TextRole.SUBTITLE, module.name(), x + PAD + 14, midY, w - PAD * 2 - 30, Tokens.TEXT);
		Paint.hline(c.g, x + PAD, y + PAD + HEADER - 7, w - PAD * 2, 1, Tokens.HAIRLINE);

		float top = y + PAD + HEADER;
		label(c, "Size", top, !locked);
		label(c, "Background", top + ROW, true);
		label(c, "Opacity", top + ROW * 2, module.background.get());
		label(c, "Lock position", top + ROW * 3, true);
	}

	private void label(Ctx c, String text, float rowY, boolean active) {
		Text.drawMid(c.g, TextRole.LABEL, text, x + PAD, rowY + ROW / 2f, active ? Tokens.TEXT_LABEL : Tokens.TEXT_FAINT);
	}

	/** Clicks on the card's own background are used up (they don't fall through to the editor). */
	@Override
	public boolean interactive() {
		return true;
	}

	@Override
	public com.mojang.blaze3d.platform.cursor.CursorType cursor() {
		return com.mojang.blaze3d.platform.cursor.CursorTypes.ARROW;
	}

	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		return true;
	}
}
