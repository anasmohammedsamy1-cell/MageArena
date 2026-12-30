package com.magearena.armor;

/**
 * Pure, Minecraft-independent rules and math for Arcane Armor (S12, spec 08).
 *
 * <p>All numeric bonuses and costs are passed in from {@code config/mage_arena.json}
 * so unit tests can verify every tier, flag unlock, base armor gate, Arcane Rank
 * bonus, aura step, and hard cap without Minecraft bootstrap.
 */
public final class ArcaneArmorRules {
	public static final int MIN_TIER = 0;
	public static final int MAX_TIER = 5;
	public static final int ARMOR_SLOT_COUNT = 4;
	public static final int MAX_ARCANE_RANK = ARMOR_SLOT_COUNT * MAX_TIER; // 20
	public static final int AURA_RANK_STEP = 5;

	/** Minimum base vanilla armor tier categories. */
	public enum BaseArmorTier {
		NONE(0),
		LEATHER(1),
		IRON(2),
		DIAMOND(3),
		NETHERITE(4);

		private final int level;

		BaseArmorTier(int level) {
			this.level = level;
		}

		public int level() {
			return level;
		}

		public boolean meets(BaseArmorTier required) {
			return this.level >= required.level;
		}
	}

	/** Exact upgrade cost and unlock gates for moving an armor piece to {@code targetTier}. */
	public record TierSpec(
			int targetTier,
			int requiredFlag,
			int manaDust,
			int magicOre,
			int arcaneCores,
			int netheriteScrap,
			BaseArmorTier minBaseArmor) {
	}

	/** Outcome of validating an armor upgrade attempt at the Arcane Altar. */
	public enum UpgradeResult {
		SUCCESS,
		INVALID_ITEM,
		ALREADY_MAX_TIER,
		FLAG_LOCKED,
		BASE_ARMOR_TOO_LOW,
		INSUFFICIENT_MANA_DUST,
		INSUFFICIENT_MAGIC_ORE,
		INSUFFICIENT_ARCANE_CORE,
		INSUFFICIENT_NETHERITE_SCRAP
	}

	/** Exact Arcane Core station crafting recipe cost (spec 08). */
	public record ArcaneCoreCost(int magicOre, int manaDust, int diamonds) {
	}

	private ArcaneArmorRules() {
	}

	/** Classifies a Minecraft item registry path into a {@link BaseArmorTier}. */
	public static BaseArmorTier classifyArmorItemPath(String itemPath) {
		if (itemPath == null || itemPath.isBlank()) {
			return BaseArmorTier.NONE;
		}
		if (!isArmorSlotItemPath(itemPath)) {
			return BaseArmorTier.NONE;
		}
		if (itemPath.startsWith("netherite_")) {
			return BaseArmorTier.NETHERITE;
		}
		if (itemPath.startsWith("diamond_")) {
			return BaseArmorTier.DIAMOND;
		}
		if (itemPath.startsWith("iron_")) {
			return BaseArmorTier.IRON;
		}
		if (itemPath.startsWith("leather_")
				|| itemPath.startsWith("chainmail_")
				|| itemPath.startsWith("golden_")
				|| itemPath.startsWith("copper_")
				|| itemPath.equals("turtle_helmet")) {
			return BaseArmorTier.LEATHER;
		}
		return BaseArmorTier.NONE;
	}

	public static boolean isArmorSlotItemPath(String itemPath) {
		return itemPath != null && (itemPath.endsWith("_helmet")
				|| itemPath.endsWith("_chestplate")
				|| itemPath.endsWith("_leggings")
				|| itemPath.endsWith("_boots"));
	}

	/** Returns the spec 08 cost and unlock requirements for upgrading TO {@code targetTier} (1..5). */
	public static TierSpec specForTier(int targetTier) {
		return switch (targetTier) {
			case 1 -> new TierSpec(1, 0, 8, 1, 0, 0, BaseArmorTier.LEATHER);
			case 2 -> new TierSpec(2, 1, 16, 2, 0, 0, BaseArmorTier.IRON);
			case 3 -> new TierSpec(3, 2, 24, 4, 0, 0, BaseArmorTier.DIAMOND);
			case 4 -> new TierSpec(4, 4, 32, 6, 1, 0, BaseArmorTier.DIAMOND);
			case 5 -> new TierSpec(5, 5, 48, 10, 1, 1, BaseArmorTier.NETHERITE);
			default -> throw new IllegalArgumentException("Invalid Arcane Armor tier: " + targetTier);
		};
	}

	public static int clampTier(int tier) {
		return Math.max(MIN_TIER, Math.min(MAX_TIER, tier));
	}

