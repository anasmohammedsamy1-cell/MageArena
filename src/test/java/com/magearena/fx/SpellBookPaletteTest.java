package com.magearena.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SpellBookPaletteTest {
	@Test
	void allSixteenSpellsHaveUniquePageIndices() {
		assertEquals(16, SpellBookPalette.count());
		String[] ids = {
				"fire_ball", "freeze", "worm_hole", "magic_missile",
				"pixie_dust", "polymorph", "sticky_tongue", "dragons_breath",
				"thunderbolt", "dark_blast", "wisp", "rock",
				"divine_light", "blink", "doom", "bubble"
		};
		for (int i = 0; i < ids.length; i++) {
			SpellBookPalette.Entry e = SpellBookPalette.forSpell(ids[i]);
			assertEquals(ids[i], e.spellId());
			assertEquals(i, e.pageIndex());
			assertTrue(e.primaryR() >= 0.0F && e.primaryR() <= 1.0F);
		}
	}

	@Test
	void unknownSpellFallsBackToDefaultPurple() {
		SpellBookPalette.Entry fallback = SpellBookPalette.forSpell("no_such_spell");
		assertEquals("default", fallback.spellId());
		assertNotEquals(0, fallback.primaryRgb());
	}
}
