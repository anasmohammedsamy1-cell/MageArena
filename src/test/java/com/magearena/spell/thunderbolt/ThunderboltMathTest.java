package com.magearena.spell.thunderbolt;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThunderboltMathTest {
	@Test
	void strikeCountScalesAcrossLevels() {
		MageArenaConfig.Thunderbolt cfg = new MageArenaConfig.Thunderbolt();
		assertEquals(1, ThunderboltMath.strikeCount(SpellLevel.I, cfg));
		assertEquals(2, ThunderboltMath.strikeCount(SpellLevel.II, cfg));
		assertEquals(3, ThunderboltMath.strikeCount(SpellLevel.III, cfg));
	}

	@Test
	void damageRespectsLevelMultiplierAndGlobalCap() {
		MageArenaConfig.Thunderbolt cfg = new MageArenaConfig.Thunderbolt();
		MageArenaConfig.Levels levels = new MageArenaConfig.Levels();
		assertEquals(20.0F, ThunderboltMath.damagePerStrike(cfg.baseDamage, SpellLevel.I, levels, 4.0), 0.01F);
		assertEquals(30.0F, ThunderboltMath.damagePerStrike(cfg.baseDamage, SpellLevel.II, levels, 4.0), 0.01F);
		assertEquals(40.0F, ThunderboltMath.damagePerStrike(cfg.baseDamage, SpellLevel.III, levels, 4.0), 0.01F);

		levels.damageLevel3 = 12.0;
		assertEquals(80.0F, ThunderboltMath.damagePerStrike(cfg.baseDamage, SpellLevel.III, levels, 4.0), 0.01F);
	}

	@Test
	void strikeOffsetsStartAtCenterAndSpreadSymmetrically() {
		List<double[]> single = ThunderboltMath.strikeOffsets(1, 2.5);
		assertEquals(1, single.size());
		assertEquals(0.0, single.get(0)[0], 1e-6);
		assertEquals(0.0, single.get(0)[1], 1e-6);

		List<double[]> triple = ThunderboltMath.strikeOffsets(3, 2.4);
		assertEquals(3, triple.size());
		assertEquals(0.0, triple.get(0)[0], 1e-6);
		assertEquals(0.0, triple.get(0)[1], 1e-6);
		assertEquals(2.4, Math.hypot(triple.get(1)[0], triple.get(1)[1]), 1e-4);
		assertEquals(2.4, Math.hypot(triple.get(2)[0], triple.get(2)[1]), 1e-4);
	}

	@Test
	void targetRangeIncreasesWithLevelAndClampsSafely() {
		MageArenaConfig.Thunderbolt cfg = new MageArenaConfig.Thunderbolt();
		MageArenaConfig.Levels levels = new MageArenaConfig.Levels();
		assertTrue(ThunderboltMath.targetRange(SpellLevel.II, cfg, levels)
				> ThunderboltMath.targetRange(SpellLevel.I, cfg, levels));
		assertTrue(ThunderboltMath.targetRange(SpellLevel.III, cfg, levels)
				> ThunderboltMath.targetRange(SpellLevel.II, cfg, levels));
		cfg.targetRange = 200.0;
		assertEquals(96.0, ThunderboltMath.targetRange(SpellLevel.III, cfg, levels), 1e-6);
	}

	@Test
	void fireOffsetsCoverCenterAndRespectRadiusAndCap() {
		assertTrue(ThunderboltMath.fireOffsets(2.5, 0).isEmpty());
		List<int[]> small = ThunderboltMath.fireOffsets(0.0, 5);
		assertEquals(1, small.size());
		assertEquals(0, small.get(0)[0]);
		assertEquals(0, small.get(0)[1]);

		List<int[]> ring = ThunderboltMath.fireOffsets(2.5, 12);
		assertEquals(12, ring.size());
		assertEquals(0, ring.get(0)[0]);
		assertEquals(0, ring.get(0)[1]);
		for (int[] off : ring) {
			assertTrue(Math.hypot(off[0], off[1]) <= 2.5 + 1e-6);
		}
	}
}