	/** Validates all requirements for upgrading an armor piece from {@code currentTier} to {@code currentTier + 1}. */
	public static UpgradeResult validateUpgrade(
			BaseArmorTier baseArmor,
			int currentTier,
			int highestUnlockedFlag,
			int manaDustCount,
			int magicOreCount,
			int arcaneCoreCount,
			int netheriteScrapCount) {
		if (baseArmor == null || baseArmor == BaseArmorTier.NONE) {
			return UpgradeResult.INVALID_ITEM;
		}
		int clamped = clampTier(currentTier);
		if (clamped >= MAX_TIER) {
			return UpgradeResult.ALREADY_MAX_TIER;
		}
		TierSpec next = specForTier(clamped + 1);
		if (next.requiredFlag() > 0 && highestUnlockedFlag < next.requiredFlag()) {
			return UpgradeResult.FLAG_LOCKED;
		}
		if (!baseArmor.meets(next.minBaseArmor())) {
			return UpgradeResult.BASE_ARMOR_TOO_LOW;
		}
		if (manaDustCount < next.manaDust()) {
			return UpgradeResult.INSUFFICIENT_MANA_DUST;
		}
		if (magicOreCount < next.magicOre()) {
			return UpgradeResult.INSUFFICIENT_MAGIC_ORE;
		}
		if (arcaneCoreCount < next.arcaneCores()) {
			return UpgradeResult.INSUFFICIENT_ARCANE_CORE;
		}
		if (netheriteScrapCount < next.netheriteScrap()) {
			return UpgradeResult.INSUFFICIENT_NETHERITE_SCRAP;
		}
		return UpgradeResult.SUCCESS;
	}

	/** Validates exact Arcane Core station crafting at the Arcane Altar. */
	public static boolean canCraftArcaneCore(ArcaneCoreCost cost, int magicOreCount, int manaDustCount, int diamondCount) {
		return cost != null
				&& magicOreCount >= cost.magicOre()
				&& manaDustCount >= cost.manaDust()
				&& diamondCount >= cost.diamonds();
	}

	/** Total Arcane Rank = sum of the 4 equipped armor piece tiers (0..20). */
	public static int arcaneRank(int headTier, int chestTier, int legsTier, int feetTier) {
		return clampTier(headTier) + clampTier(chestTier) + clampTier(legsTier) + clampTier(feetTier);
	}

	public static int clampRank(int rank) {
		return Math.max(0, Math.min(MAX_ARCANE_RANK, rank));
	}

	/** Max mana bonus from Arcane Rank (default: +5 per point, max +100, capped globally at 200). */
	public static int manaBonus(int rank, int manaPerPoint, int maxManaBonus) {
		int safeRank = clampRank(rank);
		int raw = safeRank * Math.max(0, manaPerPoint);
		return Math.min(Math.max(0, maxManaBonus), raw);
	}

	/** Fractional spell damage bonus from Arcane Rank (default: +3% per point, max +60% = 0.60). */
	public static double damageBonusFraction(int rank, double bonusPerPoint, double maxBonus) {
		int safeRank = clampRank(rank);
		double raw = safeRank * Math.max(0.0, bonusPerPoint);
		return Math.min(Math.max(0.0, maxBonus), raw);
	}

	/** Fractional spell area bonus from Arcane Rank (default: +2% per point, max +40% = 0.40). */
	public static double areaBonusFraction(int rank, double bonusPerPoint, double maxBonus) {
		int safeRank = clampRank(rank);
		double raw = safeRank * Math.max(0.0, bonusPerPoint);
		return Math.min(Math.max(0.0, maxBonus), raw);
	}

	/** Applies Arcane Rank damage bonus multiplicatively while strictly enforcing the global cap (x4). */
	public static double applyDamageMultiplier(
			double baseMultiplier,
			int rank,
			double bonusPerPoint,
			double maxBonus,
			double globalDamageCap) {
		double cap = Math.max(1.0, Math.min(4.0, globalDamageCap));
		double boosted = Math.max(0.0, baseMultiplier) * (1.0 + damageBonusFraction(rank, bonusPerPoint, maxBonus));
		return Math.min(cap, boosted);
	}

	/** Applies Arcane Rank area bonus multiplicatively. */
	public static double applyAreaMultiplier(double baseMultiplier, int rank, double bonusPerPoint, double maxBonus) {
		return Math.max(0.0, baseMultiplier) * (1.0 + areaBonusFraction(rank, bonusPerPoint, maxBonus));
	}

	/** Visible armor glow/aura progression tier: steps up every 5 rank points (0..4). */
	public static int auraTier(int rank) {
		return clampRank(rank) / AURA_RANK_STEP;
	}

	/** Creeper explosion power bonus from Arcane Rank (+0.1/pt, max +2.0). */
	public static double creeperPowerBonus(int rank, double perPoint, double maxBonus) {
		return Math.min(Math.max(0.0, maxBonus), clampRank(rank) * Math.max(0.0, perPoint));
	}
}
