package com.magearena.companion;

import java.util.UUID;

/**
 * Pure, Minecraft-independent progression, scaling, ownership, and anti-duplication rules
 * for S16 Companions (spec 08, 09, 10). Fully unit-tested with JUnit.
 */
public final class CompanionRules {
	public static final int LEVEL_NOVICE = 1;
	public static final int LEVEL_ADEPT = 2;
	public static final int LEVEL_MASTER = 3;

	private CompanionRules() {
	}

	/** Result of attempting to award XP to a companion. */
	public record XpAwardResult(int newXp, int oldLevel, int newLevel, boolean leveledUp, int gainedXp) {
	}

	/** Clamps a companion level to {@code [1, 3]}. */
	public static int clampLevel(int level) {
		return Math.max(LEVEL_NOVICE, Math.min(LEVEL_MASTER, level));
	}

	/** Computes companion level (I=Novice, II=Adept, III=Master) from total XP and thresholds. */
	public static int levelForXp(int xp, int adeptThreshold, int masterThreshold) {
		int safeXp = Math.max(0, xp);
		int safeAdept = Math.max(1, adeptThreshold);
		int safeMaster = Math.max(safeAdept + 1, masterThreshold);
		if (safeXp >= safeMaster) {
			return LEVEL_MASTER;
		}
		if (safeXp >= safeAdept) {
			return LEVEL_ADEPT;
		}
		return LEVEL_NOVICE;
	}

	/** Translation key for the villager-style rank label (Novice / Adept / Master). */
	public static String rankKey(int level) {
		return switch (clampLevel(level)) {
			case LEVEL_MASTER -> "mage_arena.companion.rank.master";
			case LEVEL_ADEPT -> "mage_arena.companion.rank.adept";
			default -> "mage_arena.companion.rank.novice";
		};
	}

	/** Roman numeral for level display ({@code I}, {@code II}, {@code III}). */
	public static String romanLevel(int level) {
		return switch (clampLevel(level)) {
			case LEVEL_MASTER -> "III";
			case LEVEL_ADEPT -> "II";
			default -> "I";
		};
	}

	/** Remaining XP needed to reach the next rank, or {@code 0} at Master. */
	public static int xpToNextLevel(int xp, int adeptThreshold, int masterThreshold) {
		int safeXp = Math.max(0, xp);
		int safeAdept = Math.max(1, adeptThreshold);
		int safeMaster = Math.max(safeAdept + 1, masterThreshold);
		if (safeXp >= safeMaster) {
			return 0;
		}
		if (safeXp >= safeAdept) {
			return safeMaster - safeXp;
		}
		return safeAdept - safeXp;
	}

	/** Adds XP cleanly with clamping and returns level transition metadata. */
	public static XpAwardResult awardXp(int currentXp, int gain, int maxXp,
			int adeptThreshold, int masterThreshold) {
		int safeMax = Math.max(Math.max(1, adeptThreshold) + 1, maxXp);
		int safeCurrent = Math.max(0, Math.min(safeMax, currentXp));
		int safeGain = Math.max(0, gain);
		int oldLevel = levelForXp(safeCurrent, adeptThreshold, masterThreshold);
		int nextXp = (int) Math.min((long) safeMax, (long) safeCurrent + safeGain);
		int actualGain = nextXp - safeCurrent;
		int newLevel = levelForXp(nextXp, adeptThreshold, masterThreshold);
		return new XpAwardResult(nextXp, oldLevel, newLevel, newLevel > oldLevel, actualGain);
	}

	/** Selects the configured stat value for companion level I, II, or III. */
	public static double valueForLevel(int level, double lv1, double lv2, double lv3) {
		return switch (clampLevel(level)) {
			case LEVEL_MASTER -> lv3;
			case LEVEL_ADEPT -> lv2;
			default -> lv1;
		};
	}

	/** Selects the configured integer stat value for companion level I, II, or III. */
	public static int intForLevel(int level, int lv1, int lv2, int lv3) {
		return switch (clampLevel(level)) {
			case LEVEL_MASTER -> lv3;
			case LEVEL_ADEPT -> lv2;
			default -> lv1;
		};
	}

	public static double golemMaxHp(int level, double hp1, double hp2, double hp3) {
		return Math.max(1.0, valueForLevel(level, hp1, hp2, hp3));
	}

	public static double golemAttackDamage(int level, double d1, double d2, double d3) {
		return Math.max(0.0, valueForLevel(level, d1, d2, d3));
	}

	public static double golemArmor(int level, double a1, double a2, double a3) {
		return Math.max(0.0, valueForLevel(level, a1, a2, a3));
	}

	public static double mushroomMaxHp(int level, double hp1, double hp2, double hp3) {
		return Math.max(1.0, valueForLevel(level, hp1, hp2, hp3));
	}

	public static double mushroomDistractionRadius(int level, double r1, double r2, double r3) {
		return Math.max(1.0, valueForLevel(level, r1, r2, r3));
	}

	public static int mushroomDistractionIntervalTicks(int level, int t1, int t2, int t3) {
		return Math.max(10, intForLevel(level, t1, t2, t3));
	}

	/** Strictly checks whether {@code actorUuid} owns and may command/recall the companion. */
	public static boolean canControl(UUID ownerUuid, UUID actorUuid) {
		return ownerUuid != null && ownerUuid.equals(actorUuid);
	}

	/**
	 * Anti-duplication check: returns {@code true} only when the persisted state marks the
	 * companion as deployed AND the entity's UUID matches the single authoritative UUID.
	 */
	public static boolean isAuthoritativeEntity(boolean deployed, String persistedEntityUuid,
			String candidateEntityUuid) {
		return deployed
				&& persistedEntityUuid != null
				&& !persistedEntityUuid.isBlank()
				&& persistedEntityUuid.equals(candidateEntityUuid);
	}

	/**
	 * Determines whether a target entity is a valid hostile kill eligible for companion XP.
	 * Rejects unowned companions, owners, players, friendly NPCs, other companions, and duplicate kills.
	 */
	public static boolean isEligibleKillForXp(boolean hasOwner, boolean targetIsHostile,
			boolean targetIsPlayer, boolean targetIsFriendlyNpc, boolean targetIsCompanion,
			boolean alreadyCredited) {
		return hasOwner
				&& targetIsHostile
				&& !targetIsPlayer
				&& !targetIsFriendlyNpc
				&& !targetIsCompanion
				&& !alreadyCredited;
	}

	/** Determines whether a companion entity may ever target another entity. */
	public static boolean isValidCombatTarget(boolean targetAlive, boolean targetIsHostile,
			boolean targetIsPlayer, boolean targetIsFriendlyNpc, boolean targetIsCompanion,
			boolean targetIsIronGolem) {
		return targetAlive
				&& targetIsHostile
				&& !targetIsPlayer
				&& !targetIsFriendlyNpc
				&& !targetIsCompanion
				&& !targetIsIronGolem;
	}

	/** Determines whether a companion is too far from its owner and should safely teleport beside them. */
	public static boolean shouldTeleportToOwner(double distanceSq, double teleportDistance) {
		double safeDist = Math.max(4.0, teleportDistance);
		return distanceSq > safeDist * safeDist;
	}

	/** Determines whether a companion should begin walking toward its owner. */
	public static boolean shouldFollowOwner(double distanceSq, double followStartDistance) {
		double safeDist = Math.max(1.0, followStartDistance);
		return distanceSq > safeDist * safeDist;
	}
}
