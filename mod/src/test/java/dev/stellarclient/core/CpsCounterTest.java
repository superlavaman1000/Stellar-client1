package dev.stellarclient.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CpsCounterTest {
	@Test
	void emptyCounterIsZero() {
		assertEquals(0, new CpsCounter().cps(5_000));
	}

	@Test
	void pressStaysInsideWindowUntil999ms() {
		CpsCounter c = new CpsCounter();
		c.press(1_000);
		assertEquals(1, c.cps(1_000));
		assertEquals(1, c.cps(1_999));
	}

	@Test
	void pressExactly1000msOldHasLeftTheWindow() {
		CpsCounter c = new CpsCounter();
		c.press(1_000);
		assertEquals(0, c.cps(2_000));
	}

	@Test
	void rollingWindowDropsOldPressesOnly() {
		CpsCounter c = new CpsCounter();
		for (int t = 0; t < 1_000; t += 100) {
			c.press(t); // 10 presses at 0..900
		}
		assertEquals(10, c.cps(950));
		assertEquals(9, c.cps(1_000)); // the press at 0 just left
		assertEquals(5, c.cps(1_450)); // 500..900 remain
		assertEquals(0, c.cps(1_900));
	}

	@Test
	void simultaneousPressesAllCount() {
		CpsCounter c = new CpsCounter();
		c.press(10);
		c.press(10);
		assertEquals(2, c.cps(10));
	}

	@Test
	void memoryIsBoundedAndCountIsCappedAtCapacity() {
		CpsCounter c = new CpsCounter(16);
		for (int i = 0; i < 100; i++) {
			c.press(500);
		}
		assertEquals(16, c.cps(600));
	}

	@Test
	void resetClearsHistory() {
		CpsCounter c = new CpsCounter();
		c.press(0);
		c.reset();
		assertEquals(0, c.cps(1));
	}

	@Test
	void futureTimestampsAreIgnored() {
		CpsCounter c = new CpsCounter();
		c.press(2_000);
		assertEquals(0, c.cps(1_500));
	}
}
