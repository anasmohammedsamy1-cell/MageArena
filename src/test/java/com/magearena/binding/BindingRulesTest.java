package com.magearena.binding;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BindingRulesTest {
	@Test
	void costTableMatchesAuthoritativeSpec() {
		BindingCost unlock = BindingRules.costForUpgrade(0, 3, 2, 8, 4, 24, 1);
		assertEquals(new BindingCost(3, 0, 0), unlock);

		BindingCost tier2 = BindingRules.costForUpgrade(1, 3, 2, 8, 4, 24, 1);
		assertEquals(new BindingCost(2, 8, 0), tier2);

		BindingCost tier3 = BindingRules.costForUpgrade(2, 3, 2, 8, 4, 24, 1);
		assertEquals(new BindingCost(4, 24, 1), tier3);

		assertNull(BindingRules.costForUpgrade(3, 3, 2, 8, 4, 24, 1));
		assertEquals(-1, BindingRules.nextLevel(3));
	}

	@Test
	void validateCoversRejectionsAndUnavailableS11Resources() {
		BindingCost unlock = new BindingCost(3, 0, 0);
		BindingCost tier2 = new BindingCost(2, 8, 0);
		BindingCost tier3 = new BindingCost(4, 24, 1);

		assertEquals(BindingResult.INVALID_SPELL,
				BindingRules.validate(false, true, true, 0, unlock, 5, false, 0, false, 0));
		assertEquals(BindingResult.NOT_A_PAGE_SPELL,
				BindingRules.validate(true, false, true, 0, unlock, 5, false, 0, false, 0));
		assertEquals(BindingResult.WRONG_PAGE_TYPE,
				BindingRules.validate(true, true, false, 0, unlock, 5, false, 0, false, 0));
		assertEquals(BindingResult.ALREADY_MAX_LEVEL,
				BindingRules.validate(true, true, true, 3, null, 10, true, 100, true, 10));
		assertEquals(BindingResult.INSUFFICIENT_PAGES,
				BindingRules.validate(true, true, true, 0, unlock, 2, false, 0, false, 0));

		// Unlock succeeds even when S11 Mana Dust / Arcane Core do not exist yet.
		assertEquals(BindingResult.SUCCESS,
				BindingRules.validate(true, true, true, 0, unlock, 3, false, 0, false, 0));

		// Upgrades never silently become free when S11 items are unregistered.
		assertEquals(BindingResult.RESOURCES_UNAVAILABLE,
				BindingRules.validate(true, true, true, 1, tier2, 2, false, 0, false, 0));
		assertEquals(BindingResult.INSUFFICIENT_MANA_DUST,
				BindingRules.validate(true, true, true, 1, tier2, 2, true, 7, false, 0));
		assertEquals(BindingResult.SUCCESS,
				BindingRules.validate(true, true, true, 1, tier2, 2, true, 8, false, 0));

		assertEquals(BindingResult.RESOURCES_UNAVAILABLE,
				BindingRules.validate(true, true, true, 2, tier3, 4, true, 24, false, 0));
		assertEquals(BindingResult.INSUFFICIENT_ARCANE_CORE,
				BindingRules.validate(true, true, true, 2, tier3, 4, true, 24, true, 0));
		assertEquals(BindingResult.SUCCESS,
				BindingRules.validate(true, true, true, 2, tier3, 4, true, 24, true, 1));
	}
}
