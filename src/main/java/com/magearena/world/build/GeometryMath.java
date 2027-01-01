package com.magearena.world.build;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure Java deterministic hashing, 2D value noise, symmetry helpers, and shape coordinate generators
 * for procedural structure building. Zero Minecraft imports so unit tests run directly on the JVM.
 */
public final class GeometryMath {
	public record Point3i(int x, int y, int z) {
	}

	private GeometryMath() {
	}

	/** SplitMix64 mixer returning a well-distributed 64-bit hash. */
	public static long mix64(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	public static long hash2(long seed, int x, int z) {
		long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
		return mix64(h);
	}

	public static long hash3(long seed, int x, int y, int z) {
		long h = seed
				^ (x * 0x9E3779B97F4A7C15L)
				^ (y * 0xD6E8FEB86659FD93L)
				^ (z * 0xC2B2AE3D27D4EB4FL);
		return mix64(h);
	}

	/** Deterministic uniform double in [0, 1). */
	public static double hash2Unit(long seed, int x, int z) {
		return (hash2(seed, x, z) >>> 11) * 0x1.0p-53;
	}

	/** Smooth 2D value noise in [0, 1]. */
	public static double valueNoise2D(long seed, double x, double z) {
		int x0 = (int) Math.floor(x);
		int z0 = (int) Math.floor(z);
		double tx = fade(x - x0);
		double tz = fade(z - z0);

		double v00 = hash2Unit(seed, x0, z0);
		double v10 = hash2Unit(seed, x0 + 1, z0);
		double v01 = hash2Unit(seed, x0, z0 + 1);
		double v11 = hash2Unit(seed, x0 + 1, z0 + 1);

		double i0 = lerp(v00, v10, tx);
		double i1 = lerp(v01, v11, tx);
		return lerp(i0, i1, tz);
	}

	/** Fractional Brownian motion 2D value noise normalized to [0, 1]. */
	public static double fbm2D(long seed, double x, double z, int octaves) {
		int safeOctaves = Math.max(1, octaves);
		double sum = 0.0;
		double amp = 0.5;
		double freq = 1.0;
		double norm = 0.0;
		for (int i = 0; i < safeOctaves; i++) {
			sum += amp * valueNoise2D(seed + i * 0x9E3779B97F4A7C15L, x * freq, z * freq);
			norm += amp;
			amp *= 0.5;
			freq *= 2.0;
		}
		return norm > 0.0 ? sum / norm : 0.0;
	}

	private static double fade(double t) {
		return t * t * (3.0 - 2.0 * t);
	}

	private static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}

	/** Generates relative integer coordinates for a solid or hollow sphere centered at (0, 0, 0). */
	public static List<Point3i> sphereOffsets(int radius, boolean hollow) {
		int r = Math.max(0, radius);
		double outerSq = (r + 0.35) * (r + 0.35);
		double innerSq = r > 0 ? Math.max(0.0, (r - 0.85) * (r - 0.85)) : -1.0;
		List<Point3i> out = new ArrayList<>();
		for (int dx = -r; dx <= r; dx++) {
			for (int dy = -r; dy <= r; dy++) {
				for (int dz = -r; dz <= r; dz++) {
					double d2 = dx * dx + dy * dy + dz * dz;
					if (d2 <= outerSq && (!hollow || d2 >= innerSq)) {
						out.add(new Point3i(dx, dy, dz));
					}
				}
			}
		}
		return out;
	}

	/** Generates relative integer coordinates for a vertical solid or hollow cylinder anchored at y=0. */
	public static List<Point3i> cylinderOffsets(int radius, int height, boolean hollow) {
		int r = Math.max(0, radius);
		int h = Math.max(1, height);
		double outerSq = (r + 0.35) * (r + 0.35);
		double innerSq = r > 0 ? Math.max(0.0, (r - 0.85) * (r - 0.85)) : -1.0;
		List<Point3i> out = new ArrayList<>();
		for (int dy = 0; dy < h; dy++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					double d2 = dx * dx + dz * dz;
					if (d2 <= outerSq && (!hollow || d2 >= innerSq)) {
						out.add(new Point3i(dx, dy, dz));
					}
				}
			}
		}
		return out;
	}

	/**
	 * Generates relative integer coordinates for a standing semicircular archway.
	 * When {@code alongZ} is false, the arch spans the X axis and extrudes along Z by {@code depth}.
	 */
	public static List<Point3i> archOffsets(int halfSpan, int depth, int pillarHeight, boolean alongZ) {
		int span = Math.max(1, halfSpan);
		int thick = Math.max(1, depth);
		int leg = Math.max(0, pillarHeight);
		int halfBack = (thick - 1) / 2;
		int halfFront = thick - 1 - halfBack;
		Set<Point3i> out = new LinkedHashSet<>();

		for (int d = -halfBack; d <= halfFront; d++) {
			// Vertical legs up to the springing line.
			for (int y = 0; y <= leg; y++) {
				out.add(alongZ ? new Point3i(d, y, -span) : new Point3i(-span, y, d));
				out.add(alongZ ? new Point3i(d, y, span) : new Point3i(span, y, d));
			}
			// Semicircular crown sampled finely to avoid diagonal gaps.
			int steps = Math.max(16, span * 12);
			for (int i = 0; i <= steps; i++) {
				double angle = Math.PI * i / steps;
				int u = (int) Math.round(Math.cos(angle) * span);
				int v = leg + (int) Math.round(Math.sin(angle) * span);
				out.add(alongZ ? new Point3i(d, v, u) : new Point3i(u, v, d));
			}
		}
		return new ArrayList<>(out);
	}

	/** Generates relative integer coordinates for a rising spiral staircase/helix anchored at y=0. */
	public static List<Point3i> spiralOffsets(double radius, int height, double turns) {
		double r = Math.max(0.5, radius);
		int h = Math.max(1, height);
		int samples = Math.max(h * 8, (int) Math.ceil(Math.abs(turns) * 2.0 * Math.PI * r * 3.0));
		Set<Point3i> out = new LinkedHashSet<>();
		for (int i = 0; i <= samples; i++) {
			double t = samples == 0 ? 0.0 : (double) i / samples;
			double angle = t * turns * 2.0 * Math.PI;
			int x = (int) Math.round(Math.cos(angle) * r);
			int y = (int) Math.round(t * (h - 1));
			int z = (int) Math.round(Math.sin(angle) * r);
			out.add(new Point3i(x, y, z));
		}
		return new ArrayList<>(out);
	}

	public static List<Point3i> mirrorX(List<Point3i> points) {
		Set<Point3i> out = new LinkedHashSet<>();
		for (Point3i p : points) {
			out.add(p);
			out.add(new Point3i(-p.x(), p.y(), p.z()));
		}
		return new ArrayList<>(out);
	}

	public static List<Point3i> mirrorZ(List<Point3i> points) {
		Set<Point3i> out = new LinkedHashSet<>();
		for (Point3i p : points) {
			out.add(p);
			out.add(new Point3i(p.x(), p.y(), -p.z()));
		}
		return new ArrayList<>(out);
	}

	public static List<Point3i> mirror4Way(List<Point3i> points) {
		return mirrorZ(mirrorX(points));
	}
}
