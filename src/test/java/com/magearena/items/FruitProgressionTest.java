package com.magearena.items;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FruitProgressionTest {
	@Test
	void mapsAllSixteenSpellsExactlyOnceAcrossSevenSchools() {
		assertEquals(7, FruitSchool.values().length);
		Map<String, FruitSchool> mappings = FruitSchool.spellMappings();
		assertEquals(16, mappings.size());
		Set<String> allSixteen = Set.of(
				"fire_ball", "dragons_breath", "freeze", "worm_hole", "blink",
				"thunderbolt", "dark_blast", "wisp", "doom",
				"divine_light", "bubble", "rock", "magic_missile",
				"polymorph", "sticky_tongue", "pixie_dust");
		assertEquals(allSixteen, mappings.keySet());
	}

	@Test
	void enforcesExactCostsAndLeavesExcessUntouched() {
		var d1 = FruitSchool.EMBER_BERRY.evaluateUpgrade(Map.of("fire_ball", 1), 5, 3, 6);
		assertTrue(d1.canUpgrade());
		assertEquals("fire_ball", d1.spellId());
		assertEquals(2, d1.toLevel());
		assertEquals(3, d1.cost());

		var d2 = FruitSchool.EMBER_BERRY.evaluateUpgrade(Map.of("fire_ball", 2), 10, 3, 6);
		assertTrue(d2.canUpgrade());
		assertEquals(3, d2.toLevel());
		assertEquals(6, d2.cost());
	}

	@Test
	void rejectsInsufficientNoSpellAndMaxLevel() {
		var noSpell = FruitSchool.FROSTBLOOM.evaluateUpgrade(Map.of("fire_ball", 1), 9, 3, 6);
		assertFalse(noSpell.canUpgrade());
		assertEquals(FruitSchool.UpgradeDecision.Status.NO_LEARNED_SPELL, noSpell.status());

		var insufficient = FruitSchool.FROSTBLOOM.evaluateUpgrade(Map.of("freeze", 1), 2, 3, 6);
		assertEquals(FruitSchool.UpgradeDecision.Status.INSUFFICIENT_FRUIT, insufficient.status());
		assertEquals(3, insufficient.cost());

		var maxLevel = FruitSchool.FROSTBLOOM.evaluateUpgrade(Map.of("freeze", 3), 99, 3, 6);
		assertEquals(FruitSchool.UpgradeDecision.Status.ALL_MAX_LEVEL, maxLevel.status());
	}
}
