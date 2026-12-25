package com.magearena.spell.polymorph;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PolymorphMathTest {
	@Test
	void radiiDurationsAndBreakDelaysMatchSpec() {
		MageArenaConfig.Polymorph cfg = new MageArenaConfig.Polymorph();
		assertEquals(5.0, PolymorphMath.radius(SpellLevel.I, cfg), 1e-6);
		assertEquals(8.0, PolymorphMath.radius(SpellLevel.II, cfg), 1e-6);
		assertEquals(12.0, PolymorphMath.radius(SpellLevel.III, cfg), 1e-6);

		assertEquals(160, PolymorphMath.durationTicks(SpellLevel.I, cfg));
		assertEquals(240, PolymorphMath.durationTicks(SpellLevel.II, cfg));
		assertEquals(240, PolymorphMath.durationTicks(SpellLevel.III, cfg));

		assertEquals(0, PolymorphMath.breakDelayTicks(SpellLevel.I, cfg));
		assertEquals(0, PolymorphMath.breakDelayTicks(SpellLevel.II, cfg));
		assertEquals(20, PolymorphMath.breakDelayTicks(SpellLevel.III, cfg));
	}

	@Test
	void damageBreakSchedulingPreservesEarliestPendingBreak() {
		assertEquals(0, PolymorphMath.scheduleBreak(0, 0));
		assertEquals(20, PolymorphMath.scheduleBreak(0, 20));
		// Repeat hit 10 ticks later keeps the remaining 10 ticks instead of extending to 20.
		assertEquals(10, PolymorphMath.scheduleBreak(10, 20));
		// Stronger instant break overrides a pending delayed break.
		assertEquals(0, PolymorphMath.scheduleBreak(10, 0));
	}

	@Test
	void overlapMergesKeepLongerDurationAndHigherLevel() {
		assertEquals(240, PolymorphMath.mergeDurationTicks(100, 240));
		assertEquals(180, PolymorphMath.mergeDurationTicks(180, 120));
		assertEquals(SpellLevel.III, PolymorphMath.mergeLevel(SpellLevel.I, SpellLevel.III));
		assertEquals(SpellLevel.III, PolymorphMath.mergeLevel(SpellLevel.III, SpellLevel.II));
	}

	@Test
	void expiryTriggersOnDurationEndOrArmedBreakCountdown() {
		assertFalse(PolymorphMath.shouldExpireAfterTick(10, 0, false));
		assertTrue(PolymorphMath.shouldExpireAfterTick(0, 15, true));
		assertFalse(PolymorphMath.shouldExpireAfterTick(10, 5, true));
		assertTrue(PolymorphMath.shouldExpireAfterTick(10, 0, true));
	}
}
