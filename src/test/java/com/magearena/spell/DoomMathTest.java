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
		// Even with absurd multiplier 0.1 and floor 0.1, effective cooldown stays >= 50% of 50 s (500 ticks) and 60 s (600 ticks).
		assertEquals(500L, DoomMath.effectiveCooldownTicks(50.0, 0.1, 0.1));
		assertEquals(500L, DoomMath.effectiveCooldownTicks(50.0, 0.5, 0.5));
		assertEquals(800L, DoomMath.effectiveCooldownTicks(50.0, 0.8, 0.5));
		assertEquals(600L, DoomMath.effectiveCooldownTicks(60.0, 0.1, 0.1));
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

	@Test
	void doomGameplayDefaultsUnchangedAndVfxKindsRegistered() {
		MageArenaConfig.Doom cfg = new MageArenaConfig.Doom();
		assertEquals(90, cfg.manaCost);
		assertEquals(100, cfg.manaCostLevel2);
		assertEquals(115, cfg.manaCostLevel3);
		assertEquals(50.0, cfg.cooldownSeconds, 1.0e-6);
		assertEquals(5.0, cfg.durationSeconds, 1.0e-6);
		assertEquals(6.0, cfg.radiusLevel1, 1.0e-6);
		assertEquals(8.0, cfg.radiusLevel2, 1.0e-6);
		assertEquals(10.5, cfg.radiusLevel3, 1.0e-6);
		assertEquals(7.0, cfg.damagePerSecond, 1.0e-6);
		assertEquals(0.22, cfg.pullStrengthLevel1, 1.0e-6);
		assertEquals(0.32, cfg.pullStrengthLevel2, 1.0e-6);
		assertEquals(0.44, cfg.pullStrengthLevel3, 1.0e-6);
		assertEquals(0.75, cfg.rockResistance, 1.0e-6);

		assertTrue(cfg.vfxIntensity >= 0.25 && cfg.vfxIntensity <= 2.0);
		assertTrue(cfg.vfxPulseParticles >= 24 && cfg.vfxPulseParticles <= 200);
		assertTrue(cfg.maxPullTrailsPerPulse >= 0 && cfg.maxPullTrailsPerPulse <= 24);

		assertEquals(com.magearena.fx.FxKind.DOOM_END,
				com.magearena.fx.FxKind.fromId(com.magearena.fx.FxKind.DOOM_END.id()));
		assertEquals(com.magearena.fx.FxKind.DOOM_PULL_TRAIL,
				com.magearena.fx.FxKind.fromId(com.magearena.fx.FxKind.DOOM_PULL_TRAIL.id()));
	}
}
