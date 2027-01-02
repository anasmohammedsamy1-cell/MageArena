package com.magearena.mobs;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AncientTreantMathTest {
	@Test
	void phase2ThresholdAndScaling() {
		assertEquals(0.5, AncientTreantMath.healthFraction(100.0, 200.0), 1e-6);
		assertTrue(AncientTreantMath.isPhase2(100.0, 200.0, 0.5));
		assertTrue(AncientTreantMath.isPhase2(50.0, 200.0, 0.5));
		assertFalse(AncientTreantMath.isPhase2(101.0, 200.0, 0.5));

		assertEquals(110, AncientTreantMath.effectiveCooldownTicks(110, false, 0.75));
		assertEquals(83, AncientTreantMath.effectiveCooldownTicks(110, true, 0.75));
		assertTrue(AncientTreantMath.effectiveMoveSpeed(0.22, true, 1.25) > 0.22);
		assertEquals(0.22, AncientTreantMath.effectiveMoveSpeed(0.22, false, 1.25), 1e-6);
	}

	@Test
	void rootSlamFalloffAndTelegraphProgress() {
		assertEquals(10.0, AncientTreantMath.rootSlamDamageAtDistance(0.0, 6.5, 10.0), 1e-6);
		assertEquals(7.0, AncientTreantMath.rootSlamDamageAtDistance(3.25, 6.5, 10.0), 1e-6);
		assertTrue(AncientTreantMath.rootSlamDamageAtDistance(3.25, 6.5, 10.0) < 10.0);
		assertEquals(4.0, AncientTreantMath.rootSlamDamageAtDistance(6.5, 6.5, 10.0), 1e-6);
		assertTrue(AncientTreantMath.rootSlamDamageAtDistance(6.5, 6.5, 10.0) > 0.0);
		assertEquals(0.0, AncientTreantMath.rootSlamDamageAtDistance(6.6, 6.5, 10.0), 1e-6);

		// Boundary & invalid-input regression checks.
		assertEquals(10.0, AncientTreantMath.rootSlamDamageAtDistance(-1.0, 6.5, 10.0), 1e-6);
		assertEquals(0.0, AncientTreantMath.rootSlamDamageAtDistance(0.0, 0.0, 10.0), 1e-6);
		assertEquals(0.0, AncientTreantMath.rootSlamDamageAtDistance(0.0, -3.0, 10.0), 1e-6);
		assertEquals(0.0, AncientTreantMath.rootSlamDamageAtDistance(0.0, 6.5, 0.0), 1e-6);
		assertEquals(0.0, AncientTreantMath.rootSlamDamageAtDistance(0.0, 6.5, -5.0), 1e-6);
		assertTrue(AncientTreantMath.rootSlamDamageAtDistance(1.0, 6.5, 10.0)
				> AncientTreantMath.rootSlamDamageAtDistance(4.0, 6.5, 10.0));

		assertEquals(0.0, AncientTreantMath.telegraphProgress(0, 22), 1e-6);
		assertEquals(0.0, AncientTreantMath.telegraphProgress(-5, 22), 1e-6);
		assertEquals(0.5, AncientTreantMath.telegraphProgress(11, 22), 1e-6);
		assertEquals(1.0, AncientTreantMath.telegraphProgress(22, 22), 1e-6);
		assertEquals(1.0, AncientTreantMath.telegraphProgress(40, 22), 1e-6);
		assertEquals(1.0, AncientTreantMath.telegraphProgress(0, 0), 1e-6);
	}

	@Test
	void summonCapAndBossBarRange() {
		assertEquals(2, AncientTreantMath.allowedSummonCount(0, 4, 2));
		assertEquals(1, AncientTreantMath.allowedSummonCount(3, 4, 2));
		assertEquals(0, AncientTreantMath.allowedSummonCount(4, 4, 2));
		assertEquals(0, AncientTreantMath.allowedSummonCount(6, 4, 2));

		assertTrue(AncientTreantMath.isWithinBossBarRange(48.0 * 48.0, 48.0));
		assertFalse(AncientTreantMath.isWithinBossBarRange(49.0 * 49.0, 48.0));
	}
}
