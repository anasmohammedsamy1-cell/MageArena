package com.magearena.spell;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.divinelight.DivineLightMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DivineLightMathTest {
	@Test
	void radiusScalesUpWithLevel() {
		MageArenaConfig.DivineLight cfg = new MageArenaConfig.DivineLight();
		double r1 = DivineLightMath.radius(SpellLevel.I, cfg);
		double r2 = DivineLightMath.radius(SpellLevel.II, cfg);
		double r3 = DivineLightMath.radius(SpellLevel.III, cfg);
		assertEquals(4.0, r1, 1.0e-6);
		assertTrue(r2 > r1);
		assertTrue(r3 > r2);
	}

	@Test
	void undeadDamageUsesLevelMultiplierAndCap() {
		MageArenaConfig.DivineLight cfg = new MageArenaConfig.DivineLight();
		MageArenaConfig.Levels levels = new MageArenaConfig.Levels();
		assertEquals(12.0, DivineLightMath.healAmount(cfg), 1.0e-6);
		assertEquals(12.0, DivineLightMath.undeadDamage(cfg, SpellLevel.I, levels, 4.0), 1.0e-6);
		assertEquals(18.0, DivineLightMath.undeadDamage(cfg, SpellLevel.II, levels, 4.0), 1.0e-6);
		assertEquals(24.0, DivineLightMath.undeadDamage(cfg, SpellLevel.III, levels, 4.0), 1.0e-6);
	}

	@Test
	void blindDurationAndColumnMembership() {
		MageArenaConfig.DivineLight cfg = new MageArenaConfig.DivineLight();
		assertEquals(40, DivineLightMath.blindTicks(cfg));
		assertTrue(DivineLightMath.isInsideColumn(3.0, 2.0, 0.0, 4.0, 24.0));
		assertFalse(DivineLightMath.isInsideColumn(4.5, 0.0, 0.0, 4.0, 24.0));
		assertFalse(DivineLightMath.isInsideColumn(0.0, 0.0, 30.0, 4.0, 24.0));
	}
}
