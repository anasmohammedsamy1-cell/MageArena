package com.magearena.items;

import com.magearena.config.ConfigValidator;
import com.magearena.config.MageArenaConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolRulesTest {
	@Test
	void defaultToolsStayStrictlyBelowDiamondTier() {
		MageArenaConfig cfg = new MageArenaConfig();
		assertTrue(ToolRules.isStrictlyBelowDiamond(cfg.items.tools.excaliburAttackDamage, cfg.items.tools.excaliburDurability));
		assertTrue(ToolRules.isStrictlyBelowDiamond(cfg.items.tools.walkingStickAttackDamage, cfg.items.tools.walkingStickDurability));
		assertTrue(ToolRules.isStrictlyBelowDiamond(cfg.items.tools.fungalStickAttackDamage, cfg.items.tools.fungalStickDurability));
		assertFalse(ToolRules.isStrictlyBelowDiamond(7.0, 1561));
	}

	@Test
	void clampsScaleAndInterceptGeometry() {
		assertEquals(ToolRules.MIN_SHRINK_SCALE, ToolRules.clampShrinkScale(0.01), 1e-6);
		assertEquals(ToolRules.MAX_SHRINK_SCALE, ToolRules.clampShrinkScale(2.5), 1e-6);
		assertEquals(0.5, ToolRules.clampShrinkScale(Double.NaN), 1e-6);
		assertTrue(ToolRules.withinRadius(0, 0, 0, 1, 1, 1, 2.0));
		assertFalse(ToolRules.withinRadius(0, 0, 0, 3, 0, 0, 2.0));
	}

	@Test
	void validatorClampsOutOfRangeS11ConfigFields() {
		MageArenaConfig cfg = new MageArenaConfig();
		cfg.items.soups.durationSeconds = 99999;
		cfg.items.soups.maxStacks = 9;
		cfg.items.fruits.costLevel2 = 0;
		cfg.items.tools.excaliburAttackDamage = 99.0;
		cfg.items.tools.excaliburDurability = 9999;
		cfg.items.tools.rayOfShrinkScale = 0.01;
		cfg.items.tools.frogBalloonUpwardVelocity = 5.0;
		var warnings = ConfigValidator.sanitize(cfg);
		assertFalse(warnings.isEmpty());
		assertEquals(900, cfg.items.soups.durationSeconds);
		assertEquals(3, cfg.items.soups.maxStacks);
		assertEquals(1, cfg.items.fruits.costLevel2);
		assertEquals(6.5, cfg.items.tools.excaliburAttackDamage, 1e-6);
		assertEquals(1500, cfg.items.tools.excaliburDurability);
		assertEquals(0.25, cfg.items.tools.rayOfShrinkScale, 1e-6);
		assertEquals(1.1, cfg.items.tools.frogBalloonUpwardVelocity, 1e-6);
	}
}
