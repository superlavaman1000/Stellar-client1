package dev.stellarclient.core;

/** Nine screen anchors. Offsets are measured inward from the anchored edge, or signed from a centre line. */
public enum Anchor {
	TOP_LEFT(0, 0), TOP_CENTER(1, 0), TOP_RIGHT(2, 0),
	MIDDLE_LEFT(0, 1), CENTER(1, 1), MIDDLE_RIGHT(2, 1),
	BOTTOM_LEFT(0, 2), BOTTOM_CENTER(1, 2), BOTTOM_RIGHT(2, 2);

	/** 0 = left, 1 = centre, 2 = right. */
	public final int h;
	/** 0 = top, 1 = middle, 2 = bottom. */
	public final int v;

	Anchor(int h, int v) {
		this.h = h;
		this.v = v;
	}

	public static Anchor of(int h, int v) {
		for (Anchor a : values()) {
			if (a.h == h && a.v == v) {
				return a;
			}
		}
		throw new IllegalArgumentException("bad anchor " + h + "," + v);
	}

	public String label() {
		String s = name().toLowerCase().replace('_', ' ');
		return Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}
}
