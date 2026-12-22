package com.magearena.fx;

/** Pure maths for the Spell Book motion and world-space release offset (spec 04). Kept free of game types so it can be unit tested. */
public final class BookMath {
	private BookMath() {
	}

	/** Sine bob: 0 at t=0, rises to amplitude a quarter period later. A non-positive period gives no bob. */
	public static double bobOffset(double seconds, double amplitude, double periodSeconds) {
		if (periodSeconds <= 0.0) {
			return 0.0;
		}
		return amplitude * Math.sin(2.0 * Math.PI * seconds / periodSeconds);
	}

	public static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}

	/**
	 * Smooth asymptotic soft limit: nearly linear near zero and smoothly approaches +/-max without snapping.
	 * Returns 0 when {@code max <= 0}.
	 */
	public static double softClamp(double value, double max) {
		if (max <= 0.0 || !Double.isFinite(max)) {
			return 0.0;
		}
		if (!Double.isFinite(value)) {
			return 0.0;
		}
		return max * Math.tanh(value / max);
	}

	/**
	 * World-space offset from the player's eye position to the floating Spell Book, given player yaw in degrees
	 * (Minecraft convention: yaw 0 looks along +Z, yaw 90 looks along -X) and the tuned fx.book offsets.
	 * Forward points in front of the player, right points to the player's right, and up is hover - down.
	 * Returns a 3-element double array {dx, dy, dz}.
	 */
	public static double[] bookWorldOffset(float yawDegrees, double forward, double right, double down, double hover) {
		double rad = Math.toRadians(yawDegrees);
		double sin = Math.sin(rad);
		double cos = Math.cos(rad);
		// Look horizontal unit vector (yaw 0 -> (0, +1); yaw 90 -> (-1, 0)).
		double fx = -sin;
		double fz = cos;
		// Right horizontal unit vector (cross(forward, up(0,1,0)) = (-fz, fx)).
		double rx = -fz;
		double rz = fx;
		double dx = fx * forward + rx * right;
		double dy = hover - down;
		double dz = fz * forward + rz * right;
		return new double[]{dx, dy, dz};
	}
}
