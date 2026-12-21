package com.magearena.fx;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure deterministic geometry emitters for S03c spell VFX (no Minecraft classes, JUnit tested).
 * All methods return lists of relative offset vectors {@code [dx, dy, dz]}.
 */
public final class FxEmitters {
	private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));

	private FxEmitters() {
	}

	/**
	 * Points evenly distributed around a circle of {@code radius} perpendicular to {@code (nx, ny, nz)}.
	 * Pass {@code (0, 1, 0)} for a flat horizontal ring.
	 */
	public static List<double[]> ring(double radius, int count, double nx, double ny, double nz, double phaseRad) {
		int n = Math.max(0, count);
		List<double[]> out = new ArrayList<>(n);
		if (n == 0 || radius <= 0.0) {
			return out;
		}
		double[][] basis = orthonormalBasis(nx, ny, nz);
		double[] u = basis[0];
		double[] v = basis[1];
		for (int i = 0; i < n; i++) {
			double angle = phaseRad + (2.0 * Math.PI * i / n);
			double c = Math.cos(angle) * radius;
			double s = Math.sin(angle) * radius;
			out.add(new double[]{
					u[0] * c + v[0] * s,
					u[1] * c + v[1] * s,
					u[2] * c + v[2] * s
			});
		}
		return out;
	}

	/**
	 * Points along a helix extending {@code length} blocks along {@code (dirX, dirY, dirZ)}.
	 */
	public static List<double[]> helix(double radius, double length, double turns, int count,
			double dirX, double dirY, double dirZ, double phaseRad) {
		int n = Math.max(0, count);
		List<double[]> out = new ArrayList<>(n);
		if (n == 0) {
			return out;
		}
		double[] f = normalize(dirX, dirY, dirZ, 0.0, 0.0, 1.0);
		double[][] basis = orthonormalBasis(f[0], f[1], f[2]);
		double[] u = basis[0];
		double[] v = basis[1];
		for (int i = 0; i < n; i++) {
			double t = n == 1 ? 0.0 : (double) i / (n - 1);
			double along = t * length;
			double angle = phaseRad + t * turns * 2.0 * Math.PI;
			double c = Math.cos(angle) * radius;
			double s = Math.sin(angle) * radius;
			out.add(new double[]{
					f[0] * along + u[0] * c + v[0] * s,
					f[1] * along + u[1] * c + v[1] * s,
					f[2] * along + u[2] * c + v[2] * s
			});
		}
		return out;
	}

	/**
	 * Evenly distributed points on a sphere surface (Fibonacci lattice).
	 */
	public static List<double[]> sphere(double radius, int count) {
		int n = Math.max(0, count);
		List<double[]> out = new ArrayList<>(n);
		if (n == 0 || radius <= 0.0) {
			return out;
		}
		if (n == 1) {
			out.add(new double[]{0.0, radius, 0.0});
			return out;
		}
		for (int i = 0; i < n; i++) {
			double y = 1.0 - (2.0 * i) / (n - 1);
			double r = Math.sqrt(Math.max(0.0, 1.0 - y * y));
			double theta = GOLDEN_ANGLE * i;
			out.add(new double[]{
					Math.cos(theta) * r * radius,
					y * radius,
					Math.sin(theta) * r * radius
			});
		}
		return out;
	}

	/**
	 * Spec 04 Magic Missile cast signature: three evenly spaced glows around the floating book.
	 */
	public static List<double[]> tripleGlow(double radius, double phaseRad) {
		return ring(radius, 3, 0.0, 1.0, 0.0, phaseRad);
	}

	private static double[] normalize(double x, double y, double z, double fx, double fy, double fz) {
		double len = Math.sqrt(x * x + y * y + z * z);
		if (len < 1e-8) {
			return new double[]{fx, fy, fz};
		}
		return new double[]{x / len, y / len, z / len};
	}

	private static double[][] orthonormalBasis(double nx, double ny, double nz) {
		double[] n = normalize(nx, ny, nz, 0.0, 1.0, 0.0);
		double[] ref = Math.abs(n[1]) > 0.9 ? new double[]{1.0, 0.0, 0.0} : new double[]{0.0, 1.0, 0.0};
		double[] u = normalize(
				ref[1] * n[2] - ref[2] * n[1],
				ref[2] * n[0] - ref[0] * n[2],
				ref[0] * n[1] - ref[1] * n[0],
				1.0, 0.0, 0.0);
		double[] v = new double[]{
				n[1] * u[2] - n[2] * u[1],
				n[2] * u[0] - n[0] * u[2],
				n[0] * u[1] - n[1] * u[0]
		};
		return new double[][]{u, v};
	}
}
