package com.magearena.fx;

/** Pure maths for the Spell Book motion (spec 04). Kept free of game types so it can be unit tested. */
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
}
