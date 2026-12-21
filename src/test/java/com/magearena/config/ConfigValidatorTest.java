package com.magearena.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ConfigValidatorTest {
	@Test
	void defaultsMatchSpec() {
		MageArenaConfig c = new MageArenaConfig();
		assertTrue(!c.accessibility.reduceMotion, "reduceMotion must default to false");
		assertTrue(c.spells.magicMissile.targetRange == 24.0, "magic missile auto-target range must default to 24 blocks");
		assertEquals(200, c.mana.cap, "mana cap must be 200 (spec 13)");
		assertEquals(300, c.fx.particleBudgetLevel1, "particle budget level I must be 300 (spec 01)");
		assertEquals(600, c.fx.particleBudgetLevel3, "particle budget level III must be 600 (spec 01)");
		assertEquals(1000, c.chat.throttleMillis, "chat throttle must be 1 message/second (spec 03)");
		assertEquals(5, c.voice.holeWindowSeconds, "hole window must be 5 s (spec 03)");
		assertEquals(17, c.voice.spells.size(), "16 spells plus the \"hole\" phrase (worm_hole_exit, a phrase not a spell) expected");
		assertTrue(c.voice.spells.get("wisp").threshold > c.voice.spells.get("fire_ball").threshold,
				"short words must have stricter thresholds (spec 03)");
		assertTrue(ConfigValidator.sanitize(new MageArenaConfig()).isEmpty(), "defaults must pass validation");
	}

	@Test
	void hardCapsAreEnforced() {
		MageArenaConfig c = new MageArenaConfig();
		c.mana.cap = 9999;
		c.combat.damageMultiplierCap = 9.0;
		c.combat.explosionPowerCap = 99;
		c.combat.cooldownMultiplierFloor = 0.01;
		c.fx.particleBudgetLevel1 = 900;
		c.fx.particleBudgetLevel3 = 100;
		List<String> warnings = ConfigValidator.sanitize(c);
		assertEquals(200, c.mana.cap, "mana cap not clamped to 200");
		assertEquals(4.0, c.combat.damageMultiplierCap, "damage cap not clamped to x4");
		assertEquals(16, c.combat.explosionPowerCap, "explosion cap not clamped to 16");
		assertEquals(0.5, c.combat.cooldownMultiplierFloor, "cooldown floor not clamped to x0.5");
		assertTrue(c.fx.particleBudgetLevel3 >= c.fx.particleBudgetLevel1, "level III budget below level I");
		assertTrue(warnings.size() >= 5, "expected warnings for every clamped value, got " + warnings.size());
	}
}
