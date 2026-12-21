package com.magearena.spell;

import com.magearena.config.MageArenaConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class LevelAndCooldownTest {
	private final MageArenaConfig.Levels defaults = new MageArenaConfig.Levels();

	@Test
	void levelNumbersMapBothWays() {
		assertSame(SpellLevel.I, SpellLevel.ofNumber(1));
		assertSame(SpellLevel.II, SpellLevel.ofNumber(2));
		assertSame(SpellLevel.III, SpellLevel.ofNumber(3));
		assertNull(SpellLevel.ofNumber(0));
		assertNull(SpellLevel.ofNumber(4));
	}

	@Test
	void levelOneIsAlwaysUnitMultiplier() {
		assertEquals(LevelMultipliers.LEVEL_I, LevelMultipliers.forLevel(SpellLevel.I, defaults));
	}

	@Test
	void specTableMultipliersForLevelsTwoAndThree() {
		LevelMultipliers two = LevelMultipliers.forLevel(SpellLevel.II, defaults);
		assertEquals(1.5, two.damage(), 1e-9);
		assertEquals(1.35, two.area(), 1e-9);
		assertEquals(1.25, two.mana(), 1e-9);
		assertEquals(1.0, two.cooldown(), 1e-9);

		LevelMultipliers three = LevelMultipliers.forLevel(SpellLevel.III, defaults);
		assertEquals(2.0, three.damage(), 1e-9);
		assertEquals(1.75, three.area(), 1e-9);
		assertEquals(1.5, three.mana(), 1e-9);
		assertEquals(0.8, three.cooldown(), 1e-9);
	}

	@Test
	void damageMultiplierIsCappedAtFour() {
		assertEquals(4.0, LevelMultipliers.cappedDamage(5.0, 4.0), 1e-9);
		assertEquals(2.0, LevelMultipliers.cappedDamage(2.0, 4.0), 1e-9);
	}

	@Test
	void cooldownMultiplierHasFloorOfHalf() {
		assertEquals(0.5, LevelMultipliers.flooredCooldown(0.3, 0.5), 1e-9);
		assertEquals(0.8, LevelMultipliers.flooredCooldown(0.8, 0.5), 1e-9);
	}

	@Test
	void magicMissileCooldownsInTicks() {
		// Spec 05: Magic Missile cooldown 6 s. Level III x0.8 = 4.8 s = 96 ticks.
		assertEquals(120, CooldownMath.cooldownTicks(6.0, 1.0, 0.5));
		assertEquals(96, CooldownMath.cooldownTicks(6.0, 0.8, 0.5));
		// A multiplier below the floor is raised to the floor: 6 s x 0.5 = 3 s = 60 ticks.
		assertEquals(60, CooldownMath.cooldownTicks(6.0, 0.2, 0.5));
	}

	@Test
	void secondsAreShownWithOneDecimal() {
		assertEquals("3.2", CooldownMath.secondsOneDecimal(64));
		assertEquals("0.0", CooldownMath.secondsOneDecimal(0));
	}
}
