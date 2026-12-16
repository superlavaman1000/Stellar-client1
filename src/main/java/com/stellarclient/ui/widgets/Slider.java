package com.stellarclient.ui.widgets;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.hud.Theme;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import net.minecraft.client.input.KeyEvent;

/**
 * Feather v2's slider: a value chip, a hairline track with an accent fill and a round accent knob that
 * grows while hovered or dragged. Drag or click the track; arrow keys step (Shift for 10 steps).
 * A soft tick sounds on each step, pitched by the value.
 *
 * <pre>{@code
 * Slider s = Slider.of(Modules.SETTINGS.uiVolume);
 * Slider t = new Slider(0, 1, 0.05, () -> scale, v -> scale = v).format(v -> Math.round(v * 100) + "%");
 * }</pre>
 * Preferred width = chip + gap + {@link Tokens#SLIDER_TRACK_W}; any width works (the track fills it).
 */
public class Slider extends Node {
	private final double min;
	private final double max;
	private final double step;
	private final DoubleSupplier get;
	private final DoubleConsumer set;
	private DoubleFunction<String> format;
	private final Spring knobGrow = Spring.hover();
	private final Spring fill = Spring.smooth();
	private boolean dragging;
	private long lastStep = Long.MIN_VALUE;

	public Slider(double min, double max, double step, DoubleSupplier get, DoubleConsumer set) {
		this.min = min;
		this.max = max;
		this.step = step;
		this.get = get;
		this.set = set;
		this.format = v -> step >= 1 ? Long.toString(Math.round(v)) : String.format(Locale.ROOT, step >= 0.1 ? "%.1f" : "%.2f", v);
		this.w = Tokens.SLIDER_CHIP_W + 6 + Tokens.SLIDER_TRACK_W;
		this.h = Tokens.H_SMALL;
	}

	/** Bound to a setting (range, step and suffix come from it). */
	public static Slider of(NumberSetting s) {
		Slider slider = new Slider(s.min(), s.max(), s.step(), s::get, s::set);
		slider.format = v -> {
			String f = s.format();
			return f.length() > 7 ? f.substring(0, 7) : f;
		};
		return slider;
	}

	public Slider format(DoubleFunction<String> format) {
		this.format = format;
		return this;
	}

	private double fraction() {
		return max == min ? 0 : (get.getAsDouble() - min) / (max - min);
	}

	private float trackX() {
		return x + chipW() + 6;
	}

	private float chipW() {
		return Math.max(Tokens.SLIDER_CHIP_W, Text.width(TextRole.CAPTION, format.apply(max)) + 6);
	}

	private float trackW() {
		return Math.max(10, w - chipW() - 6);
	}

	private void setFromX(float lx) {
		double f = Math.max(0, Math.min(1, (lx - trackX()) / trackW()));
		apply(min + f * (max - min));
	}

	private void apply(double v) {
		v = Math.max(min, Math.min(max, Math.round((v - min) / step) * step + min));
		double before = get.getAsDouble();
		set.accept(v);
		long stepIndex = Math.round((get.getAsDouble() - min) / step);
		if (Math.abs(get.getAsDouble() - before) > 1e-9 && stepIndex != lastStep) {
			lastStep = stepIndex;
			Sfx.sliderTick(fraction());
		}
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
	public CursorType cursor() {
		return dragging ? CursorTypes.RESIZE_EW : CursorTypes.POINTING_HAND;
	}

	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		if (button != 0 || lx < trackX() - 4) return false;
		dragging = true;
		setFromX(lx);
		return true;
	}

	@Override
	public void mouseDrag(float lx, float ly, int button, double dx, double dy) {
		if (dragging) setFromX(lx);
	}

	@Override
	public void mouseUp(float lx, float ly, int button, boolean inside) {
		dragging = false;
	}

	@Override
	public boolean keyDown(KeyEvent e) {
		int k = e.key();
		double mult = e.hasShiftDown() ? 10 : 1;
		if (k == InputConstants.KEY_LEFT || k == InputConstants.KEY_DOWN) {
			apply(get.getAsDouble() - step * mult);
			return true;
		}
		if (k == InputConstants.KEY_RIGHT || k == InputConstants.KEY_UP) {
			apply(get.getAsDouble() + step * mult);
			return true;
		}
		return false;
	}

	@Override
	protected void draw(Ctx c) {
		if (!enabled) Paint.pushAlpha(0.4f);
		float midY = y + h / 2f;
		float cw = chipW();
		float ch = Tokens.SLIDER_CHIP_H;
		Paint.rect(c.g, x, midY - ch / 2f, cw, ch, Tokens.R_CONTROL, Tokens.RAISED);
		Text.drawCentered(c.g, TextRole.CAPTION, format.apply(get.getAsDouble()), x + cw / 2f, midY, Tokens.TEXT);

		float tx = trackX();
		float tw = trackW();
		float f = fill.update((float) fraction(), c.dt);
		if (dragging) fill.snap((float) fraction());
		Paint.pill(c.g, tx, midY - 1, tw, 2, Tokens.SLIDER_TRACK);
		Paint.pill(c.g, tx, midY - 1, Math.max(2, tw * f), 2, Tokens.accent());
		float grow = knobGrow.update(hovered || dragging ? 1 : 0, c.dt);
		float kr = Tokens.SLIDER_KNOB / 2f + grow;
		float kx = tx + tw * f;
		if (grow > 0.01f) Paint.circle(c.g, kx, midY, kr + 2.5f * grow, Theme.withAlpha(Tokens.accent(), Math.round(0x38 * grow)));
		Paint.circle(c.g, kx, midY, kr, Theme.mix(Tokens.accent(), Tokens.accentHover(), grow));
		if (showFocusRing()) Paint.ring(c.g, kx, midY, kr + 2f, 1, Tokens.TEXT);
		if (!enabled) Paint.popAlpha();
	}
}
