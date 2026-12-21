package com.magearena.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CastSequenceTest {
	private static final double EPS = 1e-9;

	@Test
	void castPhasesFollowSpec04Timings() {
		assertEquals(CastSequence.Phase.IDLE, CastSequence.castPhase(-0.01));
		assertEquals(CastSequence.Phase.FLASH, CastSequence.castPhase(0.0));
		assertEquals(CastSequence.Phase.FLASH, CastSequence.castPhase(0.14));
		assertEquals(CastSequence.Phase.PAGE_FLIP, CastSequence.castPhase(0.15));
		assertEquals(CastSequence.Phase.PAGE_FLIP, CastSequence.castPhase(0.49));
		assertEquals(CastSequence.Phase.CHARGE, CastSequence.castPhase(0.50));
		assertEquals(CastSequence.Phase.CHARGE, CastSequence.castPhase(0.69));
		assertEquals(CastSequence.Phase.RELEASE, CastSequence.castPhase(0.70));
		assertEquals(CastSequence.Phase.RELEASE, CastSequence.castPhase(0.79));
		assertEquals(CastSequence.Phase.RECOIL, CastSequence.castPhase(0.80));
		assertEquals(CastSequence.Phase.RECOIL, CastSequence.castPhase(1.04));
		assertEquals(CastSequence.Phase.IDLE, CastSequence.castPhase(CastSequence.TOTAL_CAST_SECONDS));
	}

	@Test
	void bookOpensDuringCastAndClosesAfterRecoil() {
		CastSequence.Sample start = CastSequence.sampleCast(0.0, 1, 3, false);
		CastSequence.Sample flip = CastSequence.sampleCast(0.40, 1, 3, false);
		CastSequence.Sample charge = CastSequence.sampleCast(0.60, 1, 3, false);
		CastSequence.Sample end = CastSequence.sampleCast(CastSequence.TOTAL_CAST_SECONDS, 1, 3, false);

		assertEquals(0.0, start.openAmount(), EPS);
		assertTrue(flip.openAmount() > 0.55);
		assertEquals(1.0, charge.openAmount(), EPS);
		assertEquals(0.0, end.openAmount(), EPS);
	}

	@Test
	void pageFlipAdvancesAndStopsAtTargetPage() {
		CastSequence.Sample early = CastSequence.sampleCast(0.16, 1, 3, false);
		CastSequence.Sample late = CastSequence.sampleCast(0.49, 1, 3, false);
		CastSequence.Sample charge = CastSequence.sampleCast(0.60, 1, 3, false);

		assertTrue(late.flipProgress() > early.flipProgress());
		assertTrue(late.flipPosition() > early.flipPosition());
		assertEquals(1.0, charge.flipProgress(), EPS);
	}

	@Test
	void handSpinSpeedsUpOnChargeAndNeverDropsBelowOne() {
		CastSequence.Sample idle = CastSequence.sampleCast(-1.0, 2, 3, false);
		CastSequence.Sample charge = CastSequence.sampleCast(0.69, 2, 3, false);

		assertEquals(1.0, idle.spinSpeedMultiplier(), EPS);
		assertTrue(charge.spinSpeedMultiplier() >= 3.9);
		assertTrue(charge.spinSpeedMultiplier() <= CastSequence.MAX_SPIN_SPEED_MULTIPLIER + EPS);
	}

	@Test
	void cameraKickScalesByPowerAndRespectsReduceMotion() {
		CastSequence.Sample l1 = CastSequence.sampleCast(0.75, 1, 3, false);
		CastSequence.Sample l2 = CastSequence.sampleCast(0.75, 2, 3, false);
		CastSequence.Sample l3 = CastSequence.sampleCast(0.75, 3, 3, false);
		CastSequence.Sample reduced = CastSequence.sampleCast(0.75, 3, 3, true);

		assertTrue(l1.cameraKickDegrees() > 0.0);
		assertTrue(l2.cameraKickDegrees() > l1.cameraKickDegrees());
		assertTrue(l3.cameraKickDegrees() > l2.cameraKickDegrees());
		assertEquals(0.0, reduced.cameraKickDegrees(), EPS);
	}

	@Test
	void fizzleHasBurnAndNoKickAndEndsIdle() {
		CastSequence.Sample mid = CastSequence.sampleFizzle(0.2);
		CastSequence.Sample end = CastSequence.sampleFizzle(CastSequence.FIZZLE_SECONDS);

		assertEquals(CastSequence.Phase.FIZZLE, mid.phase());
		assertTrue(mid.fizzleBurn() > 0.5);
		assertTrue(mid.openAmount() > 0.0 && mid.openAmount() <= 0.28 + EPS);
		assertEquals(0.0, mid.cameraKickDegrees(), EPS);
		assertEquals(CastSequence.Phase.IDLE, end.phase());
	}

	@Test
	void cooldownDimStartsHighAndClearsWhenReady() {
		assertEquals(CastSequence.MAX_COOLDOWN_DIM, CastSequence.cooldownDim(6.0, 6.0), EPS);
		assertEquals(CastSequence.MAX_COOLDOWN_DIM * 0.5, CastSequence.cooldownDim(3.0, 6.0), EPS);
		assertEquals(0.0, CastSequence.cooldownDim(0.0, 6.0), EPS);
		assertEquals(0.0, CastSequence.cooldownDim(3.0, 0.0), EPS);
	}

	@Test
	void stayOpenAfterCastKeepsBookOpenDuringRecoil() {
		CastSequence.Sample recoil = CastSequence.sampleCast(0.98, 1, 3, false, CastSequence.Params.DEFAULT);
		assertEquals(CastSequence.Phase.RECOIL, recoil.phase());
		assertEquals(1.0, recoil.openAmount(), EPS);
	}
}
