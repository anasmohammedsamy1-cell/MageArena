package com.magearena.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BookMathTest {
	private static final double EPS = 1e-9;

	@Test
	void bobStartsAtZeroAndPeaksAtAQuarterPeriod() {
		assertEquals(0.0, BookMath.bobOffset(0.0, 0.02, 2.5), EPS);
		assertEquals(0.02, BookMath.bobOffset(2.5 / 4.0, 0.02, 2.5), EPS);
		assertEquals(0.0, BookMath.bobOffset(2.5 / 2.0, 0.02, 2.5), 1e-9);
	}

	@Test
	void bobStaysInsideAmplitude() {
		for (int i = 0; i < 200; i++) {
			double v = BookMath.bobOffset(i * 0.037, 0.02, 2.5);
			assertEquals(true, Math.abs(v) <= 0.02 + EPS, "bob out of range at step " + i + ": " + v);
		}
	}

	@Test
	void nonPositivePeriodMeansNoBob() {
		assertEquals(0.0, BookMath.bobOffset(1.3, 0.02, 0.0), EPS);
	}

	@Test
	void clampKeepsValuesInRange() {
		assertEquals(2.0, BookMath.clamp(5.0, 0.1, 2.0), EPS);
		assertEquals(0.1, BookMath.clamp(-3.0, 0.1, 2.0), EPS);
		assertEquals(0.55, BookMath.clamp(0.55, 0.1, 2.0), EPS);
	}

	@Test
	void bookWorldOffsetMatchesYawConvention() {
		// yaw 0 looks along +Z; right points along -X in Minecraft's right-handed world space.
		double[] south = BookMath.bookWorldOffset(0.0f, 0.75, 0.30, 0.40, 0.05);
		assertEquals(-0.30, south[0], 1e-6);
		assertEquals(-0.35, south[1], 1e-6);
		assertEquals(0.75, south[2], 1e-6);

		// yaw 90 looks along -X; right points along -Z.
		double[] west = BookMath.bookWorldOffset(90.0f, 0.75, 0.30, 0.40, 0.05);
		assertEquals(-0.75, west[0], 1e-6);
		assertEquals(-0.35, west[1], 1e-6);
		assertEquals(-0.30, west[2], 1e-6);
	}

	@Test
	void softClampIsLinearNearZeroAndSmoothlyBounded() {
		assertEquals(0.0, BookMath.softClamp(0.0, 12.0), EPS);
		assertEquals(0.0, BookMath.softClamp(5.0, 0.0), EPS);
		// Small inputs remain very close to identity (no deadzone / snap).
		assertEquals(0.1, BookMath.softClamp(0.1, 12.0), 1e-4);
		// Monotonic and strictly bounded by +/- max even for huge turns.
		double a = BookMath.softClamp(10.0, 12.0);
		double b = BookMath.softClamp(30.0, 12.0);
		double c = BookMath.softClamp(500.0, 12.0);
		assertEquals(true, a > 0.0 && a < b && b < c && c <= 12.0);
		assertEquals(-b, BookMath.softClamp(-30.0, 12.0), EPS);
	}
}
