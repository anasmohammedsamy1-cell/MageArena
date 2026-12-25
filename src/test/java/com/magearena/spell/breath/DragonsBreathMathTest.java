package com.magearena.spell.breath;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DragonsBreathMathTest {
	@Test
	void durationsAndCloudPoolFollowSpecLevels() {
		MageArenaConfig.DragonsBreath cfg = new MageArenaConfig.DragonsBreath();
		assertEquals(40, DragonsBreathMath.durationTicks(SpellLevel.I, cfg));
		assertEquals(60, DragonsBreathMath.durationTicks(SpellLevel.II, cfg));
		assertEquals(80, DragonsBreathMath.durationTicks(SpellLevel.III, cfg));
		assertEquals(80, DragonsBreathMath.cloudDurationTicks(cfg));

		assertFalse(DragonsBreathMath.cloudDealsDamage(SpellLevel.I));
		assertFalse(DragonsBreathMath.cloudDealsDamage(SpellLevel.II));
		assertTrue(DragonsBreathMath.cloudDealsDamage(SpellLevel.III));
	}

	@Test
	void coneWidensAndRangeIncreasesWithLevel() {
		MageArenaConfig.DragonsBreath cfg = new MageArenaConfig.DragonsBreath();
		assertTrue(DragonsBreathMath.halfAngleDegrees(SpellLevel.II, cfg)
				> DragonsBreathMath.halfAngleDegrees(SpellLevel.I, cfg));
		assertTrue(DragonsBreathMath.halfAngleDegrees(SpellLevel.III, cfg)
				>= DragonsBreathMath.halfAngleDegrees(SpellLevel.II, cfg));
		assertTrue(DragonsBreathMath.range(SpellLevel.II, cfg)
				> DragonsBreathMath.range(SpellLevel.I, cfg));
		assertTrue(DragonsBreathMath.range(SpellLevel.III, cfg)
				>= DragonsBreathMath.range(SpellLevel.II, cfg));
	}

	@Test
	void damageIsDistributedAcrossPulsesAndRespectsMultiplierCap() {
		MageArenaConfig.DragonsBreath cfg = new MageArenaConfig.DragonsBreath();
		MageArenaConfig.Levels levels = new MageArenaConfig.Levels();
		int duration = DragonsBreathMath.durationTicks(SpellLevel.I, cfg);
		int pulses = DragonsBreathMath.pulseCount(duration, cfg.tickInterval);
		float perPulse = DragonsBreathMath.damagePerPulse(cfg.totalDamage, SpellLevel.I, levels, 4.0, duration, cfg.tickInterval);
		assertTrue(perPulse < cfg.totalDamage, "Cone must never deal full total damage in a single pulse");
		assertEquals(cfg.totalDamage, perPulse * pulses, 0.01);

		// Cap enforced even if config level multiplier is higher than damageMultiplierCap.
		levels.damageLevel3 = 10.0;
		int dur3 = DragonsBreathMath.durationTicks(SpellLevel.III, cfg);
		int pulses3 = DragonsBreathMath.pulseCount(dur3, cfg.tickInterval);
		float perPulse3 = DragonsBreathMath.damagePerPulse(cfg.totalDamage, SpellLevel.III, levels, 4.0, dur3, cfg.tickInterval);
		assertEquals(cfg.totalDamage * 4.0, perPulse3 * pulses3, 0.05);
	}

	@Test
	void coneGeometryIncludesForwardTargetsAndRejectsBehindOrFar() {
		assertTrue(DragonsBreathMath.coneContains(0, 0, 0, 0, 0, 1, 0, 0, 5, 8.0, 26.0));
		assertTrue(DragonsBreathMath.coneContains(0, 0, 0, 0, 0, 1, 1.8, 0, 5, 8.0, 26.0));
		// Outside narrow Level I cone, inside wider Level II cone
		assertFalse(DragonsBreathMath.coneContains(0, 0, 0, 0, 0, 1, 3.8, 0, 5, 10.0, 26.0));
		assertTrue(DragonsBreathMath.coneContains(0, 0, 0, 0, 0, 1, 3.8, 0, 5, 10.0, 40.0));
		// Behind caster or out of range
		assertFalse(DragonsBreathMath.coneContains(0, 0, 0, 0, 0, 1, 0, 0, -2, 8.0, 45.0));
		assertFalse(DragonsBreathMath.coneContains(0, 0, 0, 0, 0, 1, 0, 0, 9.5, 8.0, 45.0));
	}

	@Test
	void poolDamagePerPulseScalesWithInterval() {
		assertEquals(0.75F, DragonsBreathMath.poolDamagePerPulse(3.0, 5), 0.001F);
		assertEquals(1.5F, DragonsBreathMath.poolDamagePerPulse(3.0, 10), 0.001F);
	}
}
