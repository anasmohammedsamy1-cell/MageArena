package com.magearena.spell.rock;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class RockMathTest {
	@Test
	void pillarCountDurationAndShatterReductionFollowSpec() {
		MageArenaConfig.Rock cfg = new MageArenaConfig.Rock();
		assertEquals(1, RockMath.pillarCount(SpellLevel.I, cfg));
		assertEquals(2, RockMath.pillarCount(SpellLevel.II, cfg));
		assertEquals(3, RockMath.pillarCount(SpellLevel.III, cfg));
		assertEquals(500, RockMath.durationTicks(cfg));
		assertEquals(100, RockMath.shatterReductionTicks(cfg));
		assertEquals(1, RockMath.halfWidth(cfg.width));
	}

	@Test
	void multiPillarOffsetsSpreadPerpendicularToLook() {
		List<int[]> one = RockMath.pillarOffsets(1, 4.0, 0.0, 1.0);
		assertEquals(1, one.size());
		assertEquals(0, one.get(0)[0]);
		assertEquals(0, one.get(0)[1]);

		List<int[]> two = RockMath.pillarOffsets(2, 4.0, 0.0, 1.0);
		assertEquals(2, two.size());
		assertNotEquals(two.get(0)[0], two.get(1)[0]);

		List<int[]> three = RockMath.pillarOffsets(3, 4.0, 1.0, 0.0);
		assertEquals(3, three.size());
		assertEquals(0, three.get(1)[0]);
		assertEquals(0, three.get(1)[1]);
		assertEquals(-4, three.get(0)[1]);
		assertEquals(4, three.get(2)[1]);
	}

	@Test
	void estimatedBlockCountCoversStoneAndFourLadders() {
		assertEquals(3 * 3 * 6 + 4 * 6, RockMath.estimatedBlocksPerPillar(3, 6));
	}
}
