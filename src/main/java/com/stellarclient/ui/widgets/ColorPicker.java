package com.stellarclient.ui.widgets;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.hud.Theme;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Overlay;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The colour popover a {@link ColorSwatch} opens: saturation/brightness square, hue strip, optional alpha
 * strip, hex field, the Stellar palette, and an optional Chroma (rainbow) switch. Changes apply live.
 * Use {@link #chroma(float, float)} to get the current rainbow colour where you draw a chroma setting.
 */
public class ColorPicker extends Overlay {
	public static final float WIDTH = 132;
	private static final float PAD = 8;
	private static final float SV_H = 70;
	private static final float STRIP_H = 7;

	private final IntSupplier get;
	private final IntConsumer set;
	private final boolean alpha;
	private final BooleanSupplier chromaGet;
	private final Consumer<Boolean> chromaSet;
	private final TextField hex;
	private final Toggle chromaToggle;

	private float hue;
	private float sat;
	private float val;
	private float alphaF = 1f;
	private int last;
	private int drag; // 0 none, 1 square, 2 hue, 3 alpha
	private double tickAt;

	public ColorPicker(IntSupplier get, IntConsumer set, boolean alpha, BooleanSupplier chromaGet, Consumer<Boolean> chromaSet) {
		this.get = get;
		this.set = set;
		this.alpha = alpha;
		this.chromaGet = chromaGet;
		this.chromaSet = chromaSet;
		this.hex = add(new TextField("#RRGGBB").maxLength(alpha ? 9 : 7));
		this.hex.onEnter(this::applyHex);
		this.hex.onChange(s -> {
			String t = s.startsWith("#") ? s.substring(1) : s;
			if (t.length() == 6 || (alpha && t.length() == 8)) applyHex();
		});
		this.chromaToggle = chromaGet == null ? null : add(new Toggle(chromaGet, chromaSet));
		readColor(get.getAsInt());
		this.w = WIDTH;
		this.h = preferredHeight();
	}

	/** Rainbow colour cycling at {@code speed} turns per second, offset 0..1 for neighbours. Opaque. */
	public static int chroma(float speed, float offset) {
		double t = System.currentTimeMillis() / 1000.0 * speed + offset;
		float h = (float) (t - Math.floor(t));
		return hsv(h, 0.75f, 1f, 1f);
	}

	/** HSV (all 0..1) to ARGB. */
	public static int hsv(float h, float s, float v, float a) {
		float r;
		float g;
		float b;
		float hh = (h - (float) Math.floor(h)) * 6f;
		int i = (int) hh;
		float f = hh - i;
		float p = v * (1 - s);
		float q = v * (1 - s * f);
		float t = v * (1 - s * (1 - f));
		switch (i) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return (Math.round(a * 255) << 24) | (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
	}

	public float preferredHeight() {
		float hgt = PAD + SV_H + 6 + STRIP_H;
		if (alpha) hgt += 5 + STRIP_H;
		hgt += 7 + Tokens.H_SMALL; // hex field
		hgt += 6 + 11; // palette
		if (chromaToggle != null) hgt += 6 + 12;
		return hgt + PAD;
	}

	private void readColor(int argb) {
		last = argb;
		float r = (argb >> 16 & 255) / 255f;
		float g = (argb >> 8 & 255) / 255f;
		float b = (argb & 255) / 255f;
		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float d = max - min;
		val = max;
		sat = max <= 0 ? 0 : d / max;
		if (d > 0) {
			float hh;
			if (max == r) hh = ((g - b) / d) % 6f;
			else if (max == g) hh = (b - r) / d + 2f;
			else hh = (r - g) / d + 4f;
			hue = ((hh / 6f) % 1f + 1f) % 1f;
		}
		alphaF = (argb >>> 24) / 255f;
		if (!hex.isFocused()) hex.setValue(hexOf(argb));
	}

	private String hexOf(int argb) {
		return alpha ? String.format(Locale.ROOT, "#%08X", argb) : String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
	}

	private void apply() {
		int c = hsv(hue, sat, val, alpha ? alphaF : 1f);
		last = c;
		set.accept(c);
		if (!hex.isFocused()) hex.setValue(hexOf(c));
	}

	private void applyHex() {
		String t = hex.value().trim().replace("#", "");
		try {
			long v = Long.parseLong(t, 16);
			int c = t.length() <= 6 ? (int) (0xFF000000L | v) : (int) v;
			if (!alpha) c |= 0xFF000000;
			set.accept(c);
			readColor(c);
		} catch (NumberFormatException ignored) {
			// leave the colour as it is until the text is valid
		}
	}

	// ------------------------------------------------------------------ layout

	private float svY() {
		return y + PAD;
	}

	private float hueY() {
		return svY() + SV_H + 6;
	}

	private float alphaY() {
		return hueY() + STRIP_H + 5;
	}

	private float hexY() {
		return (alpha ? alphaY() + STRIP_H : hueY() + STRIP_H) + 7;
	}

	private float paletteY() {
		return hexY() + Tokens.H_SMALL + 6;
	}

	@Override
	protected void layout() {
		hex.bounds(x + PAD, hexY(), w - PAD * 2, Tokens.H_SMALL);
		if (chromaToggle != null) chromaToggle.bounds(x + w - PAD - Tokens.TOGGLE_W, paletteY() + 11 + 6, Tokens.TOGGLE_W, 12);
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean interactive() {
		return true;
	}

	@Override
	public CursorType cursor() {
		return CursorTypes.ARROW;
	}

	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		if (button != 0) return true;
		float ix = x + PAD;
		float iw = w - PAD * 2;
		drag = 0;
		if (lx >= ix && lx < ix + iw) {
			if (ly >= svY() && ly < svY() + SV_H) drag = 1;
			else if (ly >= hueY() - 1 && ly < hueY() + STRIP_H + 1) drag = 2;
			else if (alpha && ly >= alphaY() - 1 && ly < alphaY() + STRIP_H + 1) drag = 3;
		}
		if (drag != 0) {
			mouseDrag(lx, ly, button, 0, 0);
			return true;
		}
		// palette
		if (ly >= paletteY() && ly < paletteY() + 11) {
			int i = paletteIndex(lx);
			if (i >= 0) {
				int c = ColorSetting.PALETTE[i];
				if (alpha) c = (c & 0xFFFFFF) | (Math.round(alphaF * 255) << 24);
				set.accept(c);
				readColor(c);
				Sfx.click();
			}
		}
		return true;
	}

	private int paletteIndex(float lx) {
		int n = ColorSetting.PALETTE.length;
		float cell = (w - PAD * 2) / n;
		int i = (int) ((lx - x - PAD) / cell);
		return i >= 0 && i < n ? i : -1;
	}

	@Override
	public void mouseDrag(float lx, float ly, int button, double dx, double dy) {
		float ix = x + PAD;
		float iw = w - PAD * 2;
		float fx = clamp01((lx - ix) / iw);
		switch (drag) {
			case 1 -> {
				sat = fx;
				val = 1f - clamp01((ly - svY()) / SV_H);
			}
			case 2 -> hue = Math.min(0.9999f, fx);
			case 3 -> alphaF = fx;
			default -> {
				return;
			}
		}
		apply();
		double now = System.currentTimeMillis();
		if (now - tickAt > 60) {
			tickAt = now;
			Sfx.sliderTick(fx);
		}
	}

	@Override
	public void mouseUp(float lx, float ly, int button, boolean inside) {
		drag = 0;
	}

	private static float clamp01(float f) {
		return Math.max(0, Math.min(1, f));
	}

	// ------------------------------------------------------------------ drawing

	@Override
	protected void draw(Ctx c) {
		int now = get.getAsInt();
		if (now != last && drag == 0) readColor(now);
		GuiGraphicsExtractor g = c.g;
		Paint.shadow(g, x, y, w, h, Tokens.R_PANEL, 10, 3, Tokens.SHADOW);
		Paint.rect(g, x, y, w, h, Tokens.R_PANEL, 0xFA111418);
		Paint.outline(g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
		float ix = x + PAD;
		float iw = w - PAD * 2;

		// Saturation (left to right) and brightness (top to bottom) square for the current hue.
		Paint.gradientH(g, ix, svY(), iw, SV_H, Tokens.R_CONTROL, 0xFFFFFFFF, hsv(hue, 1, 1, 1));
		Paint.gradientV(g, ix, svY(), iw, SV_H, Tokens.R_CONTROL, 0x00000000, 0xFF000000);
		float kx = ix + sat * iw;
		float ky = svY() + (1 - val) * SV_H;
		Paint.ring(g, kx, ky, 3.5f, 1.2f, 0xFFFFFFFF);
		Paint.ring(g, kx, ky, 4.6f, 0.8f, 0x66000000);

		// Hue strip: six gradient pieces.
		float seg = iw / 6f;
		for (int i = 0; i < 6; i++) {
			float r = i == 0 || i == 5 ? STRIP_H / 2f : 0;
			int a = hsv(i / 6f, 1, 1, 1);
			int b = hsv((i + 1) / 6f, 1, 1, 1);
			if (r > 0) {
				// Ends get round caps; draw them as small pills under the gradient.
				Paint.pill(g, i == 0 ? ix : ix + iw - STRIP_H, hueY(), STRIP_H, STRIP_H, i == 0 ? a : b);
			}
			float sx = ix + i * seg + (i == 0 ? STRIP_H / 2f : 0);
			float sw = seg - (i == 0 || i == 5 ? STRIP_H / 2f : 0);
			Paint.gradientH(g, sx, hueY(), sw + (i < 5 ? 0.75f : 0), STRIP_H, 0, a, b);
		}
		knob(g, ix + hue * iw, hueY() + STRIP_H / 2f, hsv(hue, 1, 1, 1));

		if (alpha) {
			checker(g, ix, alphaY(), iw, STRIP_H);
			int solid = hsv(hue, sat, val, 1);
			Paint.gradientH(g, ix, alphaY(), iw, STRIP_H, STRIP_H / 2f, solid & 0xFFFFFF, solid);
			knob(g, ix + alphaF * iw, alphaY() + STRIP_H / 2f, solid);
		}

		// Palette
		int n = ColorSetting.PALETTE.length;
		float cell = iw / n;
		float py = paletteY();
		float mx = c.mouseX(this);
		float my = c.mouseY(this);
		for (int i = 0; i < n; i++) {
			int col = ColorSetting.PALETTE[i];
			float cx = ix + i * cell + cell / 2f;
			boolean hot = my >= py && my < py + 11 && paletteIndex(mx) == i;
			boolean cur = (last & 0xFFFFFF) == (col & 0xFFFFFF);
			Paint.circle(g, cx, py + 5.5f, hot ? 4.6f : 4f, col);
			if (cur) Paint.ring(g, cx, py + 5.5f, 5.6f, 0.9f, 0xFFFFFFFF);
		}
		if (chromaToggle != null) {
			float ry = paletteY() + 11 + 6;
			int rainbow = chroma(0.4f, 0);
			Text.drawMid(g, TextRole.LABEL, "Chroma", ix, ry + 6, Theme.mix(Tokens.TEXT_BODY, rainbow, chromaGet.getAsBoolean() ? 0.6f : 0f));
		}
	}

	private static void knob(GuiGraphicsExtractor g, float cx, float cy, int fill) {
		Paint.circle(g, cx, cy, 4.2f, 0xFFFFFFFF);
		Paint.circle(g, cx, cy, 3f, fill | 0xFF000000);
	}

	/** Grey checkerboard (shows through transparent colours). */
	static void checker(GuiGraphicsExtractor g, float x, float y, float w, float h) {
		Paint.rect(g, x, y, w, h, Math.min(h / 2f, Tokens.R_CONTROL), 0xFF9A9A9A);
		float s = Math.max(2, h / 2f);
		for (float yy = 0; yy < h - 0.01f; yy += s) {
			int row = (int) (yy / s);
			for (float xx = (row % 2) * s; xx < w - 0.01f; xx += s * 2) {
				Paint.rect(g, x + xx, y + yy, Math.min(s, w - xx), Math.min(s, h - yy), 0xFFDADADA);
			}
		}
	}
}
