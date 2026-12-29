package com.magearena.spell.fusion;

import com.magearena.config.ConfigValidator;
import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellBalance;
import com.magearena.spell.SpellLevel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure JUnit tests for S10 Co-op Fusion math, eligibility, deterministic pairing, caps, and config clamping. */
class CoopFusionMathTest {
	private static final UUID P1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
	private static final UUID P2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
	private static final UUID P3 = UUID.fromString("00000000-0000-0000-0000-000000000003");
	private static final String OW = "minecraft:overworld";
	private static final String NETHER = "minecraft:the_nether";

	@Test
	void strictAllowlistHasExactlyNineEligibleSpellsAndExcludesUtilities() {
		List<String> eligible = List.of(
				"fire_ball", "freeze", "magic_missile",
				"dragons_breath", "thunderbolt", "dark_blast",
				"rock", "divine_light", "doom"
		);
		assertEquals(9, FusionEligibility.ELIGIBLE_SPELLS.size());
		for (String id : eligible) {
			assertTrue(FusionEligibility.isEligible(id), id + " must be eligible");
		}
		List<String> excluded = List.of(
				"blink", "worm_hole", "pixie_dust", "bubble", "wisp",
				"polymorph", "sticky_tongue", "unknown_spell", ""
		);
		for (String id : excluded) {
			assertFalse(FusionEligibility.isEligible(id), id + " must NOT be eligible");
		}
		assertFalse(FusionEligibility.isEligible(null));
	}

	@Test
	void effectiveLevelSumsAndClampsAtSix() {
		assertEquals(2, FusionMath.effectiveLevel(1, 1, 6));
		assertEquals(4, FusionMath.effectiveLevel(1, 3, 6));
		assertEquals(5, FusionMath.effectiveLevel(2, 3, 6));
		assertEquals(6, FusionMath.effectiveLevel(3, 3, 6));
		assertEquals(6, FusionMath.effectiveLevel(4, 4, 6));
		assertEquals(5, FusionMath.effectiveLevel(3, 3, 5));
		assertEquals(0, FusionMath.extraRingsAboveLevel3(1));
		assertEquals(0, FusionMath.extraRingsAboveLevel3(3));
		assertEquals(1, FusionMath.extraRingsAboveLevel3(4));
		assertEquals(2, FusionMath.extraRingsAboveLevel3(5));
		assertEquals(3, FusionMath.extraRingsAboveLevel3(6));
	}

	@Test
	void windowAndDistanceBoundariesAreInclusive() {
		assertTrue(FusionMath.isWithinWindow(100L, 120L, 20));
		assertTrue(FusionMath.isWithinWindow(120L, 100L, 20));
		assertFalse(FusionMath.isWithinWindow(100L, 121L, 20));
		assertFalse(FusionMath.isWithinWindow(100L, 100L, -1));

		// Exact 2.0-block boundary must pass; just beyond must fail.
		assertTrue(FusionMath.isWithinDistance(0.0, 64.0, 0.0, 2.0, 64.0, 0.0, 2.0));
		assertTrue(FusionMath.isWithinDistance(0.0, 64.0, 0.0, 0.0, 64.0, 2.0, 2.0));
		assertFalse(FusionMath.isWithinDistance(0.0, 64.0, 0.0, 2.001, 64.0, 0.0, 2.0));
		assertFalse(FusionMath.isWithinDistance(0.0, 64.0, 0.0, 0.0, 64.0, 0.0, -0.5));
	}

