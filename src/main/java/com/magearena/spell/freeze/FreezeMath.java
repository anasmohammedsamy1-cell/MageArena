package com.magearena.spell.freeze;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure math helpers for the Freeze spell (S06, spec 05 / 06).
 * Free of Minecraft dependencies so JUnit tests can verify every level and cage offset deterministically.
 */
public final class FreezeMath {
	private FreezeMath() {
	}

	/** Clamps raw spell level into [1, 3]. */
	public static int clampLevel(int rawLevel) {
		return Math.max(1, Math.min(3, rawLevel));
	}

	/** Freeze duration in seconds for the given spell level (spec 05: 4 / 5 / 6 s). */
	public static double durationSeconds(int rawLevel, double l1, double l2, double l3) {
		return switch (clampLevel(rawLevel)) {
			case 1 -> Math.max(0.0, l1);
			case 2 -> Math.max(0.0, l2);
			default -> Math.max(0.0, l3);
		};
	}

	/** Converts seconds to server ticks (20 tps), rounding up so short durations never truncate to 0. */
	public static int secondsToTicks(double seconds) {
		if (seconds <= 0.0) {
			return 0;
		}
		return (int) Math.ceil(seconds * 20.0);
	}

	/** Pulse / frost nova radius in blocks (spec 05: 0 single at I, 3 at II, 6 at III). */
	public static double radius(int rawLevel, double r2, double r3) {
		return switch (clampLevel(rawLevel)) {
			case 1 -> 0.0;
			case 2 -> Math.max(0.0, r2);
			default -> Math.max(0.0, r3);
		};
	}

	/** Computes scaled Freeze damage capped at {@code damageMultiplierCap}. */
	public static double damage(double baseDamage, double levelMultiplier, double damageMultiplierCap) {
		double cap = Math.max(1.0, damageMultiplierCap);
		double effMult = Math.min(Math.max(0.0, levelMultiplier), cap);
		return Math.max(0.0, baseDamage * effMult);
	}

	/**
	 * Relative integer offsets {@code [dx, dy, dz]} forming a hollow temporary ice cage shell
	 * strictly around a target hitbox occupying {@code width x height}.
	 * Only offsets outside the core body interior are emitted (so solid center blocks aren't overwritten).
	 */
	public static List<int[]> cageShellOffsets(double width, double height) {
		int halfX = Math.max(1, (int) Math.ceil(width * 0.5));
		int topY = Math.max(2, (int) Math.ceil(height));
		List<int[]> offsets = new ArrayList<>();
		for (int dy = 0; dy <= topY; dy++) {
			boolean cap = (dy == topY);
			for (int dx = -halfX; dx <= halfX; dx++) {
				for (int dz = -halfX; dz <= halfX; dz++) {
					boolean onWall = Math.abs(dx) == halfX || Math.abs(dz) == halfX;
					if (cap || onWall) {
						offsets.add(new int[]{dx, dy, dz});
					}
				}
			}
		}
		return offsets;
	}

	/**
	 * Relative integer offsets {@code [dx, dy, dz]} scanned for adjacent water around a frozen target
	 * (feet level and one block below, within Chebyshev radius 2).
	 */
	public static List<int[]> adjacentWaterOffsets(int radius) {
		int r = Math.max(1, radius);
		List<int[]> offsets = new ArrayList<>();
		int rSq = r * r;
		for (int dy = -1; dy <= 0; dy++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (dx * dx + dz * dz <= rSq) {
						offsets.add(new int[]{dx, dy, dz});
					}
				}
			}
		}
		return offsets;
	}

	/**
	 * Closest point distance squared from a sphere/point {@code p} to the ray segment {@code [a, b]}.
	 */
	public static double distanceSqPointToSegment(
			double px, double py, double pz,
			double ax, double ay, double az,
			double bx, double by, double bz) {
		double abx = bx - ax;
		double aby = by - ay;
		double abz = bz - az;
		double abLenSq = abx * abx + aby * aby + abz * abz;
		if (abLenSq <= 1.0e-12) {
			double dx = px - ax;
			double dy = py - ay;
			double dz = pz - az;
			return dx * dx + dy * dy + dz * dz;
		}
		double t = ((px - ax) * abx + (py - ay) * aby + (pz - az) * abz) / abLenSq;
		t = Math.max(0.0, Math.min(1.0, t));
		double cx = ax + abx * t;
		double cy = ay + aby * t;
		double cz = az + abz * t;
		double dx = px - cx;
		double dy = py - cy;
		double dz = pz - cz;
		return dx * dx + dy * dy + dz * dz;
	}
}
