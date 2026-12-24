package com.magearena.spell.wormhole;

/**
 * Pure math helpers for Worm Hole (S06, spec 05 / 06).
 * Free of Minecraft dependencies for direct JUnit verification.
 */
public final class WormHoleMath {
	private WormHoleMath() {
	}

	public static int clampLevel(int rawLevel) {
		return Math.max(1, Math.min(3, rawLevel));
	}

	/** Maximum portal link range in blocks (spec 05: 60 / 120 / 250). */
	public static double range(int rawLevel, double r1, double r2, double r3) {
		return switch (clampLevel(rawLevel)) {
			case 1 -> Math.max(1.0, r1);
			case 2 -> Math.max(1.0, r2);
			default -> Math.max(1.0, r3);
		};
	}

	/** Active portal duration in seconds (spec 05: 25 / 40 / 60). */
	public static double durationSeconds(int rawLevel, double d1, double d2, double d3) {
		return switch (clampLevel(rawLevel)) {
			case 1 -> Math.max(1.0, d1);
			case 2 -> Math.max(1.0, d2);
			default -> Math.max(1.0, d3);
		};
	}

	/** Converts seconds to server ticks (20 tps). */
	public static int secondsToTicks(double seconds) {
		if (seconds <= 0.0) {
			return 0;
		}
		return (int) Math.ceil(seconds * 20.0);
	}

	/**
	 * Whether projectiles may pass through the portal (S06 brief / spec 05 level table:
	 * players and mobs at I+, projectiles at II+).
	 */
	public static boolean allowsProjectiles(int rawLevel) {
		return clampLevel(rawLevel) >= 2;
	}

	/** Whether allies exiting the portal receive a Speed buff (spec 05: Level III). */
	public static boolean grantsAllySpeed(int rawLevel) {
		return clampLevel(rawLevel) >= 3;
	}

	/** Computes effective exit coordinates slightly nudged along {@code dir} so entities do not immediately re-trigger. */
	public static double[] exitPosition(double ex, double ey, double ez, double dx, double dy, double dz, double offset) {
		double lenSq = dx * dx + dy * dy + dz * dz;
		if (lenSq <= 1.0e-8) {
			return new double[]{ex, ey, ez};
		}
		double invLen = 1.0 / Math.sqrt(lenSq);
		return new double[]{ex + dx * invLen * offset, ey, ez + dz * invLen * offset};
	}

	/** Clamps target exit position to stay within {@code maxRange} of entrance position. */
	public static double[] clampToRange(double ax, double ay, double az, double bx, double by, double bz, double maxRange) {
		double dx = bx - ax;
		double dy = by - ay;
		double dz = bz - az;
		double distSq = dx * dx + dy * dy + dz * dz;
		double limit = Math.max(1.0, maxRange);
		if (distSq <= limit * limit) {
			return new double[]{bx, by, bz};
		}
		double scale = limit / Math.sqrt(distSq);
		return new double[]{ax + dx * scale, ay + dy * scale, az + dz * scale};
	}
}