	@Test
	void extendedMultipliersAndCapsMatchSpec07And02() {
		MageArenaConfig cfg = new MageArenaConfig();
		assertEquals(1.0, FusionMath.damageMultiplier(1, cfg.fusion, cfg.spells.levels, 4.0), 1e-9);
		assertEquals(1.5, FusionMath.damageMultiplier(2, cfg.fusion, cfg.spells.levels, 4.0), 1e-9);
		assertEquals(2.0, FusionMath.damageMultiplier(3, cfg.fusion, cfg.spells.levels, 4.0), 1e-9);
		assertEquals(2.5, FusionMath.damageMultiplier(4, cfg.fusion, cfg.spells.levels, 4.0), 1e-9);
		assertEquals(3.0, FusionMath.damageMultiplier(5, cfg.fusion, cfg.spells.levels, 4.0), 1e-9);
		assertEquals(3.5, FusionMath.damageMultiplier(6, cfg.fusion, cfg.spells.levels, 4.0), 1e-9);

		// Hard global damage multiplier cap of x4.0 can never be bypassed even by bad config values.
		MageArenaConfig extreme = new MageArenaConfig();
		extreme.fusion.damageLevel6 = 9.0;
		assertEquals(4.0, FusionMath.damageMultiplier(6, extreme.fusion, extreme.spells.levels, 10.0), 1e-9);
		assertEquals(4.0, SpellBalance.effectiveDamageMultiplier("fire_ball", 6, extreme), 1e-9);

		assertEquals(2.5, FusionMath.areaMultiplier(4, cfg.fusion, cfg.spells.levels), 1e-9);
		assertEquals(3.0, FusionMath.areaMultiplier(5, cfg.fusion, cfg.spells.levels), 1e-9);
		assertEquals(3.5, FusionMath.areaMultiplier(6, cfg.fusion, cfg.spells.levels), 1e-9);

		// Explosion power preserves S04 I-III (8/10/12) and scales IV-VI (14/16/16), strictly capped at 16.
		assertEquals(8.0, FusionMath.explosionPower(1, cfg.spells.fireBall, cfg.fusion, 16), 1e-9);
		assertEquals(10.0, FusionMath.explosionPower(2, cfg.spells.fireBall, cfg.fusion, 16), 1e-9);
		assertEquals(12.0, FusionMath.explosionPower(3, cfg.spells.fireBall, cfg.fusion, 16), 1e-9);
		assertEquals(14.0, FusionMath.explosionPower(4, cfg.spells.fireBall, cfg.fusion, 16), 1e-9);
		assertEquals(16.0, FusionMath.explosionPower(5, cfg.spells.fireBall, cfg.fusion, 16), 1e-9);
		assertEquals(16.0, FusionMath.explosionPower(6, cfg.spells.fireBall, cfg.fusion, 16), 1e-9);
		extreme.fusion.explosionPowerLevel6 = 99;
		assertEquals(16.0, FusionMath.explosionPower(6, extreme.spells.fireBall, extreme.fusion, 32), 1e-9);
	}

	@Test
	void spellBalanceLeavesLevels1To3Identical() {
		MageArenaConfig cfg = new MageArenaConfig();
		for (String id : List.of("fire_ball", "magic_missile", "thunderbolt", "doom", "divine_light")) {
			for (SpellLevel lv : SpellLevel.values()) {
				assertEquals(
						SpellBalance.damageMultiplier(id, lv, cfg),
						SpellBalance.effectiveDamageMultiplier(id, lv.number(), cfg),
						1e-9,
						id + " " + lv + " must remain untouched by S10");
			}
		}
	}

	@Test
	void partnerSelectionRejectsSelfDimensionExpiredDistanceAndPrefersSameSpellThenFifo() {
		FusionMath.PairingCandidate self = new FusionMath.PairingCandidate(
				1, P1, OW, "fire_ball", 1, 0, 64, 0, 100, 120);
		FusionMath.PairingCandidate otherDim = new FusionMath.PairingCandidate(
				2, P2, NETHER, "fire_ball", 1, 0, 64, 0, 100, 120);
		FusionMath.PairingCandidate expired = new FusionMath.PairingCandidate(
				3, P2, OW, "fire_ball", 1, 0, 64, 0, 79, 99);
		FusionMath.PairingCandidate tooFar = new FusionMath.PairingCandidate(
				4, P2, OW, "fire_ball", 1, 2.5, 64, 0, 100, 120);

		assertNull(FusionMath.selectBestPartner(
				List.of(self, otherDim, expired, tooFar),
				P1, OW, "fire_ball", 0, 64, 0, 100, 20, 2.0));

		// Different spell queued earlier vs same spell queued later -> same spell wins.
		FusionMath.PairingCandidate diffEarly = new FusionMath.PairingCandidate(
				10, P2, OW, "freeze", 2, 1.0, 64, 0, 100, 120);
		FusionMath.PairingCandidate sameLate = new FusionMath.PairingCandidate(
				11, P3, OW, "fire_ball", 3, 2.0, 64, 0, 105, 125);
		FusionMath.PairingCandidate pick = FusionMath.selectBestPartner(
				List.of(diffEarly, sameLate),
				P1, OW, "fire_ball", 0, 64, 0, 106, 20, 2.0);
		assertNotNull(pick);
		assertEquals(P3, pick.casterId());

		// Tie on same-spell -> earliest castTick wins; tie on castTick -> smallest sequenceId wins.
		FusionMath.PairingCandidate seqHigh = new FusionMath.PairingCandidate(
				20, P2, OW, "fire_ball", 1, 0.5, 64, 0, 100, 120);
		FusionMath.PairingCandidate seqLow = new FusionMath.PairingCandidate(
				19, P3, OW, "fire_ball", 1, 0.5, 64, 0, 100, 120);
		FusionMath.PairingCandidate tiePick = FusionMath.selectBestPartner(
				List.of(seqHigh, seqLow),
				P1, OW, "fire_ball", 0, 64, 0, 100, 20, 2.0);
		assertNotNull(tiePick);
		assertEquals(19L, tiePick.sequenceId());
	}

