package com.magearena.fx;

/**
 * Hand spin for the Spell Book (round 11). Pure math, no game types, so it can be unit-tested.
 * The phase is seconds from the monotonic client clock (System.nanoTime). Zero per-call allocation.
 * Proposals (the user tunes them): mode 0 oscillates back and forth, mode 1 turns continuously.
 */
public final class BookSpin {
	/** Axis index: 0 = X, 1 = Y (perpendicular to the book cover, the default), 2 = Z. */
	public static final int AXIS_X = 0;
	public static final int AXIS_Y = 1;
	public static final int AXIS_Z = 2;

	private BookSpin() {
	}

	/**
	 * Spin angle in degrees at {@code seconds}.
	 * Oscillation (continuous = false): the angle is 0 at phase 0 and stays within +-amplitude. The sine version
	 * is sin(2*pi*u). The smoothstep version eases each quarter-cycle with smoothstep, so speed is 0 at every
	 * turning point and at the zero crossings. u is the phase within one period.
	 * Continuous (continuous = true): a steady turn, 360 degrees per period. The ease is not used here.
	 * Amplitude and period are clamped by the caller.
	 */
	public static double angleDegrees(double seconds, boolean continuous, double amplitudeDegrees,
			double periodSeconds, boolean smoothstep) {
		if (periodSeconds <= 0.0) {
			return 0.0;
		}
		double t = seconds / periodSeconds;
		double u = t - Math.floor(t);
		if (continuous) {
			return 360.0 * u;
		}
		double v = smoothstep ? smoothOscillation(u) : Math.sin(2.0 * Math.PI * u);
		return amplitudeDegrees * v;
	}

	/** Oscillation in [-1, 1] over one period: 0 at u=0, +1 at 0.25, 0 at 0.5, -1 at 0.75, 0 at 1. Eased. */
	static double smoothOscillation(double u) {
		if (u < 0.25) {
			return smoothstep(4.0 * u);
		}
		if (u < 0.5) {
			return 1.0 - smoothstep(4.0 * (u - 0.25));
		}
		if (u < 0.75) {
			return -smoothstep(4.0 * (u - 0.5));
		}
		return -1.0 + smoothstep(4.0 * (u - 0.75));
	}

	private static double smoothstep(double x) {
		return x * x * (3.0 - 2.0 * x);
	}
}
