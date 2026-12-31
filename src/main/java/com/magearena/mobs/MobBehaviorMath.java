package com.magearena.mobs;

import java.util.List;
import java.util.Set;

/**
 * Pure, Minecraft-independent rules and math for S15 regular mobs (spec 10).
 * Keeps combat formulas, velocity clamps, spawn roster metadata, and one-shot transitions unit-testable.
 */
public final class MobBehaviorMath {
	/** Ordered canonical roster of all 10 S15 regular mob IDs. */
	public static final List<String> ROSTER_IDS = List.of(
			"shadow_wizard",
			"ember_wizard",
			"skeleton_army",
			"bone_dog",
			"boggart",
			"frog_warrior",
			"thorn_treant",
			"sporeling",
			"crystal_golem",
			"storm_hawk");

	/** Shadow/Ember Wizard spell rotation (exact spec 10: Fire Ball, Magic Missile, Freeze). */
	public static final List<String> WIZARD_SPELLS = List.of("fire_ball", "magic_missile", "freeze");

	/** Overworld-native mobs must never be added to #mage_arena:nether_mobs. */
	public static final Set<String> NON_NETHER_TAG_MOBS = Set.copyOf(ROSTER_IDS);

	private MobBehaviorMath() {
	}

	/** Deterministic rotation index for Shadow/Ember Wizard spell selection. */
	public static String selectWizardSpell(int castIndex) {
		int idx = Math.floorMod(castIndex, WIZARD_SPELLS.size());
		return WIZARD_SPELLS.get(idx);
	}

	/** True when a wizard should trigger Blink retreat away from an approaching target. */
	public static boolean shouldWizardBlink(double distance, double triggerRange, int blinkCooldownTicks) {
		return blinkCooldownTicks <= 0 && Double.isFinite(distance) && distance >= 0.0 && distance <= triggerRange;
	}

	/** Computes a bounded horizontal retreat vector away from the threat, normalized and scaled. */
	public static double[] retreatOffset(double selfX, double selfZ, double threatX, double threatZ, double distance) {
		double dx = selfX - threatX;
		double dz = selfZ - threatZ;
		double len = Math.hypot(dx, dz);
		if (len < 1e-6) {
			return new double[] { distance, 0.0 };
		}
		return new double[] { (dx / len) * distance, (dz / len) * distance };
	}

	/** Applies Thorn Treant fire weakness multiplier cleanly (never lowers damage below input). */
	public static double applyFireWeakness(double damage, boolean isFireDamage, double multiplier) {
		if (!isFireDamage || damage <= 0.0 || !Double.isFinite(damage)) {
			return damage;
		}
		double safeMult = Double.isFinite(multiplier) ? Math.max(1.0, Math.min(4.0, multiplier)) : 1.0;
		return damage * safeMult;
	}

	/** True when Crystal Golem crosses into its one-shot shatter state. */
	public static boolean shouldCrystalGolemShatter(boolean alreadyShattered, double currentHp, double maxHp, double thresholdFraction) {
		if (alreadyShattered || currentHp <= 0.0 || maxHp <= 0.0) {
			return false;
		}
		double clamped = Math.max(0.05, Math.min(0.75, thresholdFraction));
		return (currentHp / maxHp) <= clamped;
	}

	/** Clamps Storm Hawk wind-push or dive velocity components to a safe upper magnitude. */
	public static double[] clampHorizontalVelocity(double vx, double vy, double vz, double maxMagnitude) {
		double cap = Math.max(0.1, Math.min(1.5, Double.isFinite(maxMagnitude) ? maxMagnitude : 0.85));
		double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
		if (len <= cap || len < 1e-9) {
			return new double[] { vx, vy, vz };
		}
		double s = cap / len;
		return new double[] { vx * s, vy * s, vz * s };
	}

	/** Bone Dog circling tangent direction around a target (clockwise or counter-clockwise). */
	public static double[] boneDogCircleVector(double selfX, double selfZ, double targetX, double targetZ,
			double preferredRange, boolean clockwise) {
		double dx = targetX - selfX;
		double dz = targetZ - selfZ;
		double dist = Math.hypot(dx, dz);
		if (dist < 1e-6) {
			return new double[] { 1.0, 0.0 };
		}
		double nx = dx / dist;
		double nz = dz / dist;
		double tx = clockwise ? -nz : nz;
		double tz = clockwise ? nx : -nx;
		double radialBias = Math.max(-0.6, Math.min(0.6, (dist - preferredRange) * 0.25));
		double rx = tx + nx * radialBias;
		double rz = tz + nz * radialBias;
		double rLen = Math.hypot(rx, rz);
		return rLen < 1e-6 ? new double[] { tx, tz } : new double[] { rx / rLen, rz / rLen };
	}

	/** Bounded pack ally count clamp for Skeleton Army (prevents unlimited/recursive rallying). */
	public static int clampPackAllies(int requested, int maxAllowed) {
		int cap = Math.max(1, Math.min(8, maxAllowed));
		return Math.max(0, Math.min(cap, requested));
	}

	/** Bounded spawn group validation (min >= 1, max >= min, max <= 6). */
	public static boolean isValidSpawnGroup(int weight, int minGroup, int maxGroup) {
		return weight >= 0 && minGroup >= 1 && maxGroup >= minGroup && maxGroup <= 6;
	}

	/** Computes Bone Dog / Frog Warrior / Boggart safe horizontal pull/leap vector clamped by {@code maxSpeed}. */
	public static double[] scaledDirection(double fromX, double fromY, double fromZ,
			double toX, double toY, double toZ, double speed, double yLift) {
		double dx = toX - fromX;
		double dy = toY - fromY;
		double dz = toZ - fromZ;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (len < 1e-6) {
			return new double[] { 0.0, yLift, 0.0 };
		}
		double safeSpeed = Math.max(0.05, Math.min(1.2, speed));
		return new double[] { (dx / len) * safeSpeed, Math.max(-0.6, Math.min(0.6, (dy / len) * safeSpeed + yLift)), (dz / len) * safeSpeed };
	}
}