	@Test
	void orbitHelixOffsetsStayOppositeAndSanitizedAreaMultiplierMatches15() {
		double radius = 0.65;
		double[] a = FusionMath.orbitHelixOffset(0.0, 0.0, 1.0, radius, 0.7);
		double[] b = FusionMath.orbitHelixOffset(0.0, 0.0, 1.0, radius, 0.7 + Math.PI);
		assertEquals(0.0, a[0] + b[0], 1e-6);
		assertEquals(0.0, a[1] + b[1], 1e-6);
		assertEquals(0.0, a[2] + b[2], 1e-6);
		assertEquals(radius, Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]), 1e-6);

		assertEquals(1.0, FusionMath.safeOrbitAreaMultiplier(Double.NaN), 1e-9);
		assertEquals(1.0, FusionMath.safeOrbitAreaMultiplier(0.5), 1e-9);
		assertEquals(1.5, FusionMath.safeOrbitAreaMultiplier(1.5), 1e-9);
		assertEquals(3.0, FusionMath.safeOrbitAreaMultiplier(9.0), 1e-9);

		MageArenaConfig cfg = new MageArenaConfig();
		assertEquals(1.5 * 3.0, FusionMath.scaledArea(3.0, 3.0, 1, 1.5, cfg.fusion, cfg.spells.levels), 1e-9);
	}

	@Test
	void configValidatorClampsFusionBoundsAndMonotonicity() {
		MageArenaConfig cfg = new MageArenaConfig();
		cfg.fusion.windowTicks = 500;
		cfg.fusion.distanceBlocks = 0.1;
		cfg.fusion.maxEffectiveLevel = 9;
		cfg.fusion.damageLevel4 = 3.2;
		cfg.fusion.damageLevel5 = 2.0; // below L4 -> clamped up to L4
		cfg.fusion.damageLevel6 = 6.0; // above 4.0 -> clamped to 4.0
		cfg.fusion.areaLevel4 = 2.8;
		cfg.fusion.areaLevel5 = 2.0;
		cfg.fusion.areaLevel6 = 9.0;
		cfg.fusion.explosionPowerLevel4 = 15;
		cfg.fusion.explosionPowerLevel5 = 10;
		cfg.fusion.explosionPowerLevel6 = 30;
		cfg.fusion.orbitAreaMultiplier = 8.0;
		cfg.fusion.orbitHelixRadius = 9.0;
		cfg.fusion.orbitSpinDegreesPerTick = -5.0;
		cfg.fusion.orbitFxDurationTicks = 999;
		cfg.fusion.maxPendingCasts = 1;
		cfg.fusion.maxActiveOrbits = 999;

		List<String> warnings = ConfigValidator.sanitize(cfg);
		assertFalse(warnings.isEmpty());
		assertEquals(100, cfg.fusion.windowTicks);
		assertEquals(0.5, cfg.fusion.distanceBlocks, 1e-9);
		assertEquals(6, cfg.fusion.maxEffectiveLevel);
		assertEquals(3.2, cfg.fusion.damageLevel4, 1e-9);
		assertEquals(3.2, cfg.fusion.damageLevel5, 1e-9);
		assertEquals(4.0, cfg.fusion.damageLevel6, 1e-9);
		assertEquals(2.8, cfg.fusion.areaLevel4, 1e-9);
		assertEquals(2.8, cfg.fusion.areaLevel5, 1e-9);
		assertEquals(5.0, cfg.fusion.areaLevel6, 1e-9);
		assertEquals(15, cfg.fusion.explosionPowerLevel4);
		assertEquals(15, cfg.fusion.explosionPowerLevel5);
		assertEquals(16, cfg.fusion.explosionPowerLevel6);
		assertEquals(3.0, cfg.fusion.orbitAreaMultiplier, 1e-9);
		assertEquals(2.5, cfg.fusion.orbitHelixRadius, 1e-9);
		assertEquals(0.0, cfg.fusion.orbitSpinDegreesPerTick, 1e-9);
		assertEquals(200, cfg.fusion.orbitFxDurationTicks);
		assertEquals(4, cfg.fusion.maxPendingCasts);
		assertEquals(256, cfg.fusion.maxActiveOrbits);
	}
}
