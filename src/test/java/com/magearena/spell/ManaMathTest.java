package com.magearena.spell;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ManaMathTest {

	@Test
	void maxManaIsBaseWithBonusButNeverAboveCap() {
		assertEquals(100, ManaMath.maxMana(100, 0, 200));
		assertEquals(150, ManaMath.maxMana(100, 50, 200));
		assertEquals(200, ManaMath.maxMana(100, 500, 200), "spec 02: max mana bonus is capped at 200");
	}

	@Test
	void negativeBonusDoesNotLowerMaxBelowBase() {
		assertEquals(100, ManaMath.maxMana(100, -30, 200));
	}

	@Test
	void regenAddsPerSecondAndClampsToMax() {
		assertEquals(13, ManaMath.regenOneSecond(10, 100, 3));
		assertEquals(100, ManaMath.regenOneSecond(99, 100, 3));
		assertEquals(100, ManaMath.regenOneSecond(100, 100, 3));
	}

	@Test
	void clampKeepsValuesInRange() {
		assertEquals(0, ManaMath.clamp(-5, 0, 100));
		assertEquals(100, ManaMath.clamp(250, 0, 100));
		assertEquals(42, ManaMath.clamp(42, 0, 100));
	}

	@Test
	void levelMultiplierCostRoundsUp() {
		assertEquals(15, ManaMath.manaCost(15, 1.0), "level I costs base");
		assertEquals(19, ManaMath.manaCost(15, 1.25), "15 x 1.25 = 18.75, shown as 19");
		assertEquals(23, ManaMath.manaCost(15, 1.5), "15 x 1.5 = 22.5, shown as 23");
		assertEquals(20, ManaMath.manaCost(20, 1.0));
	}

	@Test
	void affordabilityIsInclusive() {
		assertTrue(ManaMath.canAfford(15, 15));
		assertFalse(ManaMath.canAfford(14, 15));
	}
}
