package com.magearena.spell;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.bubble.BubbleMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BubbleMathTest {
	@Test
	void durationAndPoolScaleWithLevel() {
		MageArenaConfig.Bubble cfg = new MageArenaConfig.Bubble();
		assertEquals(160, BubbleMath.durationTicks(SpellLevel.I, cfg));
		assertTrue(BubbleMath.durationTicks(SpellLevel.III, cfg) > BubbleMath.durationTicks(SpellLevel.I, cfg));
		assertTrue(BubbleMath.absorbPool(SpellLevel.II, cfg) > BubbleMath.absorbPool(SpellLevel.I, cfg));
		assertTrue(BubbleMath.absorbPool(SpellLevel.III, cfg) > BubbleMath.absorbPool(SpellLevel.II, cfg));
	}

	@Test
	void reflectionGuardsPreventLoopsAndLowerLevelReflection() {
		assertFalse(BubbleMath.canReflectProjectile(SpellLevel.I, 0, 2, -1, 10, 10));
		assertFalse(BubbleMath.canReflectProjectile(SpellLevel.II, 0, 2, -1, 10, 10));
		assertTrue(BubbleMath.canReflectProjectile(SpellLevel.III, 0, 2, -1, 10, 10));
		assertFalse(BubbleMath.canReflectProjectile(SpellLevel.III, 0, 2, 5, 10, 10));
		assertTrue(BubbleMath.canReflectProjectile(SpellLevel.III, 1, 2, 5, 15, 10));
		assertFalse(BubbleMath.canReflectProjectile(SpellLevel.III, 2, 2, 5, 50, 10));
	}

	@Test
	void velocityInversionAndApproachCheck() {
		double[] out = BubbleMath.reflectVelocity(1.0, -0.2, 0.5, 1.1);
		assertEquals(-1.1, out[0], 1.0e-6);
		assertEquals(0.22, out[1], 1.0e-6);
		assertEquals(-0.55, out[2], 1.0e-6);
		assertTrue(BubbleMath.isMovingToward(0, 0, 0, 1, 0, 0, 3, 0, 0));
		assertFalse(BubbleMath.isMovingToward(0, 0, 0, -1, 0, 0, 3, 0, 0));
	}

	@Test
	void shieldScaleGrowsWithLevelEntityAndClampsVisualMultiplier() {
		double s1 = BubbleMath.shieldScale(0.6, 1.8, SpellLevel.I, 1.0);
		double s2 = BubbleMath.shieldScale(0.6, 1.8, SpellLevel.II, 1.0);
		double s3 = BubbleMath.shieldScale(0.6, 1.8, SpellLevel.III, 1.0);
		assertTrue(s2 > s1 && s3 > s2);

		double small = BubbleMath.shieldScale(0.5, 0.5, SpellLevel.I, 1.0);
		double large = BubbleMath.shieldScale(2.0, 3.0, SpellLevel.I, 1.0);
		assertTrue(large > small);

		double clampedLow = BubbleMath.shieldScale(0.6, 1.8, SpellLevel.I, 0.01);
		double atLow = BubbleMath.shieldScale(0.6, 1.8, SpellLevel.I, 0.4);
		assertEquals(atLow, clampedLow, 1.0e-9);
		assertTrue(clampedLow >= 1.2);

		double clampedHigh = BubbleMath.shieldScale(2.0, 3.0, SpellLevel.III, 10.0);
		assertEquals(6.5, clampedHigh, 1.0e-9);
	}

	@Test
	void ringScalePulsesOnReflectAndRespectsReduceMotion() {
		double base = BubbleMath.ringScale(3.0, 0, false);
		assertEquals(3.0 * 0.98, base, 1.0e-9);

		double pulsedMax = BubbleMath.ringScale(3.0, 6, false);
		double pulsedMid = BubbleMath.ringScale(3.0, 3, false);
		assertEquals(base * 1.22, pulsedMax, 1.0e-9);
		assertTrue(pulsedMax > pulsedMid && pulsedMid > base);

		double reduced = BubbleMath.ringScale(3.0, 6, true);
		assertEquals(base, reduced, 1.0e-9);
	}

	@Test
	void wobbleFactorsStayUnityInReduceMotionAndPopOnHit() {
		double[] reduced = BubbleMath.wobbleFactors(17, 6, true);
		assertEquals(1.0, reduced[0], 1.0e-9);
		assertEquals(1.0, reduced[1], 1.0e-9);
		assertEquals(1.0, reduced[2], 1.0e-9);

		double[] idleA = BubbleMath.wobbleFactors(0, 0, false);
		double[] idleB = BubbleMath.wobbleFactors(10, 0, false);
		assertTrue(Math.abs(idleA[0] - idleB[0]) > 1.0e-4 || Math.abs(idleA[1] - idleB[1]) > 1.0e-4);

		double[] hitMax = BubbleMath.wobbleFactors(10, 6, false);
		double[] hitMid = BubbleMath.wobbleFactors(10, 3, false);
		assertEquals(idleB[0] + 0.15, hitMax[0], 1.0e-9);
		assertEquals(idleB[1] + 0.135, hitMax[1], 1.0e-9);
		assertEquals(idleB[2] + 0.15, hitMax[2], 1.0e-9);
		assertTrue(hitMax[0] > hitMid[0] && hitMid[0] > idleB[0]);
	}
}
