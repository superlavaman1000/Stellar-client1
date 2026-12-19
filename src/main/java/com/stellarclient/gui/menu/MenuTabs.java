package com.stellarclient.gui.menu;

import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

/**
 * Feather's tab row above the mod menu panel: square icon tabs, and the active one grown into an accent
 * pill with its icon and CAPS label. When another tab becomes active the pills glide (width springs), so
 * the row reads as one control. Tabs that open their own screen (Edit HUD, Wardrobe...) are never active.
 */
public final class MenuTabs extends Node {
	public static final float H = 20;
	private static final float GAP = 4;
	private static final float TRACKING = 0.6f;

	private final List<Tab> tabs = new ArrayList<>();

	public Tab add(String icon, String label, Runnable onClick, BooleanSupplier active) {
		Tab t = add(new Tab(icon, label, onClick, active));
		tabs.add(t);
		t.tooltip(label);
		return t;
	}

	public List<Tab> tabs() {
		return tabs;
	}

	@Override
	public float prefWidth() {
		float sum = 0;
		for (Tab t : tabs) if (t.visible) sum += t.targetWidth() + GAP;
		return Math.max(0, sum - GAP);
	}

	@Override
	protected void layout() {
		float cx = x;
		for (Tab t : tabs) {
			if (!t.visible) continue;
			float tw = t.currentWidth();
			t.bounds(cx, y, tw, h);
			cx += tw + GAP;
		}
	}

	@Override
	public void render(Ctx c) {
		for (Tab t : tabs) t.step(c.dt);
		layout();
		super.render(c);
	}

	/** One tab: icon only, or icon + label while active. */
	public static final class Tab extends Node {
		private final String icon;
		private final String label;
		private final Runnable onClick;
		private final BooleanSupplier active;
		private final Spring grow = Spring.smooth();
		private IntSupplier badge = () -> 0;
		private boolean started;

		Tab(String icon, String label, Runnable onClick, BooleanSupplier active) {
			this.icon = icon;
			this.label = label.toUpperCase(Locale.ROOT);
			this.onClick = onClick;
			this.active = active == null ? () -> false : active;
			this.h = H;
		}

		/** A red count bubble (friend requests...). */
		public Tab badge(IntSupplier count) {
			this.badge = count;
			return this;
		}

		public boolean isActive() {
			return active.getAsBoolean();
		}

		float targetWidth() {
			return isActive() ? fullWidth() : H;
		}

		private float fullWidth() {
			return (float) Math.ceil(8 + Tokens.ICON_MD + 5 + Text.widthTracked(TextRole.STRONG, label, TRACKING) + 9);
		}

		void step(float dt) {
			float target = isActive() ? 1 : 0;
			if (!started) {
				grow.snap(target);
				started = true;
			}
			grow.update(target, dt);
		}

		float currentWidth() {
			return H + (fullWidth() - H) * Math.max(0, Math.min(1, grow.value()));
		}

		@Override
		public String tooltip() {
			// The active pill already says what it is.
			return isActive() ? null : super.tooltip();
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
			if (!isActive()) Sfx.tab();
			if (onClick != null) onClick.run();
		}

		@Override
		protected void draw(Ctx c) {
			float hv = hoverAmount();
			float g = Math.max(0, Math.min(1, grow.value()));
			float r = Tokens.R_CONTROL + 1;
			int idle = Theme.mix(Tokens.SURFACE, Tokens.RAISED_HOVER, hv);
			int on = Theme.mix(Tokens.accent(), Tokens.accentHover(), hv);
			Paint.rect(c.g, x, y, w, h, r, Theme.mix(idle, on, g));
			if (g < 0.99f) Paint.outline(c.g, x, y, w, h, r, 1, Theme.withAlpha(Tokens.TEXT, Math.round(0x14 * (1 - g))));
			float iconX = x + (H - Tokens.ICON_MD) / 2f + (8 - (H - Tokens.ICON_MD) / 2f) * g;
			int fg = Theme.mix(Theme.mix(Tokens.g(0xFFC9CBCE), Tokens.TEXT, hv), Tokens.onAccent(), g);
			Icons.draw(c.g, icon, g > 0.5f ? Icons.Weight.FILL : Icons.Weight.BOLD, iconX, y + (h - Tokens.ICON_MD) / 2f, Tokens.ICON_MD, fg);
			if (g > 0.05f) {
				float tx = iconX + Tokens.ICON_MD + 5;
				float room = x + w - 6 - tx;
				if (room > 4) {
					c.g.enableScissor((int) Math.floor(tx), (int) Math.floor(y), (int) Math.ceil(x + w - 4), (int) Math.ceil(y + h));
					Text.drawTracked(c.g, TextRole.STRONG, label, tx, y + h / 2f, TRACKING, Theme.withAlpha(Tokens.onAccent(), Math.round(255 * g)));
					c.g.disableScissor();
				}
			}
			int n = badge.getAsInt();
			if (n > 0) {
				String s = n > 9 ? "9+" : Integer.toString(n);
				float bw = Math.max(9, Text.width(TextRole.CAPTION, s) + 5);
				Paint.pill(c.g, x + w - bw + 3, y - 3, bw, 9, Tokens.DANGER);
				Text.drawCentered(c.g, TextRole.CAPTION, s, x + w - bw / 2f + 3, y + 1.5f, 0xFFFFFFFF);
			}
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
		}
	}
}
