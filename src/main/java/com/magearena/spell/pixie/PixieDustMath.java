package com.magearena.spell.pixie;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;

/**
 * Pure math helpers for Pixie Dust (S07, spec 05 / 06).
 * Decoupled from Minecraft classes so JUnit tests can run without game bootstrap.
 */
public final class PixieDustMath {
	private static final int TICKS_PER_SECOND = 20;

	private PixieDustMath() {
	}

	/** Speed I + Slow Falling duration in ticks for the given spell level. */
	public static int buffDurationTicks(SpellLevel level, MageArenaConfig.PixieDust cfg) {
		double seconds = switch (level) {
			case I -> cfg.buffSecondsLevel1;
			case II -> cfg.buffSecondsLevel2;
			case III -> cfg.buffSecondsLevel3;
		};
		return Math.max(1, (int) Math.round(seconds * TICKS_PER_SECOND));
	}

	/** Blindness duration applied to nearby hostile mobs (ticks). */
	public static int blindDurationTicks(MageArenaConfig.PixieDust cfg) {
		return Math.max(0, (int) Math.round(cfg.blindSeconds * TICKS_PER_SECOND));
	}

	/** Whether the spell level produces a healing ally trail (II and III). */
	public static boolean hasHealingTrail(SpellLevel level) {
		return level == SpellLevel.II || level == SpellLevel.III;
	}

	/** Whether the spell level grants controlled hover (III only). */
	public static boolean grantsHover(SpellLevel level) {
		return level == SpellLevel.III;
	}

	/** Hover duration in ticks, strictly clamped to {@code maxHoverSeconds} (anti-exploit). */
	public static int hoverDurationTicks(MageArenaConfig.PixieDust cfg) {
		double capped = Math.max(0.0, Math.min(cfg.hoverSeconds, cfg.maxHoverSeconds));
		return Math.max(1, (int) Math.round(capped * TICKS_PER_SECOND));
	}

	/** Trail duration in ticks. */
	public static int trailDurationTicks(MageArenaConfig.PixieDust cfg) {
		return Math.max(1, (int) Math.round(cfg.trailDurationSeconds * TICKS_PER_SECOND));
	}

	/** Safe Slow Falling ticks applied after hover ends so the caster never takes sudden fall damage. */
	public static int safeFallTicks(MageArenaConfig.PixieDust cfg) {
		return Math.max(1, (int) Math.round(cfg.safeFallSeconds * TICKS_PER_SECOND));
	}

	/**
	 * Clamps horizontal velocity components to {@code maxHorizontalSpeed} while preventing flight speed exploits,
	 * and caps vertical velocity to a gentle hover range.
	 */
	public static double[] clampHoverVelocity(double vx, double vy, double vz,
			double maxHorizontalSpeed, double maxUpwardSpeed) {
		double hMax = Math.max(0.0, maxHorizontalSpeed);
		double uMax = Math.max(0.0, maxUpwardSpeed);
		double hLen = Math.sqrt(vx * vx + vz * vz);
		double outX = vx;
		double outZ = vz;
		if (hLen > hMax && hLen > 1e-6) {
			double scale = hMax / hLen;
			outX *= scale;
			outZ *= scale;
		}
		double outY = Math.max(-uMax, Math.min(uMax, vy));
		return new double[]{outX, outY, outZ};
	}

	/** Preserves the player's true pre-hover {@code noGravity} flag even when Pixie Dust is recast mid-hover. */
	public static boolean effectiveOriginalNoGravity(boolean currentEntityNoGravity, Boolean existingSavedFlag) {
		return existingSavedFlag != null ? existingSavedFlag : currentEntityNoGravity;
	}
}
