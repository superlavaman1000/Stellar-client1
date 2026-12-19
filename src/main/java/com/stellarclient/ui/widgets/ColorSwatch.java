package com.stellarclient.ui.widgets;

import com.stellarclient.hud.Theme;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.UiRoot;
import com.stellarclient.ui.render.Paint;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Feather's colour chip (22 x 11, rounded): shows the colour (checkerboard behind see-through colours,
 * a moving rainbow when Chroma is on); click opens a {@link ColorPicker} popover under it.
 *
 * <pre>{@code
 * row.add(ColorSwatch.of(module.color));                       // a ColorSetting
 * row.add(new ColorSwatch(() -> c, v -> c = v).withAlpha()
 *         .chroma(() -> rainbow, on -> rainbow = on));          // with alpha strip and Chroma switch
 * }</pre>
 */
public class ColorSwatch extends Node {
	private final IntSupplier get;
	private final IntConsumer set;
	private boolean alpha;
	private BooleanSupplier chromaGet;
	private Consumer<Boolean> chromaSet;
	private ColorPicker open;

	public ColorSwatch(IntSupplier get, IntConsumer set) {
		this.get = get;
		this.set = set;
		this.w = Tokens.SWATCH_W;
		this.h = Tokens.SWATCH_H;
	}

	public static ColorSwatch of(ColorSetting s) {
		return new ColorSwatch(s::get, s::set);
	}

	/** Shows an alpha strip in the picker. */
	public ColorSwatch withAlpha() {
		this.alpha = true;
		return this;
	}

	/** Adds the Chroma (rainbow) switch to the picker. */
	public ColorSwatch chroma(BooleanSupplier get, Consumer<Boolean> set) {
		this.chromaGet = get;
		this.chromaSet = set;
		return this;
	}

	public boolean isOpen() {
		return open != null && !open.closing();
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
		UiRoot r = root();
		if (r == null) return;
		if (isOpen()) {
			open.close();
			return;
		}
		Sfx.click();
		open = new ColorPicker(get, set, alpha, chromaGet, chromaSet);
		r.open(open);
		// Screen-space box of this swatch (undo ancestor scrolling).
		float sx = x - scrollOffsetX();
		float sy = y - scrollOffsetY();
		open.placeNear(sx + w - ColorPicker.WIDTH, sy, ColorPicker.WIDTH, h, ColorPicker.WIDTH, open.preferredHeight(), r.width(), r.height());
	}

	@Override
	protected void draw(Ctx c) {
		float hv = hoverAmount();
		if (!enabled) Paint.pushAlpha(0.4f);
		int col = chromaGet != null && chromaGet.getAsBoolean() ? ColorPicker.chroma(0.4f, 0) : get.getAsInt();
		float sw = Tokens.SWATCH_W;
		float sh = Tokens.SWATCH_H;
		float sx = x + (w - sw) / 2f;
		float sy = y + (h - sh) / 2f;
		float r = Tokens.R_CONTROL;
		if ((col >>> 24) < 0xF8) ColorPicker.checker(c.g, sx, sy, sw, sh);
		Paint.rect(c.g, sx, sy, sw, sh, r, col);
		int rim = isOpen() ? Tokens.accent() : Theme.mix(Tokens.g(0x33FFFFFF), Tokens.g(0x80FFFFFF), hv);
		Paint.outline(c.g, sx, sy, sw, sh, r, 1, rim);
		if (showFocusRing()) Paint.outline(c.g, sx - 1.5f, sy - 1.5f, sw + 3, sh + 3, r + 1.5f, 1, Tokens.accent());
		if (!enabled) Paint.popAlpha();
	}
}
