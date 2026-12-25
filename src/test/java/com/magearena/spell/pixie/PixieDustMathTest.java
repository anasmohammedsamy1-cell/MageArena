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

	@Test
	void level3MobilityDefaultsToTenSecondsIndependentOfLegacyHoverCap() {
		MageArenaConfig.PixieDust cfg = new MageArenaConfig.PixieDust();
		assertFalse(PixieDustMath.grantsMobility(SpellLevel.I));
		assertFalse(PixieDustMath.grantsMobility(SpellLevel.II));
		assertTrue(PixieDustMath.grantsMobility(SpellLevel.III));

		assertEquals(200, PixieDustMath.mobilityDurationTicks(cfg));
		assertEquals(0.5, cfg.flightSpeedMultiplier, 1e-6);
		assertEquals(3.0, cfg.groundSpeedMultiplier, 1e-6);

		// Legacy hover cap (4.0 s) must NOT clamp Level III mobility duration (10.0 s).
		cfg.maxHoverSeconds = 4.0;
		cfg.hoverSeconds = 3.0;
		assertEquals(200, PixieDustMath.mobilityDurationTicks(cfg));
	}

	@Test
	void flightVelocityFollowsFull3DLookVectorAtHalfVanillaBaselineWithoutCompounding() {
		double baseAttr = 0.1;
		double expectedSpeed = baseAttr * PixieDustMath.VANILLA_WALK_BLOCKS_PER_TICK_PER_ATTR * 0.5;

		double[] up = PixieDustMath.flightVelocity(0.0, 1.0, 0.0, baseAttr, 0.5);
		assertEquals(0.0, up[0], 1e-6);
		assertEquals(expectedSpeed, up[1], 1e-6);
		assertEquals(0.0, up[2], 1e-6);

		double[] down = PixieDustMath.flightVelocity(0.0, -5.0, 0.0, baseAttr, 0.5);
		assertEquals(-expectedSpeed, down[1], 1e-6);

		double[] horiz = PixieDustMath.flightVelocity(1.0, 0.0, 0.0, baseAttr, 0.5);
		assertEquals(expectedSpeed, horiz[0], 1e-6);
		assertEquals(0.0, horiz[1], 1e-6);

		// Diagonal must stay normalized to the exact same magnitude as axial flight.
		double[] diag = PixieDustMath.flightVelocity(1.0, 1.0, 1.0, baseAttr, 0.5);
		double diagMag = Math.sqrt(diag[0] * diag[0] + diag[1] * diag[1] + diag[2] * diag[2]);
		assertEquals(expectedSpeed, diagMag, 1e-6);

		// Degenerate zero look vector falls back safely without NaN.
		double[] fallback = PixieDustMath.normalizedLookVector(0.0, 0.0, 0.0);
		assertEquals(1.0, Math.sqrt(fallback[0] * fallback[0] + fallback[1] * fallback[1] + fallback[2] * fallback[2]), 1e-6);
	}

	@Test
	void groundSpeedModifierTargetsExactThreeXWithoutStackingSpeedOne() {
		double base = 0.1;

		// No Speed effect (1.0x): modifier +2.0 -> 0.1 * 1.0 * (1 + 2.0) = 0.30 (exact 3.0x).
		double noEffectMod = PixieDustMath.groundSpeedModifierAmount(base, 0.1, 3.0);
		assertEquals(2.0, noEffectMod, 1e-6);
		assertEquals(0.30, 0.1 * (1.0 + noEffectMod), 1e-6);

		// Speed I active (1.2x): modifier +1.5 -> 0.1 * 1.2 * (1 + 1.5) = 0.30 (exact 3.0x, NOT 3.6x).
		double speedOneMod = PixieDustMath.groundSpeedModifierAmount(base, 0.12, 3.0);
		assertEquals(1.5, speedOneMod, 1e-6);
		assertEquals(0.30, 0.12 * (1.0 + speedOneMod), 1e-6);

		// Speed II active (1.4x): still lands on exact 3.0x.
		double speedTwoMod = PixieDustMath.groundSpeedModifierAmount(base, 0.14, 3.0);
		assertEquals(0.30, 0.14 * (1.0 + speedTwoMod), 1e-6);

		// Already >= target speed: returns 0 (does not slow player down).
		assertEquals(0.0, PixieDustMath.groundSpeedModifierAmount(base, 0.35, 3.0), 1e-6);
	}
}
