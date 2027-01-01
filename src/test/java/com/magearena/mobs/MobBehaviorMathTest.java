package com.magearena.mobs;

import com.magearena.config.MageArenaConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobBehaviorMathTest {
	@Test
	void rosterHasExactTenUniqueMobs() {
		assertEquals(10, MobBehaviorMath.ROSTER_IDS.size());
		assertEquals(10, MobBehaviorMath.NON_NETHER_TAG_MOBS.size());
		assertTrue(MobBehaviorMath.ROSTER_IDS.contains("shadow_wizard"));
		assertTrue(MobBehaviorMath.ROSTER_IDS.contains("ember_wizard"));
		assertTrue(MobBehaviorMath.ROSTER_IDS.contains("storm_hawk"));
	}

	@Test
	void wizardSpellRotationCyclesExactSpecThreeSpells() {
		assertEquals("fire_ball", MobBehaviorMath.selectWizardSpell(0));
		assertEquals("magic_missile", MobBehaviorMath.selectWizardSpell(1));
		assertEquals("freeze", MobBehaviorMath.selectWizardSpell(2));
		assertEquals("fire_ball", MobBehaviorMath.selectWizardSpell(3));
		assertEquals("freeze", MobBehaviorMath.selectWizardSpell(-1));
	}

	@Test
	void wizardBlinkTriggerAndRetreatOffsetAreBounded() {
		assertTrue(MobBehaviorMath.shouldWizardBlink(3.5, 4.5, 0));
		assertFalse(MobBehaviorMath.shouldWizardBlink(6.0, 4.5, 0));
		assertFalse(MobBehaviorMath.shouldWizardBlink(2.0, 4.5, 10));
		double[] off = MobBehaviorMath.retreatOffset(10.0, 0.0, 6.0, 0.0, 8.0);
		assertEquals(8.0, Math.hypot(off[0], off[1]), 1e-6);
		assertTrue(off[0] > 0.0);
	}

	@Test
	void thornTreantFireWeaknessAppliesOnlyToFireDamage() {
		assertEquals(10.0, MobBehaviorMath.applyFireWeakness(5.0, true, 2.0), 1e-6);
		assertEquals(5.0, MobBehaviorMath.applyFireWeakness(5.0, false, 2.0), 1e-6);
		assertEquals(20.0, MobBehaviorMath.applyFireWeakness(5.0, true, 9.0), 1e-6);
		assertEquals(5.0, MobBehaviorMath.applyFireWeakness(5.0, true, 0.5), 1e-6);
	}

	@Test
	void crystalGolemShatterIsStrictlyOneShot() {
		assertFalse(MobBehaviorMath.shouldCrystalGolemShatter(false, 40.0, 80.0, 0.35));
		assertTrue(MobBehaviorMath.shouldCrystalGolemShatter(false, 28.0, 80.0, 0.35));
		assertFalse(MobBehaviorMath.shouldCrystalGolemShatter(true, 10.0, 80.0, 0.35));
		assertFalse(MobBehaviorMath.shouldCrystalGolemShatter(false, 0.0, 80.0, 0.35));
	}

	@Test
	void stormHawkVelocityClampBoundsMagnitude() {
		double[] clamped = MobBehaviorMath.clampHorizontalVelocity(3.0, 0.0, 4.0, 0.85);
		assertEquals(0.85, Math.sqrt(clamped[0] * clamped[0] + clamped[1] * clamped[1] + clamped[2] * clamped[2]), 1e-6);
		double[] ok = MobBehaviorMath.clampHorizontalVelocity(0.2, 0.1, 0.2, 0.85);
		assertEquals(0.2, ok[0], 1e-6);
	}

	@Test
	void stormHawkWindPushProvidesBoundedDirectionalKnockbackAndLift() {
		MageArenaConfig.Mobs cfg = new MageArenaConfig.Mobs();
		double[] push = MobBehaviorMath.computeStormHawkWindPush(
				0.0, 0.0, 3.0, 4.0,
				cfg.stormHawkWindPushStrength, cfg.stormHawkWindVerticalLift, cfg.stormHawkMaxLaunchVelocity);
		double mag = Math.sqrt(push[0] * push[0] + push[1] * push[1] + push[2] * push[2]);
		assertTrue(push[0] > 0.0 && push[2] > 0.0, "push must direct away from hawk");
		assertTrue(push[1] > 0.25, "push must lift target vertically");
		assertTrue(mag <= cfg.stormHawkMaxLaunchVelocity + 1e-6, "push magnitude must be bounded");
		assertTrue(mag > 0.90, "default wind push must feel noticeably stronger than weak nudge");
	}

	@Test
	void boneDogCircleAndPackAlliesAndSpawnGroupsAreValid() {
		double[] c = MobBehaviorMath.boneDogCircleVector(0.0, 0.0, 5.5, 0.0, 5.5, true);
		assertEquals(1.0, Math.hypot(c[0], c[1]), 1e-6);
		assertEquals(4, MobBehaviorMath.clampPackAllies(99, 4));
		assertEquals(0, MobBehaviorMath.clampPackAllies(-3, 4));
		assertTrue(MobBehaviorMath.isValidSpawnGroup(6, 1, 2));
		assertFalse(MobBehaviorMath.isValidSpawnGroup(6, 3, 2));
		assertFalse(MobBehaviorMath.isValidSpawnGroup(6, 1, 10));
	}

	@Test
	void boneDogBallisticLeapArcsUpwardAndHandlesElevation() {
		double[] flat = MobBehaviorMath.ballisticLeapVelocity(0, 64, 0, 5, 64, 0, 1.15, 0.42, 0.72);
		assertTrue(flat[0] > 0.3, "flat leap must advance horizontally toward target");
		assertTrue(flat[1] >= 0.42 && flat[1] <= 0.72, "flat leap must lift visibly off the ground");
		assertEquals(0.0, flat[2], 1e-6);

		double[] uphill = MobBehaviorMath.ballisticLeapVelocity(0, 64, 0, 4, 67, 0, 1.15, 0.42, 0.72);
		assertTrue(uphill[1] > flat[1] || uphill[1] == 0.72, "uphill leap must arc higher than flat leap");
	}

	@Test
	void boggartPhaseMachineCyclesExplicitlyAndBlocksBuriedMelee() {
		assertEquals(MobBehaviorMath.BoggartPhase.SURFACED,
				MobBehaviorMath.nextBoggartPhase(MobBehaviorMath.BoggartPhase.SURFACED, 0, false));
		assertEquals(MobBehaviorMath.BoggartPhase.TELEGRAPHING,
				MobBehaviorMath.nextBoggartPhase(MobBehaviorMath.BoggartPhase.SURFACED, 0, true));
		assertEquals(MobBehaviorMath.BoggartPhase.TELEGRAPHING,
				MobBehaviorMath.nextBoggartPhase(MobBehaviorMath.BoggartPhase.TELEGRAPHING, 3, true));
		assertEquals(MobBehaviorMath.BoggartPhase.SINKING,
				MobBehaviorMath.nextBoggartPhase(MobBehaviorMath.BoggartPhase.TELEGRAPHING, 0, false));
		assertEquals(MobBehaviorMath.BoggartPhase.BURROWED,
				MobBehaviorMath.nextBoggartPhase(MobBehaviorMath.BoggartPhase.SINKING, 0, false));
		assertEquals(MobBehaviorMath.BoggartPhase.EMERGING,
				MobBehaviorMath.nextBoggartPhase(MobBehaviorMath.BoggartPhase.BURROWED, 0, false));
		assertEquals(MobBehaviorMath.BoggartPhase.SURFACED,
				MobBehaviorMath.nextBoggartPhase(MobBehaviorMath.BoggartPhase.EMERGING, 0, false));

		assertTrue(MobBehaviorMath.boggartCanMelee(MobBehaviorMath.BoggartPhase.SURFACED));
		assertFalse(MobBehaviorMath.boggartCanMelee(MobBehaviorMath.BoggartPhase.TELEGRAPHING));
		assertFalse(MobBehaviorMath.boggartCanMelee(MobBehaviorMath.BoggartPhase.SINKING));
		assertFalse(MobBehaviorMath.boggartCanMelee(MobBehaviorMath.BoggartPhase.BURROWED));
		assertFalse(MobBehaviorMath.boggartCanMelee(MobBehaviorMath.BoggartPhase.EMERGING));

		assertEquals(0.0F, MobBehaviorMath.boggartPhaseProgress(10, 10), 1e-6F);
		assertEquals(0.5F, MobBehaviorMath.boggartPhaseProgress(5, 10), 1e-6F);
		assertEquals(1.0F, MobBehaviorMath.boggartPhaseProgress(0, 10), 1e-6F);
	}

	@Test
	void frogTongueExtensionCurveExtendsHoldsAndRetracts() {
		assertEquals(0.0, MobBehaviorMath.tongueExtensionFraction(0, 14), 1e-6);
		assertEquals(0.0, MobBehaviorMath.tongueExtensionFraction(14, 14), 1e-6);
		assertEquals(1.0, MobBehaviorMath.tongueExtensionFraction(8, 14), 1e-6);
		double midExtend = MobBehaviorMath.tongueExtensionFraction(12, 14);
		double midRetract = MobBehaviorMath.tongueExtensionFraction(3, 14);
		assertTrue(midExtend > 0.0 && midExtend < 1.0);
		assertTrue(midRetract > 0.0 && midRetract < 1.0);
	}

	@Test
	void threatTiersAndSpawnWeightsMatchConfiguredHierarchy() {
		MageArenaConfig.Mobs cfg = new MageArenaConfig.Mobs();
		for (String id : MobBehaviorMath.ROSTER_IDS) {
			assertTrue(MobBehaviorMath.THREAT_TIERS.containsKey(id), "missing tier for " + id);
		}
		assertThrows(IllegalArgumentException.class, () -> MobBehaviorMath.threatTierFor("not_a_mob"));

		int baseline = cfg.sporelingSpawnWeight;
		assertTrue(MobBehaviorMath.isWeightInTierBand(cfg.sporelingSpawnWeight, MobBehaviorMath.ThreatTier.COMMON, baseline));
		assertTrue(MobBehaviorMath.isWeightInTierBand(cfg.skeletonArmySpawnWeight, MobBehaviorMath.ThreatTier.COMMON, baseline));
		assertTrue(MobBehaviorMath.isWeightInTierBand(cfg.boneDogSpawnWeight, MobBehaviorMath.ThreatTier.COMMON, baseline));
		assertTrue(MobBehaviorMath.isWeightInTierBand(cfg.boggartSpawnWeight, MobBehaviorMath.ThreatTier.INTERMEDIATE, baseline));
		assertTrue(MobBehaviorMath.isWeightInTierBand(cfg.frogWarriorSpawnWeight, MobBehaviorMath.ThreatTier.INTERMEDIATE, baseline));
		assertTrue(MobBehaviorMath.isWeightInTierBand(cfg.shadowWizardSpawnWeight, MobBehaviorMath.ThreatTier.DANGEROUS, baseline));
		assertTrue(MobBehaviorMath.isWeightInTierBand(cfg.emberWizardSpawnWeight, MobBehaviorMath.ThreatTier.DANGEROUS, baseline));
		assertTrue(MobBehaviorMath.isWeightInTierBand(cfg.thornTreantSpawnWeight, MobBehaviorMath.ThreatTier.DANGEROUS, baseline));
		assertTrue(MobBehaviorMath.isWeightInTierBand(cfg.stormHawkSpawnWeight, MobBehaviorMath.ThreatTier.RARE_ELITE, baseline));
		assertTrue(MobBehaviorMath.isWeightInTierBand(cfg.crystalGolemSpawnWeight, MobBehaviorMath.ThreatTier.RARE_ELITE, baseline));

		// Vanilla Creeper=100 comparison sanity check
		assertTrue(MobBehaviorMath.spawnWeightRatio(cfg.sporelingSpawnWeight, MobBehaviorMath.VANILLA_COMMON_HOSTILE_WEIGHT) < 0.60);
		assertTrue(MobBehaviorMath.spawnWeightRatio(cfg.crystalGolemSpawnWeight, MobBehaviorMath.VANILLA_COMMON_HOSTILE_WEIGHT) <= 0.10);
	}

	@Test
	void vanillaArmorMathShowsClearEarlyVsEndgameProgression() {
		MageArenaConfig.Mobs cfg = new MageArenaConfig.Mobs();
		int woodVsSpore = MobBehaviorMath.expectedHitsToKill(cfg.sporelingHp, 4.0, 0.0, 0.0);
		int woodVsGolem = MobBehaviorMath.expectedHitsToKill(cfg.crystalGolemHp, 4.0, cfg.crystalGolemArmor, cfg.crystalGolemToughness);
		int diamondVsGolem = MobBehaviorMath.expectedHitsToKill(cfg.crystalGolemHp, 7.0, cfg.crystalGolemArmor, cfg.crystalGolemToughness);
		assertEquals(4, woodVsSpore);
		assertTrue(woodVsGolem >= 40, "wooden sword must take sustained effort vs Crystal Golem, got " + woodVsGolem);
		assertTrue(diamondVsGolem < woodVsGolem, "diamond gear must substantially outpace wooden sword");
	}
}
