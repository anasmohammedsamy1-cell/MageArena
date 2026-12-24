package com.magearena.world.build;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure geometry and noise math for procedural structure generation.
 * Has zero Minecraft dependencies so it is directly testable with JUnit.
 */
public final class GeometryMath {
	public record Point(int x, int y, int z) {
	}

	private GeometryMath() {
	}

	/** Generates integer offsets for a solid or hollow sphere centered at (0,0,0). */
	public static List<Point> sphereOffsets(int radius, boolean hollow) {
		List<Point> out = new ArrayList<>();
		int r = Math.max(0, radius);
		double rSq = r * r;
		double innerSq = Math.max(0, r - 1) * Math.max(0, r - 1);
		for (int x = -r; x <= r; x++) {
			for (int y = -r; y <= r; y++) {
				for (int z = -r; z <= r; z++) {
					double dSq = x * x + y * y + z * z;
					if (dSq <= rSq && (!hollow || dSq >= innerSq)) {
						out.add(new Point(x, y, z));
					}
				}
			}
		}
		return out;
	}

	/** Generates integer offsets for a vertical cylinder starting at y=0 up to y=height-1. */
	public static List<Point> cylinderOffsets(int radius, int height, boolean hollow) {
		List<Point> out = new ArrayList<>();
		int r = Math.max(0, radius);
		int h = Math.max(0, height);
		double rSq = r * r;
		double innerSq = Math.max(0, r - 1) * Math.max(0, r - 1);
		for (int y = 0; y < h; y++) {
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					double dSq = x * x + z * z;
					if (dSq <= rSq && (!hollow || dSq >= innerSq)) {
						out.add(new Point(x, y, z));
					}
				}
			}
		}
		return out;
	}

	/** Generates integer offsets for an arch spanning X with given inner width, depth along Z, and ring thickness. */
	public static List<Point> archOffsets(int width, int depth, int thickness, boolean filled) {
		List<Point> out = new ArrayList<>();
		int halfW = Math.max(1, width / 2);
		int t = Math.max(1, thickness);
		int d = Math.max(1, depth);
		int legHeight = Math.max(2, halfW);
		int outerR = halfW + t;
		int halfD = d / 2;

		for (int z = -halfD; z < -halfD + d; z++) {
			// Vertical side pillars up to springline.
			for (int y = 0; y < legHeight; y++) {
				for (int x = -outerR; x <= outerR; x++) {
					int ax = Math.abs(x);
					if (filled || ax >= halfW) {
						out.add(new Point(x, y, z));
					}
				}
			}
			// Semicircular upper curve.
			for (int y = 0; y <= outerR; y++) {
				for (int x = -outerR; x <= outerR; x++) {
					double dist = Math.sqrt(x * x + y * y);
					if (dist <= outerR && (filled || dist >= halfW)) {
						out.add(new Point(x, legHeight + y, z));
					}
				}
			}
		}
		return out;
	}

	/** Generates integer offsets for a vertical spiral around (0, y, 0). */
	public static List<Point> spiralOffsets(double radius, int height, double turns) {
		Set<Point> unique = new LinkedHashSet<>();
		int h = Math.max(1, height);
		int steps = Math.max(h * 8, (int) Math.ceil(Math.abs(turns) * 32.0));
		for (int i = 0; i <= steps; i++) {
			double t = i / (double) steps;
			double angle = t * turns * Math.PI * 2.0;
			int x = (int) Math.round(Math.cos(angle) * radius);
			int z = (int) Math.round(Math.sin(angle) * radius);
			int y = (int) Math.round(t * (h - 1));
			unique.add(new Point(x, y, z));
		}
		return new ArrayList<>(unique);
	}

	/** Deterministic smooth 2D value noise returning a value in [0.0, 1.0]. */
	public static double valueNoise2D(long seed, double x, double z) {
		int x0 = (int) Math.floor(x);
		int z0 = (int) Math.floor(z);
		double fx = x - x0;
		double fz = z - z0;
		double sx = fx * fx * (3.0 - 2.0 * fx);
		double sz = fz * fz * (3.0 - 2.0 * fz);

		double n00 = hash2D(seed, x0, z0);
		double n10 = hash2D(seed, x0 + 1, z0);
		double n01 = hash2D(seed, x0, z0 + 1);
		double n11 = hash2D(seed, x0 + 1, z0 + 1);

		double ix0 = n00 + (n10 - n00) * sx;
		double ix1 = n01 + (n11 - n01) * sx;
		return ix0 + (ix1 - ix0) * sz;
	}

	private static double hash2D(long seed, int x, int z) {
		long h = seed;
		h ^= x * 0x9E37_79B9_7F4A_7C15L;
		h ^= z * 0xBF58_476D_1CE4_E5B9L;
		h = (h ^ (h >>> 30)) * 0x94D0_49BB_1331_11EBL;
		h = h ^ (h >>> 27);
		return (h & 0xFFFF_FFFFL) / (double) 0x1_0000_0000L;
	}

	public static List<Point> mirrorX(Point p) {
		if (p.x() == 0) {
			return List.of(p);
		}
		return List.of(p, new Point(-p.x(), p.y(), p.z()));
	}

	public static List<Point> mirrorZ(Point p) {
		if (p.z() == 0) {
			return List.of(p);
		}
		return List.of(p, new Point(p.x(), p.y(), -p.z()));
	}

	public static List<Point> mirror4Way(Point p) {
		Set<Point> out = new LinkedHashSet<>();
		out.add(p);
		out.add(new Point(-p.x(), p.y(), p.z()));
		out.add(new Point(p.x(), p.y(), -p.z()));
		out.add(new Point(-p.x(), p.y(), -p.z()));
		return new ArrayList<>(out);
	}
}
