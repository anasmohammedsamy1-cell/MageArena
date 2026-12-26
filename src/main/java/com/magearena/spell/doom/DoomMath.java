package com.magearena.spell.doom;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.CooldownMath;
import com.magearena.spell.LevelMultipliers;
import com.magearena.spell.SpellLevel;

/**
 * Pure math helpers for DOOM (S09, spec 05.2 / 06).
 * No {@code net.minecraft} imports so it can be unit-tested directly with JUnit.
 */
public final class DoomMath {
	private static final int TICKS_PER_SECOND = 20;
	private static final double HARD_COOLDOWN_FLOOR = 0.5;

	private DoomMath() {
	}

	public static int durationTicks(MageArenaConfig.Doom cfg) {
		return Math.max(TICKS_PER_SECOND, (int) Math.round(cfg.durationSeconds * TICKS_PER_SECOND));
	}

	public static double radius(SpellLevel level, MageArenaConfig.Doom cfg) {
		return switch (level) {
			case I -> Math.max(2.0, cfg.radiusLevel1);
			case II -> Math.max(cfg.radiusLevel1, cfg.radiusLevel2);
			case III -> Math.max(cfg.radiusLevel2, cfg.radiusLevel3);
		};
	}

	public static double pullStrength(SpellLevel level, MageArenaConfig.Doom cfg) {
		return switch (level) {
			case I -> Math.max(0.0, cfg.pullStrengthLevel1);
			case II -> Math.max(cfg.pullStrengthLevel1, cfg.pullStrengthLevel2);
			case III -> Math.max(cfg.pullStrengthLevel2, cfg.pullStrengthLevel3);
		};
	}

	public static double damagePerPulse(MageArenaConfig.Doom cfg, SpellLevel level,
			MageArenaConfig.Levels levels, double damageCap) {
		double rawMult = LevelMultipliers.forLevel(level, levels).damage();
		double mult = LevelMultipliers.cappedDamage(rawMult, damageCap);
		int interval = Math.max(1, cfg.pulseIntervalTicks);
		double pulsesPerSecond = (double) TICKS_PER_SECOND / interval;
		return Math.max(0.0, (cfg.damagePerSecond * mult) / pulsesPerSecond);
	}

	public static double effectiveAmount(double baseAmount, boolean rockProtected, double rockResistance) {
		if (!rockProtected) {
			return Math.max(0.0, baseAmount);
		}
		double clampedResist = Math.max(0.0, Math.min(1.0, rockResistance));
		return Math.max(0.0, baseAmount * (1.0 - clampedResist));
	}

	public static double clampPullBudget(double requestedSpeed, double alreadyAppliedThisTick, double maxPerTick) {
		double remaining = Math.max(0.0, maxPerTick - alreadyAppliedThisTick);
		return Math.min(Math.max(0.0, requestedSpeed), remaining);
	}

	public static int cappedEntityCount(int candidateCount, int maxCap) {
		return Math.min(Math.max(0, candidateCount), Math.max(1, maxCap));
	}

	/** Enforces the hard 50% maximum cooldown reduction rule for DOOM. */
	public static long effectiveCooldownTicks(double baseSeconds, double levelMultiplier, double configuredFloor) {
		double floor = Math.max(HARD_COOLDOWN_FLOOR, configuredFloor);
		return CooldownMath.cooldownTicks(baseSeconds, levelMultiplier, floor);
	}
}
