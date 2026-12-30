package com.magearena.armor;

import com.magearena.armor.ArcaneArmorRules.ArcaneCoreCost;
import com.magearena.armor.ArcaneArmorRules.BaseArmorTier;
import com.magearena.armor.ArcaneArmorRules.TierSpec;
import com.magearena.armor.ArcaneArmorRules.UpgradeResult;
import com.magearena.spell.ManaMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArcaneArmorRulesTest {
	@Test
	void specTableMatchesSpec08Exactly() {
		assertEquals(new TierSpec(1, 0, 8, 1, 0, 0, BaseArmorTier.LEATHER), ArcaneArmorRules.specForTier(1));
		assertEquals(new TierSpec(2, 1, 16, 2, 0, 0, BaseArmorTier.IRON), ArcaneArmorRules.specForTier(2));
		assertEquals(new TierSpec(3, 2, 24, 4, 0, 0, BaseArmorTier.DIAMOND), ArcaneArmorRules.specForTier(3));
		assertEquals(new TierSpec(4, 4, 32, 6, 1, 0, BaseArmorTier.DIAMOND), ArcaneArmorRules.specForTier(4));
		assertEquals(new TierSpec(5, 5, 48, 10, 1, 1, BaseArmorTier.NETHERITE), ArcaneArmorRules.specForTier(5));
		assertThrows(IllegalArgumentException.class, () -> ArcaneArmorRules.specForTier(0));
		assertThrows(IllegalArgumentException.class, () -> ArcaneArmorRules.specForTier(6));
	}

	@Test
	void classifiesAllVanillaBaseArmorTiers() {
		assertEquals(BaseArmorTier.LEATHER, ArcaneArmorRules.classifyArmorItemPath("leather_helmet"));
		assertEquals(BaseArmorTier.LEATHER, ArcaneArmorRules.classifyArmorItemPath("chainmail_chestplate"));
		assertEquals(BaseArmorTier.LEATHER, ArcaneArmorRules.classifyArmorItemPath("golden_leggings"));
		assertEquals(BaseArmorTier.LEATHER, ArcaneArmorRules.classifyArmorItemPath("copper_boots"));
		assertEquals(BaseArmorTier.LEATHER, ArcaneArmorRules.classifyArmorItemPath("turtle_helmet"));
		assertEquals(BaseArmorTier.IRON, ArcaneArmorRules.classifyArmorItemPath("iron_boots"));
		assertEquals(BaseArmorTier.DIAMOND, ArcaneArmorRules.classifyArmorItemPath("diamond_chestplate"));
		assertEquals(BaseArmorTier.NETHERITE, ArcaneArmorRules.classifyArmorItemPath("netherite_leggings"));
		assertEquals(BaseArmorTier.NONE, ArcaneArmorRules.classifyArmorItemPath("diamond_sword"));
		assertEquals(BaseArmorTier.NONE, ArcaneArmorRules.classifyArmorItemPath("elytra"));
		assertEquals(BaseArmorTier.NONE, ArcaneArmorRules.classifyArmorItemPath(""));
	}

	@Test
	void enforcesFlagBaseArmorAndMaterialGates() {
		assertEquals(UpgradeResult.INVALID_ITEM,
				ArcaneArmorRules.validateUpgrade(BaseArmorTier.NONE, 0, 5, 99, 99, 99, 99));
		assertEquals(UpgradeResult.ALREADY_MAX_TIER,
				ArcaneArmorRules.validateUpgrade(BaseArmorTier.NETHERITE, 5, 5, 99, 99, 99, 99));
		assertEquals(UpgradeResult.FLAG_LOCKED,
				ArcaneArmorRules.validateUpgrade(BaseArmorTier.IRON, 1, 0, 16, 2, 0, 0));
		assertEquals(UpgradeResult.BASE_ARMOR_TOO_LOW,
				ArcaneArmorRules.validateUpgrade(BaseArmorTier.LEATHER, 1, 1, 16, 2, 0, 0));
		assertEquals(UpgradeResult.BASE_ARMOR_TOO_LOW,
				ArcaneArmorRules.validateUpgrade(BaseArmorTier.IRON, 2, 2, 24, 4, 0, 0));
		assertEquals(UpgradeResult.BASE_ARMOR_TOO_LOW,
				ArcaneArmorRules.validateUpgrade(BaseArmorTier.DIAMOND, 4, 5, 48, 10, 1, 1));
		assertEquals(UpgradeResult.INSUFFICIENT_MANA_DUST,
				ArcaneArmorRules.validateUpgrade(BaseArmorTier.LEATHER, 0, 0, 7, 1, 0, 0));
		assertEquals(UpgradeResult.INSUFFICIENT_MAGIC_ORE,
				ArcaneArmorRules.validateUpgrade(BaseArmorTier.LEATHER, 0, 0, 8, 0, 0, 0));
		assertEquals(UpgradeResult.INSUFFICIENT_ARCANE_CORE,
				ArcaneArmorRules.validateUpgrade(BaseArmorTier.DIAMOND, 3, 4, 32, 6, 0, 0));
		assertEquals(UpgradeResult.INSUFFICIENT_NETHERITE_SCRAP,
				ArcaneArmorRules.validateUpgrade(BaseArmorTier.NETHERITE, 4, 5, 48, 10, 1, 0));
		assertEquals(UpgradeResult.SUCCESS,
				ArcaneArmorRules.validateUpgrade(BaseArmorTier.NETHERITE, 4, 5, 48, 10, 1, 1));
	}

	@Test
	void arcaneCoreStationCraftingChecksExactCost() {
		ArcaneCoreCost cost = new ArcaneCoreCost(4, 8, 1);
		assertTrue(ArcaneArmorRules.canCraftArcaneCore(cost, 4, 8, 1));
		assertFalse(ArcaneArmorRules.canCraftArcaneCore(cost, 3, 8, 1));
		assertFalse(ArcaneArmorRules.canCraftArcaneCore(cost, 4, 7, 1));
		assertFalse(ArcaneArmorRules.canCraftArcaneCore(cost, 4, 8, 0));
	}

	@Test
	void arcaneRankBonusesAuraStepsAndGlobalCaps() {
		assertEquals(0, ArcaneArmorRules.arcaneRank(0, 0, 0, 0));
		assertEquals(20, ArcaneArmorRules.arcaneRank(5, 5, 5, 5));
		assertEquals(20, ArcaneArmorRules.arcaneRank(9, 9, 9, 9));

		assertEquals(0, ArcaneArmorRules.manaBonus(0, 5, 100));
		assertEquals(50, ArcaneArmorRules.manaBonus(10, 5, 100));
		assertEquals(100, ArcaneArmorRules.manaBonus(20, 5, 100));
		assertEquals(200, ManaMath.maxMana(100, ArcaneArmorRules.manaBonus(20, 5, 100), 200));

		assertEquals(0.60, ArcaneArmorRules.damageBonusFraction(20, 0.03, 0.60), 1e-9);
		assertEquals(0.40, ArcaneArmorRules.areaBonusFraction(20, 0.02, 0.40), 1e-9);
		assertEquals(1.60, ArcaneArmorRules.applyDamageMultiplier(1.0, 20, 0.03, 0.60, 4.0), 1e-9);
		assertEquals(4.0, ArcaneArmorRules.applyDamageMultiplier(3.5, 20, 0.03, 0.60, 4.0), 1e-9);
		assertEquals(1.40, ArcaneArmorRules.applyAreaMultiplier(1.0, 20, 0.02, 0.40), 1e-9);

		assertEquals(0, ArcaneArmorRules.auraTier(0));
		assertEquals(0, ArcaneArmorRules.auraTier(4));
		assertEquals(1, ArcaneArmorRules.auraTier(5));
		assertEquals(2, ArcaneArmorRules.auraTier(10));
		assertEquals(3, ArcaneArmorRules.auraTier(15));
		assertEquals(4, ArcaneArmorRules.auraTier(20));

		assertEquals(2.0, ArcaneArmorRules.creeperPowerBonus(20, 0.1, 2.0), 1e-9);
		assertEquals(2.0, ArcaneArmorRules.creeperPowerBonus(99, 0.1, 2.0), 1e-9);
	}
}
