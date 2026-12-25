package com.magearena.spell.breath;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.LevelMultipliers;
import com.magearena.spell.SpellLevel;

/**
 * Pure math helpers for Dragon's Breath (S07, spec 05 / 06).
 * Decoupled from Minecraft classes so JUnit tests can run without game bootstrap.
 */
public final class DragonsBreathMath {
	private static final int TICKS_PER_SECOND = 20;

	private DragonsBreathMath() {
	}

	/** Cone active duration in ticks for the given spell level. */
	public static int durationTicks(SpellLevel level, MageArenaConfig.DragonsBreath cfg) {
		double seconds = switch (level) {
			case I -> cfg.durationLevel1;
			case II -> cfg.durationLevel2;
			case III -> cfg.durationLevel3;
		};
		return Math.max(1, (int) Math.round(seconds * TICKS_PER_SECOND));
	}

	/** Forward cone reach in blocks for the given spell level. */
	public static double range(SpellLevel level, MageArenaConfig.DragonsBreath cfg) {
		return switch (level) {
			case I -> cfg.rangeLevel1;
			case II -> cfg.rangeLevel2;
			case III -> cfg.rangeLevel3;
		};
	}

	/** Forward cone half-angle in degrees (wider at Level II and III). */
	public static double halfAngleDegrees(SpellLevel level, MageArenaConfig.DragonsBreath cfg) {
		return switch (level) {
			case I -> cfg.coneHalfAngleLevel1;
			case II -> cfg.coneHalfAngleLevel2;
			case III -> cfg.coneHalfAngleLevel3;
		};
	}

	/** Lingering cloud duration in ticks. */
	public static int cloudDurationTicks(MageArenaConfig.DragonsBreath cfg) {
		return Math.max(1, (int) Math.round(cfg.cloudDurationSeconds * TICKS_PER_SECOND));
	}

	/** Lingering cloud radius in blocks for the given spell level. */
	public static double cloudRadius(SpellLevel level, MageArenaConfig.DragonsBreath cfg) {
		return switch (level) {
			case I -> cfg.cloudRadiusLevel1;
			case II -> cfg.cloudRadiusLevel2;
			case III -> cfg.cloudRadiusLevel3;
		};
	}

	/** Whether Level III's lingering cloud deals damage as an active pool. */
	public static boolean cloudDealsDamage(SpellLevel level) {
		return level == SpellLevel.III;
	}

	/** Number of damage pulses fired across the active cone duration. */
	public static int pulseCount(int durationTicks, int tickInterval) {
		int interval = Math.max(1, tickInterval);
		return Math.max(1, (int) Math.ceil((double) durationTicks / interval));
	}

	/**
	 * Damage dealt per cone pulse so the SUM over all pulses equals {@code totalDamage * cappedMult}.
	 * Guarantees Dragon's Breath never applies full damage every tick.
	 */
	public static float damagePerPulse(double baseTotalDamage, SpellLevel level,
			MageArenaConfig.Levels levels, double damageMultiplierCap,
			int durationTicks, int tickInterval) {
		double mult = LevelMultipliers.forLevel(level, levels).damage();
		double cappedMult = Math.max(0.0, Math.min(damageMultiplierCap, mult));
		double total = Math.max(0.0, baseTotalDamage * cappedMult);
		int pulses = pulseCount(durationTicks, tickInterval);
		return (float) (total / pulses);
	}

	/** Damage dealt per pulse inside Level III's lingering damage pool. */
	public static float poolDamagePerPulse(double poolDamagePerSecond, int tickInterval) {
		int interval = Math.max(1, tickInterval);
		double secondsPerPulse = (double) interval / TICKS_PER_SECOND;
		return (float) Math.max(0.0, poolDamagePerSecond * secondsPerPulse);
	}

	/**
	 * Checks whether a target point lies inside a forward-facing cone starting at {@code (ox, oy, oz)}
	 * pointing along {@code (dx, dy, dz)} with reach {@code range} and half-angle {@code halfAngleDeg}.
	 */
	public static boolean coneContains(
			double ox, double oy, double oz,
			double dx, double dy, double dz,
			double tx, double ty, double tz,
			double range, double halfAngleDeg) {
		double dirLen = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (dirLen < 1e-6 || range <= 0.0) {
			return false;
		}
		double vx = tx - ox;
		double vy = ty - oy;
		double vz = tz - oz;
		double distSq = vx * vx + vy * vy + vz * vz;
		if (distSq > range * range) {
			return false;
		}
		if (distSq < 1e-6) {
			return true;
		}
		double dist = Math.sqrt(distSq);
		double dot = (vx * dx + vy * dy + vz * dz) / (dist * dirLen);
		double minCos = Math.cos(Math.toRadians(Math.max(0.0, Math.min(89.0, halfAngleDeg))));
		return dot >= minCos;
	}
}
