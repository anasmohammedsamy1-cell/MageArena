package com.magearena.mobs;

/**
 * Pure gameplay math for Flag Dungeon 1 boss Ancient Treant (S17, spec 10).
 * Zero Minecraft dependencies so JUnit tests can run standalone.
 */
public final class AncientTreantMath {
	private AncientTreantMath() {
	}

	/** Boss attack state ordinal synced to the client renderer for telegraphed poses. */
	public enum SlamPhase {
		IDLE,
		TELEGRAPHING,
		SLAMMING;

		public static SlamPhase fromOrdinal(int ordinal) {
			SlamPhase[] vals = values();
			return (ordinal >= 0 && ordinal < vals.length) ? vals[ordinal] : IDLE;
		}
	}

	/** Clamps boss health fraction to [0.0, 1.0]. */
	public static float healthFraction(double currentHp, double maxHp) {
		if (maxHp <= 0.0) {
			return 0.0F;
		}
		return (float) Math.max(0.0, Math.min(1.0, currentHp / maxHp));
	}

	/** True when the boss has entered enraged Phase 2 (strictly below or equal threshold). */
	public static boolean isPhase2(double currentHp, double maxHp, double phase2ThresholdFraction) {
		if (maxHp <= 0.0) {
			return false;
		}
		double threshold = Math.max(0.05, Math.min(0.95, phase2ThresholdFraction));
		return (currentHp / maxHp) <= threshold;
	}

	/** Scales an attack cooldown down in Phase 2 while enforcing a minimum floor of 8 ticks. */
	public static int effectiveCooldownTicks(int baseTicks, boolean phase2, double phase2Multiplier) {
		int base = Math.max(8, baseTicks);
		if (!phase2) {
			return base;
		}
		double mult = Math.max(0.35, Math.min(1.0, phase2Multiplier));
		return Math.max(8, (int) Math.round(base * mult));
	}

	/** Effective move speed factoring Phase 2 enrage multiplier. */
	public static double effectiveMoveSpeed(double baseSpeed, boolean phase2, double phase2SpeedMultiplier) {
		double base = Math.max(0.05, baseSpeed);
		if (!phase2) {
			return base;
		}
		return base * Math.max(1.0, Math.min(2.0, phase2SpeedMultiplier));
	}

	/**
	 * Radial AoE falloff for Root Slam. Deals peak damage at center and linearly tapers
	 * to 40% at the outer edge of {@code radius}, returning 0 outside {@code radius}.
	 */
	public static double rootSlamDamageAtDistance(double distance, double radius, double peakDamage) {
		if (radius <= 0.0 || peakDamage <= 0.0 || distance > radius) {
			return 0.0;
		}
		double frac = Math.max(0.0, Math.min(1.0, distance / radius));
		return peakDamage * (1.0 - 0.6 * frac);
	}

	/** Smooth 0..1 progress value for the slam telegraph windup animation. */
	public static float telegraphProgress(int elapsedTicks, int totalTicks) {
		if (totalTicks <= 0) {
			return 1.0F;
		}
		return (float) Math.max(0.0, Math.min(1.0, (double) elapsedTicks / totalTicks));
	}

	/** Computes how many adds may be summoned without exceeding {@code maxActive}. */
	public static int allowedSummonCount(int currentActive, int maxActive, int requestedPerPulse) {
		if (maxActive <= 0 || requestedPerPulse <= 0) {
			return 0;
		}
		int remaining = maxActive - Math.max(0, currentActive);
		return Math.max(0, Math.min(requestedPerPulse, remaining));
	}

	/** True when a player should be tracked by the boss bar (within configured radius). */
	public static boolean isWithinBossBarRange(double distSq, double range) {
		double r = Math.max(8.0, range);
		return distSq <= r * r;
	}
}
