package com.magearena.fx;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FxFrameworkTest {
	@Test
	void tiersScaleFromLevel1ToLevel3UsingConfigBudgets() {
		FxTier t1 = FxTier.forLevel(1, 300, 600);
		FxTier t2 = FxTier.forLevel(2, 300, 600);
		FxTier t3 = FxTier.forLevel(3, 300, 600);

		assertEquals(300, t1.particleBudget());
		assertEquals(450, t2.particleBudget());
		assertEquals(600, t3.particleBudget());

		assertTrue(t1.ringCount() < t2.ringCount() && t2.ringCount() < t3.ringCount());
		assertTrue(t1.ringRadius() < t2.ringRadius() && t2.ringRadius() < t3.ringRadius());
		assertTrue(t1.glowScale() < t2.glowScale() && t2.glowScale() < t3.glowScale());
		assertEquals(0.0, t1.shakeStrengthDeg());
		assertTrue(t2.shakeStrengthDeg() > 0.0 && t3.shakeStrengthDeg() > t2.shakeStrengthDeg());
		assertTrue(t3.shakeRadiusBlocks() > t2.shakeRadiusBlocks());
	}

	@Test
	void ringEmitterPlacesPointsAtExactRadiusAndPerpendicularToNormal() {
		List<double[]> ring = FxEmitters.ring(1.5, 12, 0.0, 1.0, 0.0, 0.0);
		assertEquals(12, ring.size());
		for (double[] p : ring) {
			double r = Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
			assertEquals(1.5, r, 1e-6);
			assertEquals(0.0, p[1], 1e-6);
		}
	}

	@Test
	void tripleGlowReturnsThreeEvenlySpacedBookOffsets() {
		List<double[]> glows = FxEmitters.tripleGlow(0.35, 0.0);
		assertEquals(3, glows.size());
		for (double[] p : glows) {
			double r = Math.sqrt(p[0] * p[0] + p[2] * p[2]);
			assertEquals(0.35, r, 1e-6);
		}
	}

	@Test
	void helixEmitterSpansRequestedLengthAndRadius() {
		List<double[]> pts = FxEmitters.helix(0.4, 3.0, 2.0, 16, 0.0, 0.0, 1.0, 0.0);
		assertEquals(16, pts.size());
		assertEquals(0.0, pts.get(0)[2], 1e-6);
		assertEquals(3.0, pts.get(15)[2], 1e-6);
		for (double[] p : pts) {
			double radial = Math.sqrt(p[0] * p[0] + p[1] * p[1]);
			assertEquals(0.4, radial, 1e-6);
		}
	}

	@Test
	void sphereEmitterPlacesPointsOnUnitRadius() {
		List<double[]> pts = FxEmitters.sphere(2.0, 24);
		assertEquals(24, pts.size());
		for (double[] p : pts) {
			double dist = Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
			assertEquals(2.0, dist, 1e-6);
		}
	}

	@Test
	void budgetTrackerEnforcesCapDistanceLodAndSlidingWindow() {
		FxBudgetTracker tracker = new FxBudgetTracker();
		long t0 = 10_000_000_000L;

		assertEquals(1.0, FxBudgetTracker.lodMultiplier(10.0));
		assertEquals(0.5, FxBudgetTracker.lodMultiplier(30.0));
		assertEquals(0.25, FxBudgetTracker.lodMultiplier(55.0));
		assertEquals(0.0, FxBudgetTracker.lodMultiplier(80.0));

		assertEquals(200, tracker.reserve(200, 300, 5.0, t0));
		assertEquals(100, tracker.reserve(150, 300, 5.0, t0 + 100_000_000L));
		assertEquals(0, tracker.reserve(10, 300, 5.0, t0 + 200_000_000L));
		assertEquals(300, tracker.activeCount(t0 + 200_000_000L));

		// Farther than 64 m always grants 0.
		assertEquals(0, tracker.reserve(50, 600, 70.0, t0 + 300_000_000L));

		// After 1 second, the first reservation expires.
		assertEquals(100, tracker.activeCount(t0 + FxBudgetTracker.WINDOW_NANOS + 1));
		// LOD 0.5 halves requested 80 -> 40.
		assertEquals(40, tracker.reserve(80, 300, 32.0, t0 + FxBudgetTracker.WINDOW_NANOS + 2));
	}

	@Test
	void screenShakeRespectsRadiusAndZeroesUnderReduceMotion() {
		assertEquals(0.0, ScreenShakeMath.distanceFactor(12.0, 10.0));
		assertEquals(1.0, ScreenShakeMath.distanceFactor(0.0, 10.0), 1e-6);
		assertTrue(ScreenShakeMath.distanceFactor(5.0, 10.0) > 0.0);

		assertEquals(0.0, ScreenShakeMath.effectiveStrength(1.5, 0.0, 16.0, true));
		double[] reduced = ScreenShakeMath.sample(0.05, 0.25, 1.5, true);
		assertEquals(0.0, reduced[0]);
		assertEquals(0.0, reduced[1]);
		assertEquals(0.0, reduced[2]);

		double[] active = ScreenShakeMath.sample(0.05, 0.25, 1.5, false);
		assertTrue(Math.abs(active[0]) + Math.abs(active[1]) + Math.abs(active[2]) > 0.0);

		double[] expired = ScreenShakeMath.sample(0.30, 0.25, 1.5, false);
		assertEquals(0.0, expired[0]);
		assertEquals(0.0, expired[1]);
		assertEquals(0.0, expired[2]);
	}

	@Test
	void magicMissileLayeredSoundSpecIncludesCastTravelSplitAndImpact() {
		var cast1 = FxSoundSpec.layersFor("magic_missile", FxSoundSpec.Phase.CAST, 1);
		var cast3 = FxSoundSpec.layersFor("magic_missile", FxSoundSpec.Phase.CAST, 3);
		assertTrue(cast1.size() >= 2);
		assertTrue(cast3.get(0).pitch() > cast1.get(0).pitch());
		assertTrue(FxSoundSpec.layersFor("magic_missile", FxSoundSpec.Phase.TRAVEL, 3).size() >= 1);
		assertTrue(FxSoundSpec.layersFor("magic_missile", FxSoundSpec.Phase.SPLIT, 3).size() >= 1);
		assertTrue(FxSoundSpec.layersFor("magic_missile", FxSoundSpec.Phase.IMPACT, 1).size() >= 1);
		assertTrue(FxSoundSpec.layersFor("magic_missile", FxSoundSpec.Phase.FIZZLE, 1).size() >= 1);
	}

	@Test
	void explosionShakeScalesWithPowerAndZeroesUnderReduceMotion() {
		assertEquals(0.0, ScreenShakeMath.explosionStrength(12.0, 0.0, 48.0, true));
		assertEquals(0.0, ScreenShakeMath.explosionStrength(12.0, 50.0, 48.0, false));
		double weak = ScreenShakeMath.explosionStrength(4.0, 8.0, 48.0, false);
		double strong = ScreenShakeMath.explosionStrength(12.0, 8.0, 48.0, false);
		double far = ScreenShakeMath.explosionStrength(12.0, 32.0, 48.0, false);
		assertTrue(weak > 0.0 && strong > weak && strong > far && far > 0.0);
	}
}
