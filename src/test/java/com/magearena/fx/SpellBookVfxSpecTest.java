package com.magearena.fx;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpellBookVfxSpecTest {
	@Test
	void allSixteenSpellsHaveDedicatedBookVfxSpecs() {
		assertEquals(SpellBookPalette.count(), SpellBookVfxSpec.count());
		for (String id : SpellBookPalette.allIds()) {
			SpellBookVfxSpec.Entry entry = SpellBookVfxSpec.forSpell(id);
			assertEquals(id, entry.spellId());
			assertNotNull(entry.pattern());
			assertNotNull(entry.primaryAccent());
			assertNotNull(entry.secondaryAccent());
			assertTrue(entry.baseChargeCount() >= 8);
			assertTrue(entry.baseReleaseCount() >= entry.baseChargeCount());
			assertTrue(entry.radius() > 0.1 && entry.radius() < 1.0);
		}
	}

	@Test
	void unknownSpellFallsBackToDefaultSpec() {
		SpellBookVfxSpec.Entry fallback = SpellBookVfxSpec.forSpell("unknown_spell");
		assertEquals("default", fallback.spellId());
		assertEquals(SpellBookVfxSpec.Pattern.TRIPLE_GLOW, fallback.pattern());
	}

	@Test
	void spiralAndArcOffsetsProduceBoundedValidGeometry() {
		List<double[]> spiral = SpellBookVfxSpec.spiralOffsets(0.4, 0.6, 2.0, 12, 0.0);
		assertEquals(12, spiral.size());
		for (double[] p : spiral) {
			double r = Math.sqrt(p[0] * p[0] + p[2] * p[2]);
			assertTrue(r <= 0.4 + 1e-6);
			assertTrue(Math.abs(p[1]) <= 0.3 + 1e-6);
		}

		List<double[]> arc = SpellBookVfxSpec.arcOffsets(0.35, 0.7, 10, 1.0);
		assertEquals(10, arc.size());
		assertEquals(-0.15, arc.get(0)[1], 1e-6);
		assertEquals(0.55, arc.get(9)[1], 1e-6);
	}
}
