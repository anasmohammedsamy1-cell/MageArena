package com.magearena.spell.wisp;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WispMathTest {
	@Test
	void wispCountAndGlowingDurationFollowSpec() {
		MageArenaConfig.Wisp cfg = new MageArenaConfig.Wisp();
		assertEquals(1, WispMath.wispCount(SpellLevel.I, cfg));
		assertEquals(2, WispMath.wispCount(SpellLevel.II, cfg));
		assertEquals(3, WispMath.wispCount(SpellLevel.III, cfg));
		assertEquals(600, WispMath.glowingTicks(cfg));
	}

	@Test
	void stepVectorMovesTowardTargetWithoutOvershoot() {
		double[] step = WispMath.stepVector(0.0, 0.0, 0.0, 10.0, 0.0, 0.0, 0.25);
		assertEquals(0.25, step[0], 1e-6);
		assertEquals(0.0, step[1], 1e-6);
		assertEquals(0.0, step[2], 1e-6);

		double[] near = WispMath.stepVector(0.0, 0.0, 0.0, 0.1, 0.0, 0.0, 0.25);
		assertEquals(0.1, near[0], 1e-6);

		double[] same = WispMath.stepVector(3.0, 4.0, 5.0, 3.0, 4.0, 5.0, 0.25);
		assertEquals(0.0, same[0], 1e-6);
		assertEquals(0.0, same[1], 1e-6);
		assertEquals(0.0, same[2], 1e-6);
	}

	@Test
	void retargetIntervalBoundsScans() {
		assertTrue(WispMath.shouldRetarget(3, 10, false));
		assertFalse(WispMath.shouldRetarget(3, 10, true));
		assertTrue(WispMath.shouldRetarget(10, 10, true));
		assertTrue(WispMath.shouldRetarget(20, 10, true));
	}

	@Test
	void level3TargetsCoversEmptyNormalAndCappedCounts() {
		assertEquals(1, WispMath.level3Targets(0, 32));
		assertEquals(5, WispMath.level3Targets(5, 32));
		assertEquals(32, WispMath.level3Targets(50, 32));
		assertEquals(1, WispMath.level3Targets(4, 0));
	}
}
