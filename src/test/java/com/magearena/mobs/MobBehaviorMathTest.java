package com.magearena.mobs;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
	void boneDogCircleAndPackAlliesAndSpawnGroupsAreValid() {
		double[] c = MobBehaviorMath.boneDogCircleVector(0.0, 0.0, 5.5, 0.0, 5.5, true);
		assertEquals(1.0, Math.hypot(c[0], c[1]), 1e-6);
		assertEquals(4, MobBehaviorMath.clampPackAllies(99, 4));
		assertEquals(0, MobBehaviorMath.clampPackAllies(-3, 4));
		assertTrue(MobBehaviorMath.isValidSpawnGroup(6, 1, 2));
		assertFalse(MobBehaviorMath.isValidSpawnGroup(6, 3, 2));
		assertFalse(MobBehaviorMath.isValidSpawnGroup(6, 1, 10));
	}
}
