package com.magearena.spell.fireball;

/**
 * Pure Java math and interaction classification rules for Fire Ball (S04, spec 05 / 06 / 07 / 08).
 * Free of {@code net.minecraft} types so every formula is unit-tested cleanly with JUnit.
 */
public final class FireBallMath {
	/** Hard explosion power ceiling from spec 13 (mirrors combat.explosionPowerCap). */
	public static final double HARD_EXPLOSION_CAP = 16.0;

	public enum BlockAction {
		NONE,
		TO_GLASS,
		MELT_AIR,
		MELT_WATER,
		IGNITE_TNT,
		IGNITE_FLAMMABLE
	}

	private FireBallMath() {
	}

	/** Direct hit damage: base (16 HP) times level multiplier (capped at combat.damageMultiplierCap = 4.0). */
	public static double directDamage(double baseDamage, double levelMultiplier, double damageMultiplierCap) {
		double mult = Math.max(0.0, Math.min(levelMultiplier, Math.max(1.0, damageMultiplierCap)));
		return Math.max(0.0, baseDamage * mult);
	}

	/** Splash damage with linear distance falloff inside {@code radius}, scaled by {@code splashMultiplier}. */
	public static double splashDamage(double directDamage, double distance, double radius, double splashMultiplier) {
		if (radius <= 1e-6 || distance > radius) {
			return 0.0;
		}
		double falloff = 1.0 - 0.5 * Math.max(0.0, Math.min(1.0, distance / radius));
		return Math.max(0.0, directDamage * Math.max(0.0, splashMultiplier) * falloff);
	}

	/** Glass / blast radius per spell level (spec 05 / S04: 2.5 / 3.4 / 4.4). */
	public static double glassRadius(int level, double r1, double r2, double r3) {
		return switch (Math.max(1, Math.min(3, level))) {
			case 1 -> Math.max(0.0, r1);
			case 2 -> Math.max(0.0, r2);
			default -> Math.max(0.0, r3);
		};
	}

	/**
	 * Creeper explosion power (spec 07 / 08): 8 / 10 / 12 for levels I-III (14 / 16 / 16 if extended fusion level IV-VI),
	 * plus {@code perArcaneRank} per Arcane Rank point capped at {@code maxArcaneRankBonus} (+2.0),
	 * strictly capped at {@code powerCap} (16).
	 */
	public static double creeperPower(int effectiveLevel, int arcaneRank,
			double p1, double p2, double p3,
			double perArcaneRank, double maxArcaneRankBonus, double powerCap) {
		double base = switch (Math.max(1, effectiveLevel)) {
			case 1 -> p1;
			case 2 -> p2;
			case 3 -> p3;
			case 4 -> Math.max(p3, 14.0);
			default -> Math.max(p3, HARD_EXPLOSION_CAP);
		};
		double rankBonus = Math.min(Math.max(0.0, maxArcaneRankBonus), Math.max(0, arcaneRank) * Math.max(0.0, perArcaneRank));
		double ceiling = Math.min(HARD_EXPLOSION_CAP, Math.max(0.0, powerCap));
		return Math.min(ceiling, Math.max(0.0, base + rankBonus));
	}

	/**
	 * Stacks a charged Creeper's bonus onto {@code basePower} without ever exceeding {@code powerCap} (16).
	 */
	public static double chargedCreeperPower(double basePower, double chargedBonus, double powerCap) {
		double ceiling = Math.min(HARD_EXPLOSION_CAP, Math.max(0.0, powerCap));
		return Math.min(ceiling, Math.max(0.0, basePower + Math.max(0.0, chargedBonus)));
	}

	/** Applies boss damage multiplier (spec 06: 0.5 = 50%). */
	public static double bossDamage(double damage, double bossMultiplier) {
		return Math.max(0.0, damage * Math.max(0.0, Math.min(1.0, bossMultiplier)));
	}

	/** Applies caster self-damage reduction (S04: 0.7 = 70% less -> 0.3x). */
	public static double casterSelfDamage(double damage, double selfReduction) {
		double factor = 1.0 - Math.max(0.0, Math.min(1.0, selfReduction));
		return Math.max(0.0, damage * factor);
	}

	/** True when a block registry path must never be modified or ignited by Fire Ball. */
	public static boolean isIgnoredBlockId(String blockPath) {
		if (blockPath == null) {
			return false;
		}
		return switch (blockPath) {
			case "obsidian",
					"crying_obsidian",
					"bedrock",
					"deepslate",
					"cobbled_deepslate",
					"polished_deepslate",
					"deepslate_bricks",
					"cracked_deepslate_bricks",
					"deepslate_tiles",
					"cracked_deepslate_tiles",
					"chiseled_deepslate",
					"reinforced_deepslate" -> true;
			default -> blockPath.endsWith("_deepslate") || blockPath.startsWith("deepslate_");
		};
	}

	/** Pure block classification table (used by FireBallManager and JUnit tests). */
	public static BlockAction classifyBlock(String blockPath, boolean isFlammable, boolean hasAirAbove) {
		if (blockPath == null || isIgnoredBlockId(blockPath)) {
			return BlockAction.NONE;
		}
		return switch (blockPath) {
			case "sand", "red_sand" -> BlockAction.TO_GLASS;
			case "snow" -> BlockAction.MELT_AIR;
			case "snow_block", "ice", "frosted_ice", "packed_ice" -> BlockAction.MELT_WATER;
			case "tnt" -> BlockAction.IGNITE_TNT;
			default -> (isFlammable && hasAirAbove) ? BlockAction.IGNITE_FLAMMABLE : BlockAction.NONE;
		};
	}

	/** Computes initial arcing velocity vector components {vx, vy, vz} from a look direction. */
	public static double[] launchVelocity(double dx, double dy, double dz, double speed, double upwardBoost) {
		double x = dx;
		double y = dy + upwardBoost;
		double z = dz;
		double len = Math.sqrt(x * x + y * y + z * z);
		if (len < 1e-9) {
			return new double[]{0.0, upwardBoost * speed, speed};
		}
		double s = Math.max(0.0, speed) / len;
		return new double[]{x * s, y * s, z * s};
	}

	/** Advances a velocity vector by one tick of gravity. */
	public static double[] stepVelocity(double vx, double vy, double vz, double gravityPerTick) {
		return new double[]{vx, vy - Math.max(0.0, gravityPerTick), vz};
	}

	/** Returns the per-tick ring trail radius for visual scaling across levels I-III. */
	public static double ringRadiusForLevel(int level) {
		return switch (Math.max(1, Math.min(3, level))) {
			case 1 -> 0.40;
			case 2 -> 0.62;
			default -> 0.88;
		};
	}

	/** Returns the number of glowing rings drawn on Fire Ball impact for each level. */
	public static int ringCountForLevel(int level) {
		return switch (Math.max(1, Math.min(3, level))) {
			case 1 -> 1;
			case 2 -> 2;
			default -> 3;
		};
	}
}
