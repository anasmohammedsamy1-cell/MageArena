package com.magearena.items;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoupRulesTest {
	@Test
	void capsStacksAtThreeAndRefreshesDuration() {
		var s = SoupRules.applyDrink(null, 14400, 3);
		assertEquals(1, s.stacks());
		assertEquals(14400, s.remainingTicks());

		s = SoupRules.applyDrink(new SoupRules.SoupState(s.stacks(), 100), 14400, 3);
		assertEquals(2, s.stacks());
		assertEquals(14400, s.remainingTicks());

		s = SoupRules.applyDrink(s, 14400, 3);
		assertEquals(3, s.stacks());

		s = SoupRules.applyDrink(s, 14400, 5); // respects hard cap of 3
		assertEquals(3, s.stacks());
	}

	@Test
	void clampsDurationToSpecRange() {
		assertEquals(600 * 20, SoupRules.durationTicks(10));
		assertEquals(900 * 20, SoupRules.durationTicks(5000));
		assertEquals(720 * 20, SoupRules.durationTicks(720));
	}

	@Test
	void computesEffectsAndEnforcesGlobalDamageCap() {
		assertEquals(12.0, SoupRules.logSoupHealthBonus(3, 4.0, 3), 1e-6);
		assertEquals(1.3, SoupRules.applyRockSoupMultiplier(1.0, 3, 0.10, 3, 4.0), 1e-6);
		assertEquals(4.0, SoupRules.applyRockSoupMultiplier(3.8, 3, 0.10, 3, 4.0), 1e-6);
		assertEquals(5, SoupRules.applyCrystalSoupRegen(3, 3, 0.20, 3, false));
		assertEquals(10, SoupRules.applyCrystalSoupRegen(3, 3, 0.20, 3, true));
		assertTrue(SoupRules.tickDown(new SoupRules.SoupState(2, 20), 20).isEmpty());
	}
}
