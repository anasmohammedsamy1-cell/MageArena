package com.magearena.spell.wisp;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;

/**
 * Pure math helpers for Wisp (S08, spec 05.2 / 06).
 * Decoupled from Minecraft classes so JUnit tests can run without game bootstrap.
 */
public final class WispMath {
	private static final int TICKS_PER_SECOND = 20;

	private WispMath() {
	}

	/** Number of Wisps launched for the given spell level (higher levels track several). */
	public static int wispCount(SpellLevel level, MageArenaConfig.Wisp cfg) {
		return switch (level) {
			case I -> Math.max(1, cfg.wispsLevel1);
			case II -> Math.max(1, cfg.wispsLevel2);
			case III -> Math.max(1, cfg.wispsLevel3);
		};
	}

	/**
	 * Number of Wisps launched at Level III when sweeping all mobs in range:
	 * one seeking Wisp per distinct valid mob up to {@code maxTargets}, or 1 hovering Wisp if none are nearby.
	 */
	public static int level3Targets(int candidateCount, int maxTargets) {
		if (candidateCount <= 0) {
			return 1;
		}
		return Math.min(candidateCount, Math.max(1, maxTargets));
	}

	/** Glowing status duration in ticks (spec 05.2: 30 s = 600 ticks). */
	public static int glowingTicks(MageArenaConfig.Wisp cfg) {
		return Math.max(20, (int) Math.round(cfg.glowingSeconds * TICKS_PER_SECOND));
	}

	/**
	 * Normalized velocity step toward {@code target} at {@code speed} blocks/tick.
	 * Falls back cleanly to {@code (0, 0, 0)} when already at the target position.
	 */
	public static double[] stepVector(double fx, double fy, double fz,
			double tx, double ty, double tz, double speed) {
		double dx = tx - fx;
		double dy = ty - fy;
		double dz = tz - fz;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		double safeSpeed = Math.max(0.0, speed);
		if (len < 1e-6 || safeSpeed <= 0.0) {
			return new double[]{0.0, 0.0, 0.0};
		}
		double step = Math.min(len, safeSpeed);
		return new double[]{dx / len * step, dy / len * step, dz / len * step};
	}

	/** True when a periodic retarget scan should run on this tick age. */
	public static boolean shouldRetarget(int ageTicks, int intervalTicks, boolean hasValidTarget) {
		if (!hasValidTarget) {
			return true;
		}
		int safeInterval = Math.max(1, intervalTicks);
		return ageTicks % safeInterval == 0;
	}
}
