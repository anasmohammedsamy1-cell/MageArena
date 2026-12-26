package com.magearena.spell.bubble;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;

/**
 * Pure math helpers for Bubble (S09, spec 05.2 / 06).
 * No {@code net.minecraft} imports so it can be unit-tested directly with JUnit.
 */
public final class BubbleMath {
	private static final int TICKS_PER_SECOND = 20;

	private BubbleMath() {
	}

	public static int durationTicks(SpellLevel level, MageArenaConfig.Bubble cfg) {
		double seconds = switch (level) {
			case I -> Math.max(1.0, cfg.durationLevel1);
			case II -> Math.max(cfg.durationLevel1, cfg.durationLevel2);
			case III -> Math.max(cfg.durationLevel2, cfg.durationLevel3);
		};
		return Math.max(1, (int) Math.round(seconds * TICKS_PER_SECOND));
	}

	public static double absorbPool(SpellLevel level, MageArenaConfig.Bubble cfg) {
		return switch (level) {
			case I -> Math.max(1.0, cfg.absorbPoolLevel1);
			case II -> Math.max(cfg.absorbPoolLevel1, cfg.absorbPoolLevel2);
			case III -> Math.max(cfg.absorbPoolLevel2, cfg.absorbPoolLevel3);
		};
	}

	public static boolean canReflectProjectile(SpellLevel level, int priorReflections, int maxReflections,
			long lastReflectTick, long nowTick, int cooldownTicks) {
		if (level != SpellLevel.III) {
			return false;
		}
		if (priorReflections >= Math.max(1, maxReflections)) {
			return false;
		}
		if (lastReflectTick >= 0 && (nowTick - lastReflectTick) < Math.max(1, cooldownTicks)) {
			return false;
		}
		return true;
	}

	public static double[] reflectVelocity(double vx, double vy, double vz, double speedMultiplier) {
		double mul = Math.max(0.5, Math.min(2.5, speedMultiplier));
		return new double[]{-vx * mul, -vy * mul, -vz * mul};
	}

	public static boolean isMovingToward(double px, double py, double pz,
			double vx, double vy, double vz,
			double cx, double cy, double cz) {
		double dx = cx - px;
		double dy = cy - py;
		double dz = cz - pz;
		return (vx * dx + vy * dy + vz * dz) > 0.0;
	}
}
