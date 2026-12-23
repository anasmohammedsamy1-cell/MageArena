package com.magearena.spell.fireball;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FireBallMathTest {
	@Test
	void directDamageScalesByLevelAndRespectsGlobalCap() {
		assertEquals(16.0, FireBallMath.directDamage(16.0, 1.0, 4.0), 1e-6);
		assertEquals(24.0, FireBallMath.directDamage(16.0, 1.5, 4.0), 1e-6);
		assertEquals(32.0, FireBallMath.directDamage(16.0, 2.0, 4.0), 1e-6);
		assertEquals(64.0, FireBallMath.directDamage(16.0, 9.0, 4.0), 1e-6);
	}

	@Test
	void glassRadiusMatchesSpecPerLevel() {
		assertEquals(2.5, FireBallMath.glassRadius(1, 2.5, 3.4, 4.4), 1e-6);
		assertEquals(3.4, FireBallMath.glassRadius(2, 2.5, 3.4, 4.4), 1e-6);
		assertEquals(4.4, FireBallMath.glassRadius(3, 2.5, 3.4, 4.4), 1e-6);
	}

	@Test
	void creeperPowerFollowsSpecAndArcaneRankAndCapsAtSixteen() {
		assertEquals(8.0, FireBallMath.creeperPower(1, 0, 8.0, 10.0, 12.0, 0.1, 2.0, 16.0), 1e-6);
		assertEquals(10.0, FireBallMath.creeperPower(2, 0, 8.0, 10.0, 12.0, 0.1, 2.0, 16.0), 1e-6);
		assertEquals(12.0, FireBallMath.creeperPower(3, 0, 8.0, 10.0, 12.0, 0.1, 2.0, 16.0), 1e-6);
		// +0.1 per Arcane Rank point
		assertEquals(8.5, FireBallMath.creeperPower(1, 5, 8.0, 10.0, 12.0, 0.1, 2.0, 16.0), 1e-6);
		// Max +2.0 rank bonus even at rank 50
		assertEquals(10.0, FireBallMath.creeperPower(1, 50, 8.0, 10.0, 12.0, 0.1, 2.0, 16.0), 1e-6);
		assertEquals(14.0, FireBallMath.creeperPower(3, 50, 8.0, 10.0, 12.0, 0.1, 2.0, 16.0), 1e-6);
		// Extended fusion levels IV-VI capped at 16
		assertEquals(16.0, FireBallMath.creeperPower(4, 50, 8.0, 10.0, 12.0, 0.1, 2.0, 16.0), 1e-6);
		assertEquals(16.0, FireBallMath.creeperPower(6, 50, 8.0, 10.0, 12.0, 0.1, 2.0, 16.0), 1e-6);
	}

	@Test
	void chargedCreeperPowerStacksWithoutExceedingCap() {
		assertEquals(10.0, FireBallMath.chargedCreeperPower(8.0, 2.0, 16.0), 1e-6);
		assertEquals(16.0, FireBallMath.chargedCreeperPower(15.0, 4.0, 16.0), 1e-6);
		assertEquals(16.0, FireBallMath.chargedCreeperPower(16.0, 2.0, 16.0), 1e-6);
	}

	@Test
	void bossAndSelfDamageModifiersMatchSpec() {
		assertEquals(8.0, FireBallMath.bossDamage(16.0, 0.5), 1e-6);
		assertEquals(4.8, FireBallMath.casterSelfDamage(16.0, 0.7), 1e-6);
	}

	@Test
	void blockClassificationProtectsHardBlocksAndMapsInteractions() {
		assertTrue(FireBallMath.isIgnoredBlockId("obsidian"));
		assertTrue(FireBallMath.isIgnoredBlockId("crying_obsidian"));
		assertTrue(FireBallMath.isIgnoredBlockId("bedrock"));
		assertTrue(FireBallMath.isIgnoredBlockId("deepslate"));
		assertTrue(FireBallMath.isIgnoredBlockId("cobbled_deepslate"));
		assertTrue(FireBallMath.isIgnoredBlockId("deepslate_bricks"));
		assertFalse(FireBallMath.isIgnoredBlockId("sand"));

		assertEquals(FireBallMath.BlockAction.NONE, FireBallMath.classifyBlock("obsidian", true, true));
		assertEquals(FireBallMath.BlockAction.NONE, FireBallMath.classifyBlock("deepslate", true, true));
		assertEquals(FireBallMath.BlockAction.NONE, FireBallMath.classifyBlock("bedrock", true, true));
		assertEquals(FireBallMath.BlockAction.TO_GLASS, FireBallMath.classifyBlock("sand", false, true));
		assertEquals(FireBallMath.BlockAction.TO_GLASS, FireBallMath.classifyBlock("red_sand", false, false));
		assertEquals(FireBallMath.BlockAction.MELT_AIR, FireBallMath.classifyBlock("snow", false, true));
		assertEquals(FireBallMath.BlockAction.MELT_WATER, FireBallMath.classifyBlock("ice", false, false));
		assertEquals(FireBallMath.BlockAction.MELT_WATER, FireBallMath.classifyBlock("snow_block", false, true));
		assertEquals(FireBallMath.BlockAction.IGNITE_TNT, FireBallMath.classifyBlock("tnt", true, true));
		assertEquals(FireBallMath.BlockAction.IGNITE_FLAMMABLE, FireBallMath.classifyBlock("oak_planks", true, true));
		assertEquals(FireBallMath.BlockAction.NONE, FireBallMath.classifyBlock("oak_planks", true, false));
	}

	@Test
	void launchAndStepVelocityCreateDownwardArc() {
		double[] v0 = FireBallMath.launchVelocity(0.0, 0.0, 1.0, 0.85, 0.08);
		assertTrue(v0[1] > 0.0, "upward boost should launch slightly upward");
		double speed = Math.sqrt(v0[0] * v0[0] + v0[1] * v0[1] + v0[2] * v0[2]);
		assertEquals(0.85, speed, 1e-6);

		double[] v1 = FireBallMath.stepVelocity(v0[0], v0[1], v0[2], 0.035);
		assertEquals(v0[1] - 0.035, v1[1], 1e-6);
		assertEquals(v0[0], v1[0], 1e-6);
		assertEquals(v0[2], v1[2], 1e-6);
	}

	@Test
	void visualRingCountAndRadiusScaleWithLevel() {
		assertEquals(1, FireBallMath.ringCountForLevel(1));
		assertEquals(2, FireBallMath.ringCountForLevel(2));
		assertEquals(3, FireBallMath.ringCountForLevel(3));
		assertTrue(FireBallMath.ringRadiusForLevel(2) > FireBallMath.ringRadiusForLevel(1));
		assertTrue(FireBallMath.ringRadiusForLevel(3) > FireBallMath.ringRadiusForLevel(2));
	}

	@Test
	void ordinaryBlocksAreNeverIgnitedOrModified() {
		for (String id : new String[]{"stone", "cobblestone", "dirt", "grass_block", "bricks", "stone_bricks", "gravel", "glass", "iron_ore"}) {
			assertTrue(FireBallMath.isNonFlammableOrdinaryBlock(id), id + " must be classified as ordinary non-flammable");
			assertEquals(FireBallMath.BlockAction.NONE, FireBallMath.classifyBlock(id, true, true),
					id + " must never ignite even if isFlammable=true");
		}
		assertFalse(FireBallMath.isNonFlammableOrdinaryBlock("oak_planks"));
		assertEquals(FireBallMath.BlockAction.IGNITE_FLAMMABLE, FireBallMath.classifyBlock("oak_planks", true, true));
	}

	@Test
	void crosshairDotAndSteeringMaintainSpeedAndClampTurn() {
		assertEquals(1.0, FireBallMath.crosshairDot(0, 0, 1, 0, 0, 5), 1e-6);
		assertEquals(0.0, FireBallMath.crosshairDot(0, 0, 1, 1, 0, 0), 1e-6);

		double[] steered = FireBallMath.steerDirection(0.0, 0.0, 0.28, 1.0, 0.0, 0.0, 18.0, 0.28);
		double speed = Math.sqrt(steered[0] * steered[0] + steered[1] * steered[1] + steered[2] * steered[2]);
		assertEquals(0.28, speed, 1e-6);
		double angleDeg = Math.toDegrees(Math.acos(steered[2] / speed));
		assertTrue(angleDeg > 10.0 && angleDeg <= 19.0, "turn should be gently clamped near 18 deg, got " + angleDeg);
	}

	@Test
	void levelThreeCraterProtectsHardBlocksAndBreaksCore() {
		assertTrue(FireBallMath.shouldBreakInLevel3Crater("stone", 1.5F, 0, 0, 0, 3.2));
		assertTrue(FireBallMath.shouldBreakInLevel3Crater("cobblestone", 2.0F, 1, 0, 1, 3.2));
		assertTrue(FireBallMath.shouldBreakInLevel3Crater("dirt", 0.5F, -1, 0, 0, 3.2));
		// Protected IDs and high/negative destroySpeed never break.
		assertFalse(FireBallMath.shouldBreakInLevel3Crater("obsidian", 50.0F, 0, 0, 0, 3.2));
		assertFalse(FireBallMath.shouldBreakInLevel3Crater("crying_obsidian", 50.0F, 0, 0, 0, 3.2));
		assertFalse(FireBallMath.shouldBreakInLevel3Crater("bedrock", -1.0F, 0, 0, 0, 3.2));
		assertFalse(FireBallMath.shouldBreakInLevel3Crater("deepslate", 3.0F, 0, 0, 0, 3.2));
		assertFalse(FireBallMath.shouldBreakInLevel3Crater("cobbled_deepslate", 3.5F, 0, 0, 0, 3.2));
		assertFalse(FireBallMath.shouldBreakInLevel3Crater("ancient_debris", 30.0F, 5, 0, 0, 3.2));
		assertFalse(FireBallMath.shouldBreakInLevel3Crater("reinforced_deepslate", 55.0F, 0, 0, 0, 3.2));
		// TNT is ignited instead of broken directly.
		assertFalse(FireBallMath.shouldBreakInLevel3Crater("tnt", 0.0F, 0, 0, 0, 3.2));
		// Disabled radius or outside crater never breaks.
		assertFalse(FireBallMath.shouldBreakInLevel3Crater("stone", 1.5F, 0, 0, 0, 0.0));
		assertFalse(FireBallMath.shouldBreakInLevel3Crater("stone", 1.5F, 4, 0, 0, 3.2));
	}
}
