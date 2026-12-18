package com.stellarclient.ui.widgets;

import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Icons;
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

/**
 * Feather's settings section: an accent chevron and bold title, then an outlined box of
 * {@link SettingRow}s in one or two columns. Clicking the header folds the box (height animates; put
 * sections in a {@link com.stellarclient.ui.core.Stack} so the ones below follow).
 *
 * <pre>{@code
 * CollapsibleSection s = stack.add(new CollapsibleSection("Appearance").columns(2));
 * s.row("Background", Toggle.of(m.background));
 * s.row("Scale", Slider.of(m.scale)).tooltip("Size of the element");
 * }</pre>
 */
public class CollapsibleSection extends Node {
	public static final float HEADER_H = 16;
	private static final float PAD_X = 10;
	private static final float PAD_Y = 6;
	private static final float COL_GAP = 24;

	private final Label title;
	private final List<SettingRow> rows = new ArrayList<>();
	private final Header header;
	private int columns = 1;
	private boolean open = true;
	private final Spring openSpring = Spring.smooth();
	private boolean snapped;

	public CollapsibleSection(String title) {
		this.title = new Label(title, TextRole.SUBTITLE);
		this.header = add(new Header());
	}

	/** 1 (default) or 2 columns of rows (one column when the box is too narrow for every label and control). */
	public CollapsibleSection columns(int n) {
		this.columns = Math.max(1, n);
		return this;
	}

	public CollapsibleSection open(boolean open) {
		this.open = open;
		return this;
	}

	public boolean isOpen() {
		return open;
	}

	/** Adds a labelled control row. Returns the row (for {@code .tooltip(...)}). */
	public SettingRow row(String label, Node control) {
		SettingRow r = add(new SettingRow(label, control));
		rows.add(r);
		return r;
	}

	public List<SettingRow> rows() {
		return rows;
	}

	private float bodyHeight() {
		int visible = 0;
		for (SettingRow r : rows) if (r.visible) visible++;
		int columns = columns();
		int lines = (visible + columns - 1) / columns;
		return lines == 0 ? 0 : PAD_Y * 2 + lines * Tokens.ROW + (lines - 1) * 2;
	}

	private float openAmount() {
		if (!snapped) {
			openSpring.snap(open ? 1 : 0);
			snapped = true;
		}
		return openSpring.value();
	}

	@Override
	public float prefHeight() {
		return HEADER_H + 4 + bodyHeight() * openAmount();
	}

	@Override
	protected void layout() {
		header.bounds(x, y, w, HEADER_H);
		float bx = x + PAD_X;
		float by = y + HEADER_H + 4 + PAD_Y;
		int columns = columns();
		float cw = (w - PAD_X * 2 - COL_GAP * (columns - 1)) / columns;
		int i = 0;
		for (SettingRow r : rows) {
			if (!r.visible) continue;
			int col = i % columns;
			int line = i / columns;
			r.bounds(bx + col * (cw + COL_GAP), by + line * (Tokens.ROW + 2), cw, Tokens.ROW);
			i++;
		}
	}

	/** The columns used at the current width: one when a row's label and control would not both fit. */
	private int columns() {
		if (columns == 1 || w <= 0) return columns;
		float cw = (w - PAD_X * 2 - COL_GAP * (columns - 1)) / columns;
		for (SettingRow r : rows) {
			if (r.visible && r.labelWidth() + r.control().prefWidth() + 8 > cw) return 1;
		}
		return columns;
	}

	@Override
	protected boolean clipsChildren() {
		return true;
	}

	/** Folded, only the header can take the keyboard focus (as only it takes the mouse, see {@link #pick}). */
	@Override
	protected boolean showsChild(com.stellarclient.ui.core.Node child) {
		return child == header || openAmount() >= 0.5f;
	}

	@Override
	public void render(Ctx c) {
		if (!visible) return;
		openAmount();
		openSpring.update(open ? 1 : 0, c.dt);
		super.render(c);
	}

	@Override
	protected void draw(Ctx c) {
		float t = openAmount();
		float boxY = y + HEADER_H + 4;
		float boxH = bodyHeight() * t;
		if (boxH > 1) Paint.outline(c.g, x, boxY, w, boxH, Tokens.R_PANEL, 1, Tokens.SECTION_OUTLINE);
	}

	@Override
	protected void renderChildren(Ctx c) {
		header.render(c);
		float t = openAmount();
		if (t < 0.01f) return;
		boolean clip = t < 0.999f;
		float boxY = y + HEADER_H + 4;
		if (clip) c.g.enableScissor((int) Math.floor(x), (int) Math.floor(boxY), (int) Math.ceil(x + w), (int) Math.ceil(boxY + bodyHeight() * t));
		if (clip) Paint.pushAlpha(t);
		for (SettingRow r : rows) r.render(c);
		if (clip) {
			Paint.popAlpha();
			c.g.disableScissor();
		}
	}

	@Override
	public com.stellarclient.ui.core.Node pick(float lx, float ly) {
		if (openAmount() < 0.5f) return header.pick(lx, ly);
		return super.pick(lx, ly);
	}

	/** The clickable title line. */
	private final class Header extends Node {
		private final Spring turn = Spring.hover();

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
			open = !open;
			Sfx.toggle(open);
		}

		@Override
		protected void draw(Ctx c) {
			float hv = hoverAmount();
			float a = turn.update(open ? 0 : 1, c.dt);
			float cx = x + 4;
			float cy = y + h / 2f;
			c.g.pose().pushMatrix();
			c.g.pose().translate(cx, cy);
			c.g.pose().rotate((float) (-Math.PI / 2) * a);
			Icons.drawCentered(c.g, Icons.CHEVRON_DOWN, Icons.Weight.BOLD, 0, 0, 7, Tokens.accent());
			c.g.pose().popMatrix();
			title.drawMid(c.g, x + 12, cy, Theme.mix(Tokens.g(0xFFEDEDED), Tokens.TEXT, hv));
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, Tokens.R_CONTROL + 1.5f, 1, Tokens.accent());
		}
	}
}
