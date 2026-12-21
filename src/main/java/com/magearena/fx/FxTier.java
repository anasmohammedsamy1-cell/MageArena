package com.magearena.fx;

/**
 * Per-level FX tier parameters (S03c / spec 04):
 * <ul>
 *   <li>Level I: base look, no screen shake, single ring / compact emitter.</li>
 *   <li>Level II: extra ring, light shake, more particles.</li>
 *   <li>Level III: bigger rings, stronger glow, stronger shake, widest area.</li>
 * </ul>
 * Particle budget comes directly from config ({@code fx.particleBudgetLevel1}, {@code fx.particleBudgetLevel3}).
 */
public record FxTier(
		int level,
		int particleBudget,
		int ringCount,
		double ringRadius,
		double glowScale,
		double shakeStrengthDeg,
		double shakeRadiusBlocks,
		double shakeDurationSeconds,
		int castParticleMultiplier,
		int trailParticlesPerStep,
		int hitPuffParticles
) {
	public static FxTier forLevel(int rawLevel, int budgetLevel1, int budgetLevel3) {
		int level = Math.max(1, Math.min(3, rawLevel));
		int b1 = Math.max(10, budgetLevel1);
		int b3 = Math.max(b1, budgetLevel3);
		int b2 = (b1 + b3) / 2;

		return switch (level) {
			case 1 -> new FxTier(1, b1, 1, 0.45, 1.0, 0.0, 0.0, 0.0, 1, 1, 6);
			case 2 -> new FxTier(2, b2, 2, 0.72, 1.25, 0.55, 10.0, 0.16, 2, 2, 9);
			default -> new FxTier(3, b3, 3, 1.05, 1.65, 1.25, 16.0, 0.24, 3, 3, 12);
		};
	}
}
