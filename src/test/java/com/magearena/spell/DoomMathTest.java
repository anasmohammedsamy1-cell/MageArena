package com.magearena.spell;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.doom.DoomMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DoomMathTest {
	@Test
	void radiusPullAndDurationScaleProperly() {
		MageArenaConfig.Doom cfg = new MageArenaConfig.Doom();
		assertEquals(100, DoomMath.durationTicks(cfg));
		assertTrue(DoomMath.radius(SpellLevel.II, cfg) > DoomMath.radius(SpellLevel.I, cfg));
		assertTrue(DoomMath.radius(SpellLevel.III, cfg) > DoomMath.radius(SpellLevel.II, cfg));
		assertTrue(DoomMath.pullStrength(SpellLevel.II, cfg) > DoomMath.pullStrength(SpellLevel.I, cfg));
		assertTrue(DoomMath.pullStrength(SpellLevel.III, cfg) > DoomMath.pullStrength(SpellLevel.II, cfg));
	}

	@Test
	void cooldownReductionIsStrictlyCappedAtFiftyPercent() {
		// Even with absurd multiplier 0.1 and floor 0.1, effective cooldown stays >= 50% of 60 s (600 ticks).
		assertEquals(600L, DoomMath.effectiveCooldownTicks(60.0, 0.1, 0.1));
		assertEquals(600L, DoomMath.effectiveCooldownTicks(60.0, 0.5, 0.5));
		assertEquals(960L, DoomMath.effectiveCooldownTicks(60.0, 0.8, 0.5));
	}

	@Test
	void rockResistancePullBudgetAndEntityCap() {
		assertEquals(2.5, DoomMath.effectiveAmount(10.0, true, 0.75), 1.0e-6);
		assertEquals(10.0, DoomMath.effectiveAmount(10.0, false, 0.75), 1.0e-6);
		assertEquals(0.25, DoomMath.clampPullBudget(0.4, 0.4, 0.65), 1.0e-6);
		assertEquals(0.0, DoomMath.clampPullBudget(0.4, 0.65, 0.65), 1.0e-6);
		assertEquals(48, DoomMath.cappedEntityCount(200, 48));
		assertEquals(12, DoomMath.cappedEntityCount(12, 48));
	}
}
