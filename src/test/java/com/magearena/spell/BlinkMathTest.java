package com.magearena.spell;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.blink.BlinkMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlinkMathTest {
	@Test
	void distanceAndHopsFollowLevelRules() {
		MageArenaConfig.Blink cfg = new MageArenaConfig.Blink();
		assertEquals(12.0, BlinkMath.hopDistance(SpellLevel.I, cfg), 1.0e-6);
		assertTrue(BlinkMath.hopDistance(SpellLevel.II, cfg) > BlinkMath.hopDistance(SpellLevel.I, cfg));
		assertTrue(BlinkMath.hopDistance(SpellLevel.III, cfg) > BlinkMath.hopDistance(SpellLevel.I, cfg));
		assertEquals(1, BlinkMath.hopCount(SpellLevel.I, cfg));
		assertEquals(1, BlinkMath.hopCount(SpellLevel.II, cfg));
		assertEquals(2, BlinkMath.hopCount(SpellLevel.III, cfg));
	}

	@Test
	void worldBoundsAndAntiExploitThrottle() {
		assertTrue(BlinkMath.isWithinWorldBounds(0.0, -64, 320));
		assertFalse(BlinkMath.isWithinWorldBounds(-64.0, -64, 320));
		assertFalse(BlinkMath.isWithinWorldBounds(319.0, -64, 320));
		assertTrue(BlinkMath.passesAntiExploit(-1, 10, 2));
		assertFalse(BlinkMath.passesAntiExploit(10, 11, 2));
		assertTrue(BlinkMath.passesAntiExploit(10, 12, 2));
	}
}
