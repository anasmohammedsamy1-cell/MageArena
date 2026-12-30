package com.magearena.items;

/**
 * Pure balance, clamping, and geometry helpers for the 10 S11 crafted tools (spec 08).
 *
 * <p>Guarantees crafted tools remain strictly below vanilla diamond gear
 * (diamond sword: 7.0 bonus attack damage, 1561 durability).
 */
public final class ToolRules {
	public static final double DIAMOND_SWORD_BONUS_DAMAGE = 7.0;
	public static final int DIAMOND_SWORD_DURABILITY = 1561;

	public static final double MIN_SHRINK_SCALE = 0.25;
	public static final double MAX_SHRINK_SCALE = 0.90;
	public static final double MAX_FROG_BALLOON_VELOCITY = 1.1;

	private ToolRules() {
	}

	/** True when attack bonus and durability stay strictly below a vanilla diamond sword. */
	public static boolean isStrictlyBelowDiamond(double bonusDamage, int durability) {
		return bonusDamage >= 0.0
				&& bonusDamage < DIAMOND_SWORD_BONUS_DAMAGE
				&& durability > 0
				&& durability < DIAMOND_SWORD_DURABILITY;
	}

	public static double clampShrinkScale(double configured) {
		if (Double.isNaN(configured)) {
			return 0.5;
		}
		return Math.max(MIN_SHRINK_SCALE, Math.min(MAX_SHRINK_SCALE, configured));
	}

	public static double clampRange(double range, double min, double max) {
		if (Double.isNaN(range)) {
			return min;
		}
		return Math.max(min, Math.min(max, range));
	}

	public static double clampFrogBalloonVelocity(double velocity) {
		if (Double.isNaN(velocity)) {
			return 0.65;
		}
		return Math.max(0.2, Math.min(MAX_FROG_BALLOON_VELOCITY, velocity));
	}

	public static int secondsToTicks(double seconds) {
		if (Double.isNaN(seconds) || seconds <= 0.0) {
			return 0;
		}
		return (int) Math.round(seconds * 20.0);
	}

	/** Squared Euclidean distance check used by Throwing Stone Magic Missile interception and Bramble Spikes. */
	public static boolean withinRadius(double ax, double ay, double az, double bx, double by, double bz, double radius) {
		double dx = ax - bx;
		double dy = ay - by;
		double dz = az - bz;
		double r = Math.max(0.0, radius);
		return (dx * dx + dy * dy + dz * dz) <= (r * r);
	}
}
