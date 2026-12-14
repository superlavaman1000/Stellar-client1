package dev.stellarclient.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SnappingTest {
	@Test
	void gridRoundsToNearestStep() {
		assertEquals(8, Snapping.toGrid(9, 4));
		assertEquals(12, Snapping.toGrid(10, 4));
		assertEquals(7, Snapping.toGrid(7, 1));
	}

	@Test
	void alignsLeftEdgeToAnotherWidget() {
		Rect other = new Rect(100, 50, 40, 10);
		Snapping.Result r = Snapping.align(new Rect(102, 200, 30, 10), List.of(other), 960, 540, 3);
		assertEquals(100, r.x());
		assertEquals(200, r.y());
		assertTrue(r.guides().contains(new Snapping.Guide(true, 100)));
	}

	@Test
	void alignsCentreToScreenCentre() {
		Snapping.Result r = Snapping.align(new Rect(462, 300, 34, 10), List.of(), 960, 540, 3);
		assertEquals(480, r.x() + 17);
	}

	@Test
	void ignoresTargetsBeyondThreshold() {
		Snapping.Result r = Snapping.align(new Rect(200, 200, 30, 10), List.of(new Rect(100, 100, 10, 10)), 960, 540, 3);
		assertEquals(200, r.x());
		assertEquals(200, r.y());
		assertTrue(r.guides().isEmpty());
	}
}
