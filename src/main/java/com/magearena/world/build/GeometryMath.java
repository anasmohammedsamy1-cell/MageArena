package com.magearena.world.build;

/**
 * Pure geometry and noise utilities for procedural structure builders.
 * Zero Minecraft imports so it can be unit-tested directly with JUnit.
 */
public final class GeometryMath {
	private GeometryMath() {
	}

	public static boolean inSphere(int dx, int dy, int dz, int radius, boolean hollow) {
		if (radius < 0) {
			return false;
		}
		int d2 = dx * dx + dy * dy + dz * dz;
		int r2 = radius * radius;
		if (d2 > r2) {
			return false;
		}
		if (!hollow) {
			return true;
		}
		int inner = Math.max(0, radius - 1);
		return d2 >= inner * inner;
	}

	public static boolean inCylinder(int dx, int dz, int radius, boolean hollow) {
		if (radius < 0) {
			return false;
		}
		int d2 = dx * dx + dz * dz;
		int r2 = radius * radius;
		if (d2 > r2) {
			return false;
		}
		if (!hollow) {
			return true;
		}
		int inner = Math.max(0, radius - 1);
		return d2 >= inner * inner;
	}

	public static boolean inArchRing(int u, int dy, int halfSpan, int thickness) {
		if (dy < 0 || halfSpan < 1 || thickness < 1) {
			return false;
		}
		double outer = halfSpan;
		double inner = Math.max(0.0, halfSpan - thickness);
		double d = Math.hypot(u, dy);
		return d <= outer + 0.35 && d >= inner - 0.15;
	}

	/** Deterministic 2D value noise in [0, 1]. */
	public static double valueNoise2D(long seed, double x, double z, double scale) {
		double sx = x / Math.max(1e-6, scale);
		double sz = z / Math.max(1e-6, scale);
		int x0 = (int) Math.floor(sx);
		int z0 = (int) Math.floor(sz);
		double fx = smoothstep(sx - x0);
		double fz = smoothstep(sz - z0);
		double v00 = hash01(seed, x0, z0);
		double v10 = hash01(seed, x0 + 1, z0);
		double v01 = hash01(seed, x0, z0 + 1);
		double v11 = hash01(seed, x0 + 1, z0 + 1);
		double ix0 = lerp(v00, v10, fx);
		double ix1 = lerp(v01, v11, fx);
		return lerp(ix0, ix1, fz);
	}

	private static double smoothstep(double t) {
		return t * t * (3.0 - 2.0 * t);
	}

	private static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}

	private static double hash01(long seed, int x, int z) {
		long h = seed ^ (x * 0x9E37_79B9_7F4A_7C15L) ^ (z * 0xC2B2_AE3D_27D4_EB4FL);
		h = (h ^ (h >>> 30)) * 0xBF58_476D_1CE4_E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D0_49BB_1331_11EBL;
		h ^= (h >>> 31);
		return (h >>> 11) * 0x1.0p-53;
	}
}
