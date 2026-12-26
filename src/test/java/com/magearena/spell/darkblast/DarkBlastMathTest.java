package com.magearena.spell.darkblast;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DarkBlastMathTest {
	@Test
	void beamRadiusThickensAcrossLevels() {
		MageArenaConfig.DarkBlast cfg = new MageArenaConfig.DarkBlast();
		assertTrue(DarkBlastMath.beamRadius(SpellLevel.II, cfg) > DarkBlastMath.beamRadius(SpellLevel.I, cfg));
		assertTrue(DarkBlastMath.beamRadius(SpellLevel.III, cfg) > DarkBlastMath.beamRadius(SpellLevel.II, cfg));
	}

	@Test
	void beamDamageRespectsMultiplierAndGlobalCap() {
		MageArenaConfig.DarkBlast cfg = new MageArenaConfig.DarkBlast();
		MageArenaConfig.Levels levels = new MageArenaConfig.Levels();
		assertEquals(30.0F, DarkBlastMath.beamDamage(cfg.baseDamage, SpellLevel.I, levels, 4.0), 0.01F);
		assertEquals(45.0F, DarkBlastMath.beamDamage(cfg.baseDamage, SpellLevel.II, levels, 4.0), 0.01F);
		assertEquals(60.0F, DarkBlastMath.beamDamage(cfg.baseDamage, SpellLevel.III, levels, 4.0), 0.01F);

		levels.damageLevel3 = 9.0;
		assertEquals(120.0F, DarkBlastMath.beamDamage(cfg.baseDamage, SpellLevel.III, levels, 4.0), 0.01F);
	}

	@Test
	void hardnessFilterBlocksObsidianAndUnbreakableBlocks() {
		assertTrue(DarkBlastMath.isPierceableHardness(0.0F, 10.0));
		assertTrue(DarkBlastMath.isPierceableHardness(1.5F, 10.0));
		assertTrue(DarkBlastMath.isPierceableHardness(10.0F, 10.0));
		assertFalse(DarkBlastMath.isPierceableHardness(50.0F, 10.0)); // obsidian
		assertFalse(DarkBlastMath.isPierceableHardness(-1.0F, 10.0)); // bedrock / unbreakable
		assertFalse(DarkBlastMath.isPierceableHardness(Float.NaN, 10.0));
	}

	@Test
	void casterKnockbackOpposesAimDirectionAndClampsLift() {
		double[] kb = DarkBlastMath.casterKnockback(1.0, 0.0, 0.0, 1.2, 0.35);
		assertEquals(-1.2, kb[0], 1e-6);
		assertEquals(0.35, kb[1], 1e-6);
		assertEquals(0.0, kb[2], 1e-6);

		double[] vertical = DarkBlastMath.casterKnockback(0.0, 1.0, 0.0, 1.2, 5.0);
		assertEquals(0.0, vertical[0], 1e-6);
		assertEquals(1.5, vertical[1], 1e-6);
		assertEquals(0.0, vertical[2], 1e-6);
	}

	@Test
	void effectiveBlockCapUsesMinimumAndPointToSegmentWorks() {
		assertEquals(32, DarkBlastMath.effectiveBlockCap(64, 32));
		assertEquals(16, DarkBlastMath.effectiveBlockCap(16, 128));
		assertEquals(0, DarkBlastMath.effectiveBlockCap(-5, 10));

		assertEquals(0.0, DarkBlastMath.pointToSegmentDistance(5.0, 0.0, 0.0, 0.0, 0.0, 0.0, 10.0, 0.0, 0.0), 1e-6);
		assertEquals(2.0, DarkBlastMath.pointToSegmentDistance(5.0, 2.0, 0.0, 0.0, 0.0, 0.0, 10.0, 0.0, 0.0), 1e-6);
		assertEquals(3.0, DarkBlastMath.pointToSegmentDistance(13.0, 0.0, 0.0, 0.0, 0.0, 0.0, 10.0, 0.0, 0.0), 1e-6);
	}
}
