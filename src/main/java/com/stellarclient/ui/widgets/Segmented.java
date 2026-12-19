package com.stellarclient.ui.widgets;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.hud.Theme;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Label;
import com.stellarclient.ui.text.TextRole;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.input.KeyEvent;

/**
 * A row of joined options, one chosen (the accent block slides between them). For 2 to 5 short choices;
 * use a {@link Dropdown} for more. Left/Right arrows change the choice when focused.
 *
 * <pre>{@code
 * row.add(Segmented.of(module.mode));                                // a ModeSetting
 * row.add(new Segmented(List.of("Left", "Right"), () -> side, s -> side = s));
 * }</pre>
 */
public class Segmented extends Node {
	private final List<String> options;
	private final List<Label> labels = new ArrayList<>();
	private final Supplier<String> get;
	private final Consumer<String> set;
	private final Spring slide = Spring.toggle();
	private boolean snapped;
	private float padX = 7;

	public Segmented(List<String> options, Supplier<String> get, Consumer<String> set) {
		this.options = List.copyOf(options);
		this.get = get;
		this.set = set;
		for (String o : options) labels.add(new Label(o, TextRole.CAPTION));
		this.h = Tokens.H_SMALL;
		this.w = prefWidth();
	}

	public static Segmented of(ModeSetting s) {
		return new Segmented(s.options(), s::get, s::set);
	}

	@Override
	public float prefWidth() {
		float max = 0;
		for (Label l : labels) max = Math.max(max, l.width());
		return (float) Math.ceil((max + padX * 2) * options.size() + 2);
	}

	private int index() {
		int i = options.indexOf(get.get());
		return Math.max(0, i);
	}

	private float cellW() {
		return (w - 2) / options.size();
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
		if (!inside) return;
		int i = (int) ((lx - x - 1) / cellW());
		choose(Math.max(0, Math.min(options.size() - 1, i)));
	}

	private void choose(int i) {
		if (i == index()) return;
		set.accept(options.get(i));
		Sfx.tab();
	}

	@Override
	public void activate() {
		choose((index() + 1) % options.size());
	}

	@Override
	public boolean keyDown(KeyEvent e) {
		if (e.key() == InputConstants.KEY_LEFT) {
			choose(Math.max(0, index() - 1));
			return true;
		}
		if (e.key() == InputConstants.KEY_RIGHT) {
			choose(Math.min(options.size() - 1, index() + 1));
			return true;
		}
		return false;
	}

	@Override
	protected void draw(Ctx c) {
		if (!enabled) Paint.pushAlpha(0.4f);
		float r = Tokens.R_CONTROL;
		Paint.rect(c.g, x, y, w, h, r, Tokens.RAISED);
		int sel = index();
		if (!snapped) {
			slide.snap(sel);
			snapped = true;
		}
		float pos = slide.update(sel, c.dt);
		float cw = cellW();
		Paint.rect(c.g, x + 1 + pos * cw, y + 1, cw, h - 2, Math.max(0, r - 0.5f), Tokens.accent());
		float hoverX = c.mouseX(this);
		int hot = isHovered() ? (int) ((hoverX - x - 1) / cw) : -1;
		for (int i = 0; i < options.size(); i++) {
			float cx = x + 1 + i * cw;
			float near = Math.max(0, 1 - Math.abs(pos - i));
			if (i == hot && i != sel) Paint.rect(c.g, cx, y + 1, cw, h - 2, Math.max(0, r - 0.5f), Tokens.g(0x14FFFFFF));
			int col = Theme.mix(i == hot ? Tokens.TEXT_BODY : Tokens.TEXT_MUTED, Tokens.onAccent(), near);
			labels.get(i).drawCentered(c.g, cx + cw / 2f, y + h / 2f, col);
		}
		if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
		if (!enabled) Paint.popAlpha();
	}
}
