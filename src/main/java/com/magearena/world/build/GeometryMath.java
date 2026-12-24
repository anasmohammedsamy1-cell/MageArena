package com.magearena.world.build;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure geometry, noise, and symmetry math for procedural structure building.
 * Zero Minecraft dependencies so unit tests can verify every shape deterministically.
 */
public final class GeometryMath {
	public record IntPos(int x, int y, int z) {
	}

	private GeometryMath() {
	}

	public static boolean inSphere(int dx, int dy, int dz, double radius, boolean hollow) {
		double dSq = dx * dx + dy * dy + dz * dz;
		double rSq = radius * radius;
		if (dSq > rSq) {
			return false;
		}
		if (!hollow) {
			return true;
		}
		double inner = Math.max(0.0, radius - 1.15);
		return dSq >= inner * inner;
	}

	public static boolean inCylinder(int dx, int dz, double radius, boolean hollow) {
		double dSq = dx * dx + dz * dz;
		double rSq = radius * radius;
		if (dSq > rSq) {
			return false;
		}
		if (!hollow) {
			return true;
		}
		double inner = Math.max(0.0, radius - 1.15);
		return dSq >= inner * inner;
	}

	/** Semi-circular arch profile in the XY plane (width along X, height along Y). */
	public static boolean inArch(int dx, int dy, int halfSpan, int thickness) {
		if (dy < 0) {
			return false;
		}
		int absX = Math.abs(dx);
		// Vertical pillars below the springline.
		if (dy <= halfSpan / 2) {
			return absX >= Math.max(0, halfSpan - thickness + 1) && absX <= halfSpan;
		}
		// Curved vault above the springline.
		double cy = halfSpan / 2.0;
		double dist = Math.hypot(dx, dy - cy);
		return dist <= halfSpan && dist >= Math.max(0.0, halfSpan - thickness);
	}

	/** Generates integer points along a helical/spiral path around the origin. */
	public static List<IntPos> spiralPoints(double radius, int height, double turns) {
		List<IntPos> out = new ArrayList<>();
		int steps = Math.max(height * 4, (int) Math.ceil(turns * 2.0 * Math.PI * Math.max(1.0, radius) * 2.0));
		for (int i = 0; i <= steps; i++) {
			double t = (double) i / steps;
			double angle = t * turns * 2.0 * Math.PI;
			int x = (int) Math.round(Math.cos(angle) * radius);
			int z = (int) Math.round(Math.sin(angle) * radius);
			int y = (int) Math.round(t * height);
			IntPos p = new IntPos(x, y, z);
			if (out.isEmpty() || !out.get(out.size() - 1).equals(p)) {
				out.add(p);
			}
		}
		return out;
	}

	/** Smooth deterministic 2D value noise in [0, 1]. */
	public static double valueNoise2d(long seed, double x, double z, double scale) {
		double sx = x / Math.max(0.001, scale);
		double sz = z / Math.max(0.001, scale);
		int x0 = (int) Math.floor(sx);
		int z0 = (int) Math.floor(sz);
		double fx = smoothstep(sx - x0);
		double fz = smoothstep(sz - z0);

		double v00 = hash01(seed, x0, z0);
		double v10 = hash01(seed, x0 + 1, z0);
		double v01 = hash01(seed, x0, z0 + 1);
		double v11 = hash01(seed, x0 + 1, z0 + 1);

		double ix0 = v00 + (v10 - v00) * fx;
		double ix1 = v01 + (v11 - v01) * fx;
		return ix0 + (ix1 - ix0) * fz;
	}

	/** Mirrors relative points across X, Z, or both (4-way symmetry). */
	public static List<IntPos> mirror(List<IntPos> src, boolean mirrorX, boolean mirrorZ) {
		List<IntPos> out = new ArrayList<>(src.size() * (mirrorX ? 2 : 1) * (mirrorZ ? 2 : 1));
		for (IntPos p : src) {
			out.add(p);
			if (mirrorX && p.x() != 0) {
				out.add(new IntPos(-p.x(), p.y(), p.z()));
			}
			if (mirrorZ && p.z() != 0) {
				out.add(new IntPos(p.x(), p.y(), -p.z()));
			}
			if (mirrorX && mirrorZ && p.x() != 0 && p.z() != 0) {
				out.add(new IntPos(-p.x(), p.y(), -p.z()));
			}
		}
		return out;
	}

	private static double smoothstep(double t) {
		return t * t * (3.0 - 2.0 * t);
	}

	private static double hash01(long seed, int x, int z) {
		long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xBF58476D1CE4E5B9L);
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h = h ^ (h >>> 31);
		return (h & 0xFFFFFFL) / (double) 0x1000000L;
	}
}
