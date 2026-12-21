package com.magearena.items;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpellBookRulesTest {
	@Test
	void holdingTheBookForbidsBlockBreak() {
		assertTrue(SpellBookRules.forbidsBlockBreak(true));
	}

	@Test
	void notHoldingTheBookAllowsBlockBreak() {
		assertFalse(SpellBookRules.forbidsBlockBreak(false));
	}
}
