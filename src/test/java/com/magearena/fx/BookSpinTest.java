package com.magearena.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BookSpinTest {
	@Test
	void phaseZeroIsTheCurrentPose() {
		assertEquals(0.0, BookSpin.angleDegrees(0.0, false, 15.0, 4.5, false), 1e-9);
		assertEquals(0.0, BookSpin.angleDegrees(0.0, false, 15.0, 4.5, true), 1e-9);
		assertEquals(0.0, BookSpin.angleDegrees(9.0, false, 15.0, 4.5, true), 1e-9); // two full periods
	}

	@Test
	void oscillationStaysWithinAmplitude() {
		for (int i = 0; i <= 2000; i++) {
			double t = i * 0.01;
			assertTrue(Math.abs(BookSpin.angleDegrees(t, false, 15.0, 4.5, false)) <= 15.0 + 1e-9);
			assertTrue(Math.abs(BookSpin.angleDegrees(t, false, 15.0, 4.5, true)) <= 15.0 + 1e-9);
		}
	}

	@Test
	void smoothstepIsContinuousAndHasNoJumps() {
		double step = 1e-4;
		double prev = BookSpin.angleDegrees(0.0, false, 15.0, 4.5, true);
		for (double t = step; t < 9.0; t += step) {
			double cur = BookSpin.angleDegrees(t, false, 15.0, 4.5, true);
			assertTrue(Math.abs(cur - prev) < 0.05, "jump at t=" + t);
			prev = cur;
		}
	}

	@Test
	void continuousModeTurnsAFullCirclePerPeriod() {
		assertEquals(180.0, BookSpin.angleDegrees(2.25, true, 0.0, 4.5, false), 1e-9);
		double prev = BookSpin.angleDegrees(0.0, true, 0.0, 4.5, false);
		for (double t = 0.001; t < 4.5; t += 0.001) {
			double cur = BookSpin.angleDegrees(t, true, 0.0, 4.5, false);
			assertTrue(cur >= prev - 1e-9);
			prev = cur;
		}
	}

	@Test
	void zeroPeriodGivesZero() {
		assertEquals(0.0, BookSpin.angleDegrees(3.0, false, 15.0, 0.0, true), 0.0);
	}
}
