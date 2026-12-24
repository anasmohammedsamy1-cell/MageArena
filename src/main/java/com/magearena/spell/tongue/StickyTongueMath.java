package com.magearena.spell.tongue;

/**
 * Pure math helpers for Sticky Tongue (S06, spec 05 / 06).
 * Free of Minecraft dependencies for direct JUnit testing.
 */
public final class StickyTongueMath {
	private StickyTongueMath() {
	}

	public static int clampLevel(int rawLevel) {
		return Math.max(1, Math.min(3, rawLevel));
	}

	/** Tongue reach in blocks (spec 05: 15 / 22 / 30). */
	public static double range(int rawLevel, double r1, double r2, double r3) {
		return switch (clampLevel(rawLevel)) {
			case 1 -> Math.max(1.0, r1);
			case 2 -> Math.max(1.0, r2);
			default -> Math.max(1.0, r3);
		};
	}

	/** Whether dropped item pulling and mob disarming are enabled (spec 05: Level II+). */
	public static boolean canPullItemsAndDisarm(int rawLevel) {
		return clampLevel(rawLevel) >= 2;
	}

	/** Whether grappling to solid blocks is enabled (spec 05: Level III). */
	public static boolean canGrappleBlocks(int rawLevel) {
		return clampLevel(rawLevel) >= 3;
	}

	/**
	 * Computes a bounded velocity vector pulling an entity at {@code (tx, ty, tz)} toward {@code (cx, cy, cz)}.
	 */
	public static double[] pullVelocity(
			double tx, double ty, double tz,
			double cx, double cy, double cz,
			double maxSpeed, double lift) {
		double dx = cx - tx;
		double dy = cy - ty;
		double dz = cz - tz;
		double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (dist <= 1.0e-5) {
			return new double[]{0.0, 0.0, 0.0};
		}
		double speed = Math.min(Math.max(0.1, maxSpeed), Math.max(0.25, dist * 0.22));
		double inv = 1.0 / dist;
		return new double[]{
				dx * inv * speed,
				Math.max(lift, dy * inv * speed + lift * 0.4),
				dz * inv * speed
		};
	}

	/**
	 * Computes a bounded swing/grapple velocity pulling the caster at {@code (cx, cy, cz)} toward
	 * a solid anchor block at {@code (ax, ay, az)}.
	 */
	public static double[] grappleVelocity(
			double cx, double cy, double cz,
			double ax, double ay, double az,
			double maxSpeed, double lift) {
		double dx = ax - cx;
		double dy = ay - cy;
		double dz = az - cz;
		double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (dist <= 1.0e-5) {
			return new double[]{0.0, 0.0, 0.0};
		}
		double speed = Math.min(Math.max(0.2, maxSpeed), Math.max(0.45, dist * 0.18));
		double inv = 1.0 / dist;
		return new double[]{
				dx * inv * speed,
				Math.max(lift, dy * inv * speed + lift * 0.5),
				dz * inv * speed
		};
	}
}
