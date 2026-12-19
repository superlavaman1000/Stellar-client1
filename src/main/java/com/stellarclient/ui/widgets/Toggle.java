package com.stellarclient.ui.widgets;

import com.stellarclient.hud.Theme;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Feather v2's switch: a 22 x 12 pill, knob sliding over ~150 ms, track and knob colours crossfading
 * (green when on). Reads its state from a supplier every frame, so it never goes stale.
 *
 * <pre>{@code
 * Toggle t = row.add(Toggle.of(Modules.SETTINGS.menuBlur));
 * Toggle u = new Toggle(() -> module.enabled, on -> module.setEnabled(on));
 * }</pre>
 */
public class Toggle extends Node {
	private final BooleanSupplier get;
	private final Consumer<Boolean> set;
	private final Spring knob = Spring.toggle();

	public Toggle(BooleanSupplier get, Consumer<Boolean> set) {
		this.get = get;
		this.set = set;
		this.w = Tokens.TOGGLE_W;
		this.h = Tokens.TOGGLE_H;
	}

	/** Bound to a setting; saving the config is the caller's job (or happens when the screen closes). */
	public static Toggle of(BooleanSetting setting) {
		return new Toggle(setting::get, setting::set);
	}

	public boolean value() {
		return get.getAsBoolean();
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
		boolean on = !get.getAsBoolean();
		set.accept(on);
		Sfx.toggle(on);
	}

	@Override
	protected void draw(Ctx c) {
		float t = knob.update(get.getAsBoolean() ? 1f : 0f, c.dt);
		float hv = hoverAmount();
		if (!enabled) Paint.pushAlpha(0.4f);
		// Centre a 22 x 12 switch in whatever box the parent gave it.
		float tw = Tokens.TOGGLE_W;
		float th = Tokens.TOGGLE_H;
		float tx = x + (w - tw) / 2f;
		float ty = y + (h - th) / 2f;
		int track = Theme.mix(Tokens.TOGGLE_OFF_TRACK, Tokens.TOGGLE_ON_TRACK, t);
		Paint.pill(c.g, tx, ty, tw, th, Theme.mix(track, Tokens.TEXT, 0.06f * hv));
		float k = Tokens.TOGGLE_KNOB;
		float inset = (th - k) / 2f;
		float kx = tx + inset + t * (tw - k - inset * 2);
		int knobColor = Theme.mix(Tokens.TOGGLE_OFF_KNOB, Tokens.TOGGLE_ON_KNOB, t);
		Paint.circle(c.g, kx + k / 2f, ty + th / 2f, k / 2f, Theme.mix(knobColor, 0xFFFFFFFF, 0.12f * hv));
		if (showFocusRing()) Paint.outline(c.g, tx - 1.5f, ty - 1.5f, tw + 3, th + 3, th / 2f + 1.5f, 1, Tokens.accent());
		if (!enabled) Paint.popAlpha();
	}
}
