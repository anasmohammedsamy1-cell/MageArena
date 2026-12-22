package com.magearena.fx;

/**
 * Pure radius-based screen-shake math (S03c / spec 04 & AGENTS rule 12).
 * Always returns strictly zero when {@code reduceMotion} is true or outside {@code radiusBlocks}.
 */
public final class ScreenShakeMath {
	private ScreenShakeMath() {
	}

	/** Quadratic distance attenuation in {@code [0, 1]} inside {@code radiusBlocks}, 0 outside. */
	public static double distanceFactor(double distanceBlocks, double radiusBlocks) {
		if (radiusBlocks <= 0.0 || distanceBlocks < 0.0 || distanceBlocks >= radiusBlocks) {
			return 0.0;
		}
		double norm = distanceBlocks / radiusBlocks;
		return (1.0 - norm) * (1.0 - norm);
	}

	/** Effective peak amplitude in degrees after applying distance falloff and {@code reduceMotion}. */
	public static double effectiveStrength(double peakDegrees, double distanceBlocks, double radiusBlocks,
			boolean reduceMotion) {
		if (reduceMotion || peakDegrees <= 0.0) {
			return 0.0;
		}
		return peakDegrees * distanceFactor(distanceBlocks, radiusBlocks);
	}

	/**
	 * Effective screen-shake strength in degrees for a Creeper or TNT explosion of {@code power}
	 * at {@code distanceBlocks}. Strictly zero when {@code reduceMotion} is true or outside {@code maxRadius}.
	 */
	public static double explosionStrength(double power, double distanceBlocks, double maxRadius,
			boolean reduceMotion) {
		if (reduceMotion || power <= 0.0) {
			return 0.0;
		}
		double peak = Math.min(8.0, power * 0.45);
		return peak * distanceFactor(distanceBlocks, maxRadius);
	}

	/**
	 * Decaying shake offset in degrees at {@code elapsedSeconds} inside {@code durationSeconds}.
	 * Returns {@code {yawDeg, pitchDeg, rollDeg}}. Strictly zero under {@code reduceMotion}.
	 */
	public static double[] sample(double elapsedSeconds, double durationSeconds, double strengthDeg,
			boolean reduceMotion) {
		if (reduceMotion || strengthDeg <= 0.0 || durationSeconds <= 0.0
				|| elapsedSeconds < 0.0 || elapsedSeconds >= durationSeconds) {
			return new double[]{0.0, 0.0, 0.0};
		}
		double progress = elapsedSeconds / durationSeconds;
		double env = (1.0 - progress) * (1.0 - progress);
		double t = elapsedSeconds * 42.0;
		double pitch = Math.sin(t) * env * strengthDeg;
		double yaw = Math.cos(t * 1.17 + 0.7) * env * strengthDeg * 0.65;
		double roll = Math.sin(t * 0.85 + 1.3) * env * strengthDeg * 0.5;
		return new double[]{yaw, pitch, roll};
	}
}
