package dev.stellarclient.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WidgetLayoutTest {
	private static void assertInside(Rect r, int sw, int sh) {
		assertTrue(r.x() >= 0 && r.y() >= 0, "negative position " + r);
		assertTrue(r.right() <= sw && r.bottom() <= sh, r + " outside " + sw + "x" + sh);
	}

	@Test
	void topLeftOffsetsAreDistancesFromTheCorner() {
		Rect r = new WidgetLayout(Anchor.TOP_LEFT, 8, 8).resolve(960, 540, 40, 10);
		assertEquals(new Rect(8, 8, 40, 10), r);
	}

	@Test
	void rightAnchoredWidgetFollowsTheRightEdgeWhenWindowShrinks() {
		WidgetLayout l = new WidgetLayout(Anchor.TOP_RIGHT, 8, 8);
		assertEquals(960 - 8 - 50, l.resolve(960, 540, 50, 20).x());
		assertEquals(683 - 8 - 50, l.resolve(683, 384, 50, 20).x());
	}

	@Test
	void bottomCenterIsSignedFromTheCentreLine() {
		Rect r = new WidgetLayout(Anchor.BOTTOM_CENTER, 120, 2).resolve(960, 540, 40, 60);
		assertEquals(480 + 120 - 20, r.x());
		assertEquals(540 - 2 - 60, r.y());
	}

	@Test
	void offscreenOffsetsAreClampedIntoView() {
		WidgetLayout l = new WidgetLayout(Anchor.TOP_LEFT, 900, 500);
		Rect r = l.resolve(683, 384, 56, 84);
		assertInside(r, 683, 384);
		assertEquals(683 - 56, r.x());
		assertEquals(384 - 84, r.y());
	}

	@Test
	void negativeOffsetsAreClamped() {
		Rect r = new WidgetLayout(Anchor.BOTTOM_RIGHT, -40, -40).resolve(320, 240, 30, 30);
		assertInside(r, 320, 240);
	}

	@Test
	void widgetLargerThanScreenPinsToOrigin() {
		Rect r = new WidgetLayout(Anchor.CENTER, 0, 0).resolve(100, 80, 300, 200);
		assertEquals(0, r.x());
		assertEquals(0, r.y());
	}

	@Test
	void everyAnchorStaysInBoundsAcrossResolutionsAndScales() {
		int[][] screens = {{960, 540}, {683, 384}, {480, 270}, {320, 240}, {1280, 400}, {427, 240}};
		for (Anchor a : Anchor.values()) {
			for (int off : new int[] {-500, -8, 0, 8, 500}) {
				WidgetLayout l = new WidgetLayout(a, off, off);
				for (int[] s : screens) {
					for (float scale : new float[] {0.5f, 1f, 2f, 3f}) {
						Rect r = l.resolve(s[0], s[1], Math.round(56 * scale), Math.round(84 * scale));
						if (r.w() <= s[0] && r.h() <= s[1]) {
							assertInside(r, s[0], s[1]);
						}
					}
				}
			}
		}
	}

	@Test
	void setFromRectRoundTripsForEveryRegion() {
		int sw = 960;
		int sh = 540;
		for (int x = 0; x <= sw - 50; x += 37) {
			for (int y = 0; y <= sh - 20; y += 29) {
				Rect want = new Rect(x, y, 50, 20);
				WidgetLayout l = new WidgetLayout();
				l.setFromRect(want, sw, sh);
				assertEquals(want, l.resolve(sw, sh, 50, 20), "via " + l);
			}
		}
	}

	@Test
	void setFromRectPicksAnchorByScreenThird() {
		WidgetLayout l = new WidgetLayout();
		l.setFromRect(new Rect(900, 10, 50, 10), 960, 540);
		assertEquals(Anchor.TOP_RIGHT, l.anchor);
		assertEquals(10, l.x);
		l.setFromRect(new Rect(455, 500, 50, 30), 960, 540);
		assertEquals(Anchor.BOTTOM_CENTER, l.anchor);
	}

	@Test
	void sanitizeRepairsBadValues() {
		WidgetLayout l = new WidgetLayout();
		l.anchor = null;
		l.scale = Float.NaN;
		l.sanitize();
		assertEquals(Anchor.TOP_LEFT, l.anchor);
		assertEquals(1f, l.scale);
		l.scale = 40f;
		l.sanitize();
		assertEquals(WidgetLayout.MAX_SCALE, l.scale);
	}
}
