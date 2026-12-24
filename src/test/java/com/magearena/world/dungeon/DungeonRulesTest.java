package com.magearena.world.dungeon;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DungeonRulesTest {
	@Test
	void sealCompletionRequiresAllSeals() {
		assertFalse(DungeonRules.isSealCountComplete(0, 3));
		assertFalse(DungeonRules.isSealCountComplete(2, 3));
		assertTrue(DungeonRules.isSealCountComplete(3, 3));
		assertTrue(DungeonRules.isSealCountComplete(5, 5));
	}

	@Test
	void resetRuleRespects20MinuteEmptyTimeoutAndClearedState() {
		long t0 = 1000L;
		long twentyMin = 20L * DungeonRules.TICKS_PER_MINUTE;

		assertFalse(DungeonRules.shouldResetEmpty(false, true, false, t0 + twentyMin - 1, t0, 20));
		assertTrue(DungeonRules.shouldResetEmpty(false, true, false, t0 + twentyMin, t0, 20));
		// Occupied dungeon never resets.
		assertFalse(DungeonRules.shouldResetEmpty(false, true, true, t0 + twentyMin * 2, t0, 20));
		// Untouched dungeon has nothing to reset.
		assertFalse(DungeonRules.shouldResetEmpty(false, false, false, t0 + twentyMin * 2, t0, 20));
		// Cleared dungeon NEVER resets.
		assertFalse(DungeonRules.shouldResetEmpty(true, true, false, t0 + twentyMin * 10, t0, 20));
	}

	@Test
	void gateRuleAllowsClearedDungeonOrPreviousFlag() {
		assertTrue(DungeonRules.canOpenGate(2, Map.of(), true));
		assertFalse(DungeonRules.canOpenGate(2, Map.of(), false));
		assertTrue(DungeonRules.canOpenGate(2, Map.of("flag_1", 1), false));
	}

	@Test
	void riseStageProgressesFromZeroToThree() {
		assertEquals(0, DungeonRules.riseStageForTicks(0, 60));
		assertEquals(1, DungeonRules.riseStageForTicks(10, 60));
		assertEquals(2, DungeonRules.riseStageForTicks(30, 60));
		assertEquals(3, DungeonRules.riseStageForTicks(60, 60));
	}
}
