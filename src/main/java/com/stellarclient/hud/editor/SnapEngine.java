package com.stellarclient.hud.editor;

import java.util.ArrayList;
import java.util.List;

/**
 * Works out where a dragged HUD element should snap: screen edges, the edge margin, the screen centre,
 * and the edges and centres of the other visible elements. Each axis snaps on its own, to the nearest
 * candidate within reach, and reports the guide lines to draw.
 */
public final class SnapEngine {
	/** Magnet radius: how close (in GUI pixels) an edge has to be before it snaps (Feather uses 6). */
	public static final int REACH = 6;
	/** The radius in use: "Snap distance" on the Customize page (REACH by default). */
	public static int reach = REACH;
	/** The default distance HUD elements keep from the screen edge. */
	public static final int MARGIN = 4;
	/** Gap left between two elements stacked next to each other. */
	public static final int GAP = 2;

	/** A rectangle on screen: another element, or the screen itself. */
	public record Box(int x, int y, int w, int h, Object owner) {
		int right() {
			return x + w;
		}

		int bottom() {
			return y + h;
		}

		int cx() {
			return x + w / 2;
		}

		int cy() {
			return y + h / 2;
		}
	}

	/**
	 * A line to show: vertical when vertical is true, at pos, drawn brightly from start to end (the span
	 * between the two things being lined up) and faintly across the rest of the screen.
	 * target is the element being lined up with, or null for the screen.
	 */
	public record Guide(boolean vertical, int pos, int start, int end, Object target, boolean centre) {
		public String key() {
			return (vertical ? "v" : "h") + pos;
		}
	}

	public record Result(int x, int y, List<Guide> guides) {
		public boolean snapped() {
			return !guides.isEmpty();
		}
	}

	private SnapEngine() {
	}

	private static final class Best {
		int dist = Integer.MAX_VALUE;
		int value;
		Guide guide;

		/** current/wanted: the edge being compared; result: the top-left that lines them up. */
		void offer(int current, int wanted, int result, Guide g) {
			int d = Math.abs(current - wanted);
			if (d <= reach && d < dist) {
				dist = d;
				value = result;
				guide = g;
			}
		}

		void offer(int current, int wanted, Guide g) {
			offer(current, wanted, wanted, g);
		}
	}

	/** Snaps a box of size w x h whose top-left would be at (x, y). */
	public static Result snap(int x, int y, int w, int h, int screenW, int screenH, List<Box> others) {
		Best bx = new Best();
		Best by = new Best();
		int fullTop = 0, fullBottom = screenH, fullLeft = 0, fullRight = screenW;

		// Screen: edges, the usual margin, and the centre lines.
		bx.offer(x, 0, new Guide(true, 0, fullTop, fullBottom, null, false));
		bx.offer(x + w, screenW, screenW - w, new Guide(true, screenW - 1, fullTop, fullBottom, null, false));
		bx.offer(x, MARGIN, new Guide(true, MARGIN, fullTop, fullBottom, null, false));
		bx.offer(x + w, screenW - MARGIN, screenW - MARGIN - w, new Guide(true, screenW - MARGIN - 1, fullTop, fullBottom, null, false));
		bx.offer(x + w / 2, screenW / 2, screenW / 2 - w / 2, new Guide(true, screenW / 2, fullTop, fullBottom, null, true));
		by.offer(y, 0, new Guide(false, 0, fullLeft, fullRight, null, false));
		by.offer(y + h, screenH, screenH - h, new Guide(false, screenH - 1, fullLeft, fullRight, null, false));
		by.offer(y, MARGIN, new Guide(false, MARGIN, fullLeft, fullRight, null, false));
		by.offer(y + h, screenH - MARGIN, screenH - MARGIN - h, new Guide(false, screenH - MARGIN - 1, fullLeft, fullRight, null, false));
		by.offer(y + h / 2, screenH / 2, screenH / 2 - h / 2, new Guide(false, screenH / 2, fullLeft, fullRight, null, true));
		Best ex = new Best();
		Best ey = new Best();
		for (Box o : others) {
			int spanTop = Math.min(y, o.y), spanBottom = Math.max(y + h, o.bottom());
			int spanLeft = Math.min(x, o.x), spanRight = Math.max(x + w, o.right());
			// Line up left edges, right edges, centres, or sit just beside.
			ex.offer(x, o.x, new Guide(true, o.x, spanTop, spanBottom, o.owner, false));
			ex.offer(x, o.right() - w, new Guide(true, o.right() - 1, spanTop, spanBottom, o.owner, false));
			ex.offer(x, o.cx() - w / 2, new Guide(true, o.cx(), spanTop, spanBottom, o.owner, true));
			ex.offer(x, o.right() + GAP, new Guide(true, o.right() + GAP / 2, spanTop, spanBottom, o.owner, false));
			ex.offer(x, o.x - GAP - w, new Guide(true, o.x - GAP / 2 - 1, spanTop, spanBottom, o.owner, false));
			// Tops, bottoms, centres, or stacked just above / below.
			ey.offer(y, o.y, new Guide(false, o.y, spanLeft, spanRight, o.owner, false));
			ey.offer(y, o.bottom() - h, new Guide(false, o.bottom() - 1, spanLeft, spanRight, o.owner, false));
			ey.offer(y, o.cy() - h / 2, new Guide(false, o.cy(), spanLeft, spanRight, o.owner, true));
			ey.offer(y, o.bottom() + GAP, new Guide(false, o.bottom() + GAP / 2, spanLeft, spanRight, o.owner, false));
			ey.offer(y, o.y - GAP - h, new Guide(false, o.y - GAP / 2 - 1, spanLeft, spanRight, o.owner, false));
		}

		List<Guide> guides = new ArrayList<>(2);
		int nx = x, ny = y;
		// Prefer whichever is closer; an element edge wins a tie, since lining things up is what people want.
		if (ex.guide != null && (bx.guide == null || ex.dist <= bx.dist)) {
			nx = ex.value;
			guides.add(ex.guide);
		} else if (bx.guide != null) {
			nx = bx.value;
			guides.add(bx.guide);
		}
		if (ey.guide != null && (by.guide == null || ey.dist <= by.dist)) {
			ny = ey.value;
			guides.add(ey.guide);
		} else if (by.guide != null) {
			ny = by.value;
			guides.add(by.guide);
		}
		return new Result(nx, ny, guides);
	}
}
