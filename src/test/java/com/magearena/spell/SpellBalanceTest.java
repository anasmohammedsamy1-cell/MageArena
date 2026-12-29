package com.magearena.spell;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.doom.DoomMath;
import com.magearena.spell.thunderbolt.ThunderboltMath;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpellBalanceTest {
	private static final List<String> ALL_SPELLS = List.of(
			"magic_missile", "fire_ball", "freeze", "worm_hole",
			"sticky_tongue", "dragons_breath", "pixie_dust", "polymorph",
			"thunderbolt", "dark_blast", "wisp", "rock",
			"divine_light", "blink", "doom", "bubble"
	);

	@Test
	void allSixteenSpellsRespectHardCapsAcrossAllLevels() {
		MageArenaConfig cfg = new MageArenaConfig();
		for (String id : ALL_SPELLS) {
			double baseCd = SpellBalance.baseCooldownSeconds(id, cfg);
			for (SpellLevel lv : SpellLevel.values()) {
				SpellBalance.EffectiveStats s = SpellBalance.effectiveStats(id, lv, cfg);
				assertTrue(s.manaCost() >= 0 && s.manaCost() <= SpellBalance.HARD_MANA_CAP,
						id + " " + lv + " mana out of hard cap: " + s.manaCost());
				assertTrue(s.damageMultiplier() >= 1.0 && s.damageMultiplier() <= SpellBalance.HARD_DAMAGE_MULT_CAP,
						id + " " + lv + " dmg mult out of cap: " + s.damageMultiplier());
				long minTicks = Math.round(baseCd * SpellBalance.HARD_COOLDOWN_FLOOR * 20.0);
				assertTrue(s.cooldownTicks() >= minTicks,
						id + " " + lv + " cooldown below 50% floor: " + s.cooldownTicks() + " < " + minTicks);
			}
		}
	}

	@Test
	void fireBallLevelThreeManaOverrideAndUnchangedCorePackage() {
		MageArenaConfig cfg = new MageArenaConfig();
		assertEquals(20, SpellBalance.manaCost("fire_ball", cfg.spells.fireBall.manaCost, SpellLevel.I, cfg));
		assertEquals(25, SpellBalance.manaCost("fire_ball", cfg.spells.fireBall.manaCost, SpellLevel.II, cfg));
		assertEquals(26, SpellBalance.manaCost("fire_ball", cfg.spells.fireBall.manaCost, SpellLevel.III, cfg));
		// Global Level III mana multiplier remains untouched at 1.5.
		assertEquals(1.5, cfg.spells.levels.manaLevel3, 1e-9);
		// Cooldowns, direct damage, crater, and explosion caps remain untouched.
		assertEquals(100L, SpellBalance.cooldownTicks("fire_ball", cfg.spells.fireBall.cooldownSeconds, SpellLevel.I, cfg));
		assertEquals(100L, SpellBalance.cooldownTicks("fire_ball", cfg.spells.fireBall.cooldownSeconds, SpellLevel.II, cfg));
		assertEquals(80L, SpellBalance.cooldownTicks("fire_ball", cfg.spells.fireBall.cooldownSeconds, SpellLevel.III, cfg));
		assertEquals(16.0, cfg.spells.fireBall.directDamage, 1e-9);
		assertEquals(3.2, cfg.spells.fireBall.level3CraterRadius, 1e-9);
		assertEquals(16, cfg.combat.explosionPowerCap);
	}

	@Test
	void fireBallLevelThreeCoreScaleIsIsolatedFromLevelOneTwoAndRings() {
		MageArenaConfig cfg = new MageArenaConfig();
		assertEquals(0.82, cfg.fx.fireballLevel3CoreScale, 1e-9);
		assertEquals(0.80F, SpellBalance.fireBallCoreScale(1, cfg.fx.fireballLevel3CoreScale), 1e-5F);
		assertEquals(1.20F, SpellBalance.fireBallCoreScale(2, cfg.fx.fireballLevel3CoreScale), 1e-5F);
		assertEquals(2.15F * 0.82F, SpellBalance.fireBallCoreScale(3, cfg.fx.fireballLevel3CoreScale), 1e-5F);
		// Ring scale stays completely untouched at 2.75 * globalScaleMul.
		assertEquals(2.75F, SpellBalance.fireBallRingScale(1.0F), 1e-5F);
	}

	@Test
	void doomReducedCooldownAndApexScalingRespectHardCap() {
		MageArenaConfig cfg = new MageArenaConfig();
		assertEquals(50.0, cfg.spells.doom.cooldownSeconds, 1e-9);
		assertEquals(1000L, SpellBalance.cooldownTicks("doom", cfg.spells.doom.cooldownSeconds, SpellLevel.I, cfg));
		assertEquals(1000L, SpellBalance.cooldownTicks("doom", cfg.spells.doom.cooldownSeconds, SpellLevel.II, cfg));
		assertEquals(800L, SpellBalance.cooldownTicks("doom", cfg.spells.doom.cooldownSeconds, SpellLevel.III, cfg));
		assertEquals(90, SpellBalance.manaCost("doom", cfg.spells.doom.manaCost, SpellLevel.I, cfg));
		assertEquals(100, SpellBalance.manaCost("doom", cfg.spells.doom.manaCost, SpellLevel.II, cfg));
		assertEquals(115, SpellBalance.manaCost("doom", cfg.spells.doom.manaCost, SpellLevel.III, cfg));
		assertEquals(35.0, DoomMath.damagePerPulse(cfg.spells.doom, SpellLevel.I, cfg.spells.levels, 4.0) * 25.0, 1e-5);
		assertEquals(52.5, DoomMath.damagePerPulse(cfg.spells.doom, SpellLevel.II, cfg.spells.levels, 4.0) * 25.0, 1e-5);
		assertEquals(70.0, DoomMath.damagePerPulse(cfg.spells.doom, SpellLevel.III, cfg.spells.levels, 4.0) * 25.0, 1e-5);
		// Attempting to lower global CD mult below 0.5 still enforces 500-tick floor.
		cfg.spells.levels.cooldownLevel3 = 0.1;
		assertEquals(500L, SpellBalance.cooldownTicks("doom", cfg.spells.doom.cooldownSeconds, SpellLevel.III, cfg));
	}

	@Test
	void magicMissileAndThunderboltOverridesPreventExtremeDoubleScaling() {
		MageArenaConfig cfg = new MageArenaConfig();
		double mmL1 = cfg.spells.magicMissile.missilesLevel1 * cfg.spells.magicMissile.missileDamage
				* SpellBalance.damageMultiplier("magic_missile", SpellLevel.I, cfg);
		double mmL2 = cfg.spells.magicMissile.missilesLevel2 * cfg.spells.magicMissile.missileDamage
				* SpellBalance.damageMultiplier("magic_missile", SpellLevel.II, cfg);
		double mmL3 = cfg.spells.magicMissile.missilesLevel3 * cfg.spells.magicMissile.missileDamage
				* SpellBalance.damageMultiplier("magic_missile", SpellLevel.III, cfg);
		assertEquals(6.0, mmL1, 1e-6);
		assertEquals(11.5, mmL2, 1e-6);
		assertEquals(17.5, mmL3, 1e-6);
		// At L3, auto-aim Magic Missile stays below Fire Ball L3 in dmg/mana (17.5/23 < 32/26).
		assertTrue((mmL3 / 23.0) < (32.0 / 26.0));

		assertEquals(20.0F, ThunderboltMath.damagePerStrike(cfg.spells.thunderbolt, SpellLevel.I, cfg.spells.levels, 4.0), 1e-4F);
		assertEquals(23.0F, ThunderboltMath.damagePerStrike(cfg.spells.thunderbolt, SpellLevel.II, cfg.spells.levels, 4.0), 1e-4F);
		assertEquals(25.0F, ThunderboltMath.damagePerStrike(cfg.spells.thunderbolt, SpellLevel.III, cfg.spells.levels, 4.0), 1e-4F);
	}

	@Test
	void darkBlastDivineLightFreezeAndFallbackBehavior() {
		MageArenaConfig cfg = new MageArenaConfig();
		assertEquals(80, SpellBalance.manaCost("dark_blast", cfg.spells.darkBlast.manaCost, SpellLevel.I, cfg));
		assertEquals(95, SpellBalance.manaCost("dark_blast", cfg.spells.darkBlast.manaCost, SpellLevel.II, cfg));
		assertEquals(105, SpellBalance.manaCost("dark_blast", cfg.spells.darkBlast.manaCost, SpellLevel.III, cfg));
		assertEquals(50, SpellBalance.manaCost("divine_light", cfg.spells.divineLight.manaCost, SpellLevel.I, cfg));
		assertEquals(60, SpellBalance.manaCost("divine_light", cfg.spells.divineLight.manaCost, SpellLevel.II, cfg));
		assertEquals(70, SpellBalance.manaCost("divine_light", cfg.spells.divineLight.manaCost, SpellLevel.III, cfg));
		assertEquals(5.0, cfg.spells.freeze.baseDamage, 1e-9);

		// Setting override to -1 cleanly falls back to global multiplier (20 * 1.5 = 30).
		cfg.spells.fireBall.manaCostLevel3 = -1;
		assertEquals(30, SpellBalance.manaCost("fire_ball", cfg.spells.fireBall.manaCost, SpellLevel.III, cfg));
	}
}
