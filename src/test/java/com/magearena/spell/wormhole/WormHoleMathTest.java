package com.magearena.spell.wormhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WormHoleMathTest {
	@Test
	void rangeAndDurationMatchSpecPerLevel() {
		assertEquals(60.0, WormHoleMath.range(1, 60.0, 120.0, 250.0), 1e-6);
		assertEquals(120.0, WormHoleMath.range(2, 60.0, 120.0, 250.0), 1e-6);
		assertEquals(250.0, WormHoleMath.range(3, 60.0, 120.0, 250.0), 1e-6);
		assertEquals(25.0, WormHoleMath.durationSeconds(1, 25.0, 40.0, 60.0), 1e-6);
		assertEquals(40.0, WormHoleMath.durationSeconds(2, 25.0, 40.0, 60.0), 1e-6);
		assertEquals(60.0, WormHoleMath.durationSeconds(3, 25.0, 40.0, 60.0), 1e-6);
	}

	@Test
	void levelGatesMatchProjectilesAndAllySpeedRules() {
		assertFalse(WormHoleMath.allowsProjectiles(1));
		assertTrue(WormHoleMath.allowsProjectiles(2));
		assertTrue(WormHoleMath.allowsProjectiles(3));
		assertFalse(WormHoleMath.grantsAllySpeed(1));
		assertFalse(WormHoleMath.grantsAllySpeed(2));
		assertTrue(WormHoleMath.grantsAllySpeed(3));
	}

	@Test
	void clampToRangeAndExitOffsetBehaveCorrectly() {
		double[] near = WormHoleMath.clampToRange(0, 0, 0, 30, 0, 0, 60);
		assertEquals(30.0, near[0], 1e-6);
		double[] far = WormHoleMath.clampToRange(0, 0, 0, 100, 0, 0, 60);
		assertEquals(60.0, far[0], 1e-6);
		double[] exit = WormHoleMath.exitPosition(10, 2, 10, 2, 0, 0, 0.9);
		assertEquals(10.9, exit[0], 1e-6);
		assertEquals(2.0, exit[1], 1e-6);
		assertEquals(10.0, exit[2], 1e-6);
	}
}
