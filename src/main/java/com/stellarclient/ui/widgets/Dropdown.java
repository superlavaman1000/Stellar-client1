package com.stellarclient.ui.widgets;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.hud.Theme;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.Overlay;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.UiRoot;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Label;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.input.KeyEvent;

/**
 * A box showing the current choice and a caret; click (or Enter) opens a list under it. Up/Down move,
 * Enter picks, Esc closes. Lists longer than 8 rows scroll.
 *
 * <pre>{@code
 * row.add(Dropdown.of(module.mode));                               // a ModeSetting
 * row.add(new Dropdown(List.of("Low", "High"), () -> q, v -> q = v)).size(80, Tokens.H_SMALL);
 * }</pre>
 */
public class Dropdown extends Node {
	private static final float ROW_H = 15;
	private static final int MAX_ROWS = 8;
	private final List<String> options;
	private final Supplier<String> get;
	private final Consumer<String> set;
	private final Label current = new Label("", TextRole.LABEL);
	private final Spring caret = Spring.hover();
	private ListOverlay open;

	public Dropdown(List<String> options, Supplier<String> get, Consumer<String> set) {
		this.options = List.copyOf(options);
		this.get = get;
		this.set = set;
		this.h = Tokens.H_SMALL;
		this.w = prefWidth();
	}

	public static Dropdown of(ModeSetting s) {
		return new Dropdown(s.options(), s::get, s::set);
	}

	@Override
	public float prefWidth() {
		float max = 0;
		for (String o : options) max = Math.max(max, Text.width(TextRole.LABEL, o));
		return (float) Math.ceil(max + 8 + 14);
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
		open = new ListOverlay();
		r.open(open);
		float lh = Math.min(options.size(), MAX_ROWS) * ROW_H + 4;
		float lw = Math.max(w, prefWidth());
		open.placeNear(x - scrollOffsetX(), y - scrollOffsetY(), w, h, lw, lh, r.width(), r.height());
		r.focus(open);
		open.reveal();
	}

	@Override
	public boolean keyDown(KeyEvent e) {
		if (e.key() == InputConstants.KEY_DOWN || e.key() == InputConstants.KEY_UP) {
			int i = options.indexOf(get.get()) + (e.key() == InputConstants.KEY_DOWN ? 1 : -1);
			if (i >= 0 && i < options.size()) {
				set.accept(options.get(i));
				Sfx.tab();
			}
			return true;
		}
		return false;
	}

	@Override
	protected void draw(Ctx c) {
		float hv = hoverAmount();
		if (!enabled) Paint.pushAlpha(0.4f);
		float r = Tokens.R_CONTROL;
		Paint.rect(c.g, x, y, w, h, r, Theme.mix(Tokens.RAISED, Tokens.RAISED_HOVER, hv));
		if (isOpen()) Paint.outline(c.g, x, y, w, h, r, 1, Tokens.accent());
		current.set(get.get());
		current.drawEllipsized(c.g, x + 5, y + h / 2f, w - 19, Theme.mix(Tokens.TEXT_BODY, Tokens.TEXT, hv));
		float turn = caret.update(isOpen() ? 1 : 0, c.dt);
		float cs = 7;
		float cx = x + w - 5 - cs / 2f;
		float cy = y + h / 2f;
		c.g.pose().pushMatrix();
		c.g.pose().translate(cx, cy);
		c.g.pose().rotate((float) Math.PI * turn);
		Icons.drawCentered(c.g, Icons.CHEVRON_DOWN, Icons.Weight.BOLD, 0, 0, cs, Tokens.TEXT_MUTED);
		c.g.pose().popMatrix();
		if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
		if (!enabled) Paint.popAlpha();
	}

	/** The open list. */
	private final class ListOverlay extends Overlay {
		private final ScrollPanel scroll = add(new ScrollPanel());
		private int highlight = Math.max(0, options.indexOf(get.get()));

		ListOverlay() {
			dismissOnOutside = true;
			for (int i = 0; i < options.size(); i++) scroll.add(new Row(i));
		}

		void reveal() {
			scroll.reveal(scroll.y + 2 + highlight * ROW_H, scroll.y + 2 + (highlight + 1) * ROW_H);
		}

		@Override
		protected void layout() {
			scroll.bounds(x, y, w, h);
			for (int i = 0; i < scroll.children().size(); i++) {
				scroll.children().get(i).bounds(x + 2, y + 2 + i * ROW_H, w - 4, ROW_H);
			}
			scroll.bottomPad = 2;
			scroll.fitContent();
		}

		@Override
		public boolean focusable() {
			return true;
		}

		@Override
		public boolean keyDown(KeyEvent e) {
			int k = e.key();
			if (k == InputConstants.KEY_DOWN || k == InputConstants.KEY_UP) {
				highlight = Math.floorMod(highlight + (k == InputConstants.KEY_DOWN ? 1 : -1), options.size());
				reveal();
				Sfx.hover();
				return true;
			}
			if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER || k == InputConstants.KEY_SPACE) {
				choose(highlight);
				return true;
			}
			return false;
		}

		void choose(int i) {
			set.accept(options.get(i));
			Sfx.click();
			close();
			UiRoot r = Dropdown.this.root();
			if (r != null) r.focus(Dropdown.this);
		}

		@Override
		protected void draw(Ctx c) {
			Paint.shadow(c.g, x, y, w, h, Tokens.R_PANEL, 8, 3, Tokens.SHADOW);
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.POPOVER);
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
		}

		private final class Row extends Node {
			private final int index;
			private final Label label;

			Row(int index) {
				this.index = index;
				this.label = new Label(options.get(index), TextRole.LABEL);
			}

			@Override
			public boolean interactive() {
				return true;
			}

			@Override
			public boolean mouseDown(float lx, float ly, int button) {
				return button == 0;
			}

			@Override
			public void mouseUp(float lx, float ly, int button, boolean inside) {
				if (inside) choose(index);
			}

			@Override
			protected void draw(Ctx c) {
				if (isHovered()) highlight = index;
				boolean chosen = options.get(index).equals(get.get());
				if (highlight == index) Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, Tokens.g(0x1AFFFFFF));
				label.drawEllipsized(c.g, x + 5, y + h / 2f, w - 18, chosen ? Tokens.TEXT : Tokens.TEXT_BODY);
				if (chosen) Icons.drawCentered(c.g, Icons.CHECK, Icons.Weight.BOLD, x + w - 7, y + h / 2f, 7, Tokens.accent());
			}
		}
	}
}
