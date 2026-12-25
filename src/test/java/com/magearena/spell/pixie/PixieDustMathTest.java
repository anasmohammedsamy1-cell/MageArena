package com.magearena.spell.pixie;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PixieDustMathTest {
	@Test
	void buffDurationsAndLevelFeaturesMatchSpec() {
		MageArenaConfig.PixieDust cfg = new MageArenaConfig.PixieDust();
		assertEquals(120, PixieDustMath.buffDurationTicks(SpellLevel.I, cfg));
		assertEquals(200, PixieDustMath.buffDurationTicks(SpellLevel.II, cfg));
		assertEquals(200, PixieDustMath.buffDurationTicks(SpellLevel.III, cfg));
		assertEquals(40, PixieDustMath.blindDurationTicks(cfg));

		assertFalse(PixieDustMath.hasHealingTrail(SpellLevel.I));
		assertTrue(PixieDustMath.hasHealingTrail(SpellLevel.II));
		assertTrue(PixieDustMath.hasHealingTrail(SpellLevel.III));

		assertFalse(PixieDustMath.grantsHover(SpellLevel.I));
		assertFalse(PixieDustMath.grantsHover(SpellLevel.II));
		assertTrue(PixieDustMath.grantsHover(SpellLevel.III));
	}

	@Test
	void hoverDurationIsStrictlyCappedAtMaxHoverSeconds() {
		MageArenaConfig.PixieDust cfg = new MageArenaConfig.PixieDust();
		assertEquals(60, PixieDustMath.hoverDurationTicks(cfg));

		cfg.hoverSeconds = 99.0;
		cfg.maxHoverSeconds = 4.0;
		assertEquals(80, PixieDustMath.hoverDurationTicks(cfg));
	}

	@Test
	void hoverVelocityClampsAntiExploitSpeeds() {
		double[] clamped = PixieDustMath.clampHoverVelocity(3.0, 2.0, 4.0, 0.45, 0.06);
		double hLen = Math.sqrt(clamped[0] * clamped[0] + clamped[2] * clamped[2]);
		assertEquals(0.45, hLen, 1e-6);
		assertEquals(0.06, clamped[1], 1e-6);

		double[] falling = PixieDustMath.clampHoverVelocity(0.1, -1.5, 0.1, 0.45, 0.06);
		assertEquals(-0.06, falling[1], 1e-6);
		assertEquals(0.1, falling[0], 1e-6);
	}

	@Test
	void recastMidHoverPreservesTrueOriginalNoGravityFlag() {
		assertFalse(PixieDustMath.effectiveOriginalNoGravity(false, null));
		assertTrue(PixieDustMath.effectiveOriginalNoGravity(true, null));
		// Recast while already hovering: entity currently has noGravity=true, but saved original is false.
		assertFalse(PixieDustMath.effectiveOriginalNoGravity(true, Boolean.FALSE));
	}
}
