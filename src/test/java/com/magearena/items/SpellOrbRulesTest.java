package com.magearena.items;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpellOrbRulesTest {
	@Test
	void partitionsAllSixteenSpellsDisjointly() {
		assertEquals(8, SpellOrbRules.BOOK_SPELLS.size());
		assertEquals(8, SpellOrbRules.PAGE_SPELLS.size());
		for (String pageSpell : SpellOrbRules.PAGE_SPELLS) {
			assertFalse(SpellOrbRules.isEligibleBookSpell(pageSpell));
			assertTrue(SpellOrbRules.isPageSpell(pageSpell));
		}
		for (String bookSpell : SpellOrbRules.BOOK_SPELLS) {
			assertTrue(SpellOrbRules.isEligibleBookSpell(bookSpell));
			assertFalse(SpellOrbRules.isPageSpell(bookSpell));
		}
	}

	@Test
	void validatesTeachRejectsUnknownPageAndDuplicate() {
		assertEquals(SpellOrbRules.UseOutcome.TEACH,
				SpellOrbRules.evaluateUse("freeze", Map.of()));
		assertEquals(SpellOrbRules.UseOutcome.ALREADY_KNOWN,
				SpellOrbRules.evaluateUse("freeze", Map.of("freeze", 1)));
		assertEquals(SpellOrbRules.UseOutcome.PAGE_SPELL_NOT_ALLOWED,
				SpellOrbRules.evaluateUse("thunderbolt", Map.of()));
		assertEquals(SpellOrbRules.UseOutcome.MISSING_OR_UNKNOWN,
				SpellOrbRules.evaluateUse("made_up_spell", Map.of()));
		assertEquals(SpellOrbRules.UseOutcome.MISSING_OR_UNKNOWN,
				SpellOrbRules.evaluateUse("", Map.of()));
		assertEquals(SpellOrbRules.UseOutcome.MISSING_OR_UNKNOWN,
				SpellOrbRules.evaluateUse(null, Map.of()));
	}
}
