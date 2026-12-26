package com.magearena.spell;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.bubble.BubbleMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BubbleMathTest {
	@Test
	void durationAndPoolScaleWithLevel() {
		MageArenaConfig.Bubble cfg = new MageArenaConfig.Bubble();
		assertEquals(160, BubbleMath.durationTicks(SpellLevel.I, cfg));
		assertTrue(BubbleMath.durationTicks(SpellLevel.III, cfg) > BubbleMath.durationTicks(SpellLevel.I, cfg));
		assertTrue(BubbleMath.absorbPool(SpellLevel.II, cfg) > BubbleMath.absorbPool(SpellLevel.I, cfg));
		assertTrue(BubbleMath.absorbPool(SpellLevel.III, cfg) > BubbleMath.absorbPool(SpellLevel.II, cfg));
	}

	@Test
	void reflectionGuardsPreventLoopsAndLowerLevelReflection() {
		assertFalse(BubbleMath.canReflectProjectile(SpellLevel.I, 0, 2, -1, 10, 10));
		assertFalse(BubbleMath.canReflectProjectile(SpellLevel.II, 0, 2, -1, 10, 10));
		assertTrue(BubbleMath.canReflectProjectile(SpellLevel.III, 0, 2, -1, 10, 10));
		assertFalse(BubbleMath.canReflectProjectile(SpellLevel.III, 0, 2, 5, 10, 10));
		assertTrue(BubbleMath.canReflectProjectile(SpellLevel.III, 1, 2, 5, 15, 10));
		assertFalse(BubbleMath.canReflectProjectile(SpellLevel.III, 2, 2, 5, 50, 10));
	}

	@Test
	void velocityInversionAndApproachCheck() {
		double[] out = BubbleMath.reflectVelocity(1.0, -0.2, 0.5, 1.1);
		assertEquals(-1.1, out[0], 1.0e-6);
		assertEquals(0.22, out[1], 1.0e-6);
		assertEquals(-0.55, out[2], 1.0e-6);
		assertTrue(BubbleMath.isMovingToward(0, 0, 0, 1, 0, 0, 3, 0, 0));
		assertFalse(BubbleMath.isMovingToward(0, 0, 0, -1, 0, 0, 3, 0, 0));
	}
}
