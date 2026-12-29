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

	/**
	 * Computes the {@code Display.ItemDisplay} scale for the 3D Bubble shell so it encloses
	 * any living entity (player or mob) with generous soap-bubble clearance that grows per level.
	 */
	public static double shieldScale(double entityWidth, double entityHeight, SpellLevel level, double visualScale) {
		double clampedMul = Math.max(0.4, Math.min(2.0, visualScale));
		double levelPad = switch (level) {
			case I -> 0.75;
			case II -> 0.95;
			case III -> 1.15;
		};
		double span = Math.max(Math.max(0.6, entityHeight), Math.max(0.4, entityWidth) * 1.45) + levelPad;
		double raw = (span / 0.95) * clampedMul;
		return Math.max(1.2, Math.min(6.5, raw));
	}

	/** Computes the Level III orbiting halo ring scale relative to the inner bubble shell scale. */
	public static double ringScale(double shieldScale, int reflectPulseTicks, boolean reduceMotion) {
		double pulse = (reflectPulseTicks > 0 && !reduceMotion)
				? (1.0 + 0.22 * (Math.min(6, reflectPulseTicks) / 6.0))
				: 1.0;
		return shieldScale * 0.98 * pulse;
	}

	/**
	 * Returns non-uniform {@code (sx, sy, sz)} wobble multipliers for a soap-bubble floating feel,
	 * plus an elastic radial pop when absorbing damage. Strict unity under {@code reduceMotion}.
	 */
	public static double[] wobbleFactors(int ageTicks, int hitPulseTicks, boolean reduceMotion) {
		if (reduceMotion) {
			return new double[]{1.0, 1.0, 1.0};
		}
		double breath = Math.sin(ageTicks * 0.16) * 0.028;
		double squash = Math.cos(ageTicks * 0.21) * 0.020;
		double hit = hitPulseTicks > 0 ? 0.15 * (Math.min(6, hitPulseTicks) / 6.0) : 0.0;
		double sx = 1.0 + breath + squash + hit;
		double sy = 1.0 + breath - squash * 0.85 + hit * 0.9;
		double sz = 1.0 + breath + squash * 0.5 + hit;
		return new double[]{sx, sy, sz};
	}
}
