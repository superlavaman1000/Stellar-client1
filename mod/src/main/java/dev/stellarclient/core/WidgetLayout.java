package dev.stellarclient.core;

/**
 * Where a HUD widget sits. Stored relative to an anchor so a widget pinned to the right edge stays
 * there when the window, GUI scale or aspect ratio changes; {@link #resolve} always clamps into view.
 */
public final class WidgetLayout {
	public static final float MIN_SCALE = 0.5f;
	public static final float MAX_SCALE = 3.0f;

	public Anchor anchor = Anchor.TOP_LEFT;
	public int x;
	public int y;
	public float scale = 1.0f;
	public boolean locked;
	public boolean hidden;

	public WidgetLayout() {
	}

	public WidgetLayout(Anchor anchor, int x, int y) {
		this.anchor = anchor;
		this.x = x;
		this.y = y;
	}

	public WidgetLayout copy() {
		WidgetLayout c = new WidgetLayout(anchor, x, y);
		c.scale = scale;
		c.locked = locked;
		c.hidden = hidden;
		return c;
	}

	/** Repairs values from hand-edited or older config files. */
	public void sanitize() {
		if (anchor == null) {
			anchor = Anchor.TOP_LEFT;
		}
		if (Float.isNaN(scale) || Float.isInfinite(scale)) {
			scale = 1.0f;
		}
		scale = clampScale(scale);
	}

	public static float clampScale(float s) {
		return Math.max(MIN_SCALE, Math.min(MAX_SCALE, s));
	}

	/** On-screen rectangle for a widget of size {@code w x h} (already scaled), clamped inside the screen. */
	public Rect resolve(int screenW, int screenH, int w, int h) {
		int left = switch (anchor.h) {
			case 0 -> x;
			case 1 -> screenW / 2 + x - w / 2;
			default -> screenW - x - w;
		};
		int top = switch (anchor.v) {
			case 0 -> y;
			case 1 -> screenH / 2 + y - h / 2;
			default -> screenH - y - h;
		};
		return new Rect(clamp(left, screenW - w), clamp(top, screenH - h), w, h);
	}

	/**
	 * Rebuilds the layout from an absolute rectangle, choosing the anchor from the screen third the widget's
	 * centre falls in. Keeps scale, lock and hidden flags.
	 */
	public void setFromRect(Rect r, int screenW, int screenH) {
		int left = clamp(r.x(), screenW - r.w());
		int top = clamp(r.y(), screenH - r.h());
		int cx = left + r.w() / 2;
		int cy = top + r.h() / 2;
		int h = cx < screenW / 3 ? 0 : (cx > screenW * 2 / 3 ? 2 : 1);
		int v = cy < screenH / 3 ? 0 : (cy > screenH * 2 / 3 ? 2 : 1);
		anchor = Anchor.of(h, v);
		x = switch (h) {
			case 0 -> left;
			case 1 -> left + r.w() / 2 - screenW / 2;
			default -> screenW - left - r.w();
		};
		y = switch (v) {
			case 0 -> top;
			case 1 -> top + r.h() / 2 - screenH / 2;
			default -> screenH - top - r.h();
		};
	}

	private static int clamp(int pos, int max) {
		if (max <= 0) {
			return 0;
		}
		return Math.max(0, Math.min(max, pos));
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof WidgetLayout l && l.anchor == anchor && l.x == x && l.y == y
			&& Float.compare(l.scale, scale) == 0 && l.locked == locked && l.hidden == hidden;
	}

	@Override
	public int hashCode() {
		return java.util.Objects.hash(anchor, x, y, scale, locked, hidden);
	}

	@Override
	public String toString() {
		return anchor + "(" + x + "," + y + ") x" + scale + (locked ? " locked" : "") + (hidden ? " hidden" : "");
	}
}
