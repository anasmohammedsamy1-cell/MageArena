package com.magearena.spell.tongue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StickyTongueMathTest {
	@Test
	void rangesAndLevelGatesMatchSpec() {
		assertEquals(15.0, StickyTongueMath.range(1, 15.0, 22.0, 30.0), 1e-6);
		assertEquals(22.0, StickyTongueMath.range(2, 15.0, 22.0, 30.0), 1e-6);
		assertEquals(30.0, StickyTongueMath.range(3, 15.0, 22.0, 30.0), 1e-6);
		assertFalse(StickyTongueMath.canPullItemsAndDisarm(1));
		assertTrue(StickyTongueMath.canPullItemsAndDisarm(2));
		assertTrue(StickyTongueMath.canPullItemsAndDisarm(3));
		assertFalse(StickyTongueMath.canGrappleBlocks(1));
		assertFalse(StickyTongueMath.canGrappleBlocks(2));
		assertTrue(StickyTongueMath.canGrappleBlocks(3));
	}

	@Test
	void pullAndGrappleVelocitiesPointTowardAnchorAndRespectMaxSpeed() {
		double[] pull = StickyTongueMath.pullVelocity(10, 0, 0, 0, 0, 0, 1.45, 0.32);
		assertTrue(pull[0] < 0.0, "pull X should move target toward caster");
		assertTrue(pull[1] >= 0.32, "pull Y should include upward lift");
		assertTrue(Math.abs(pull[0]) <= 1.45 + 1e-6);

		double[] grapple = StickyTongueMath.grappleVelocity(0, 0, 0, 0, 5, 20, 1.55, 0.36);
		assertTrue(grapple[2] > 0.0, "grapple Z should swing caster toward anchor");
		assertTrue(grapple[1] >= 0.36, "grapple Y should lift caster");
		assertTrue(Math.hypot(grapple[0], grapple[2]) <= 1.55 + 1e-6);
	}

	@Test
	void level3HoldAndReelHelpersAreBounded() {
		assertEquals(23, StickyTongueMath.level3HoldTicks(1.15));
		assertEquals(4, StickyTongueMath.level3HoldTicks(0.0));

		double[] reel = StickyTongueMath.level3ReelVelocity(0, 0, 0, 12, 2, 0, 0.85, 0.36);
		assertTrue(reel[0] > 0.0, "reel X should pull toward target/anchor");
		assertTrue(reel[1] >= 0.36 * 0.45 - 1e-6, "reel Y should apply gentle lift");
		assertTrue(Math.hypot(reel[0], reel[2]) <= 0.85 + 1e-6);

		double[] zero = StickyTongueMath.level3ReelVelocity(3, 4, 5, 3, 4, 5, 0.85, 0.36);
		assertEquals(0.0, zero[0], 1e-6);
		assertEquals(0.0, zero[1], 1e-6);
		assertEquals(0.0, zero[2], 1e-6);
	}
}
