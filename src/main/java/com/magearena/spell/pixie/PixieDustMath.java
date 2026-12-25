package com.magearena.spell.pixie;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;

/**
 * Pure math helpers for Pixie Dust (S07, spec 05 / 06).
 * Decoupled from Minecraft classes so JUnit tests can run without game bootstrap.
 */
public final class PixieDustMath {
	private static final int TICKS_PER_SECOND = 20;
	/**
	 * Vanilla horizontal walking speed (~4.317 blocks/s = 0.21585 blocks/tick) divided by the default
	 * {@code Attributes.MOVEMENT_SPEED} base value (0.1). Multiplying any entity's base movement speed attribute
	 * by this constant yields its true vanilla walking speed baseline in blocks/tick.
	 */
	public static final double VANILLA_WALK_BLOCKS_PER_TICK_PER_ATTR = 2.1585;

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

	/** Whether the spell level grants Level III dual-mode mobility (10 s flight + 3x ground speed). */
	public static boolean grantsMobility(SpellLevel level) {
		return level == SpellLevel.III;
	}

	/** @deprecated Use {@link #grantsMobility(SpellLevel)}. */
	@Deprecated
	public static boolean grantsHover(SpellLevel level) {
		return grantsMobility(level);
	}

	/** Level III dual-mode mobility duration in ticks (default 10.0 s = 200 ticks, independent of legacy maxHoverSeconds). */
	public static int mobilityDurationTicks(MageArenaConfig.PixieDust cfg) {
		return Math.max(1, (int) Math.round(Math.max(0.0, cfg.mobilityDurationSeconds) * TICKS_PER_SECOND));
	}

	/** @deprecated Legacy hover duration helper kept only for backward compatibility. */
	@Deprecated
	public static int hoverDurationTicks(MageArenaConfig.PixieDust cfg) {
		double capped = Math.max(0.0, Math.min(cfg.hoverSeconds, cfg.maxHoverSeconds));
		return Math.max(1, (int) Math.round(capped * TICKS_PER_SECOND));
	}

	/** Trail duration in ticks. */
	public static int trailDurationTicks(MageArenaConfig.PixieDust cfg) {
		return Math.max(1, (int) Math.round(cfg.trailDurationSeconds * TICKS_PER_SECOND));
	}

	/** Safe Slow Falling ticks applied after mobility ends so the caster never takes sudden fall damage. */
	public static int safeFallTicks(MageArenaConfig.PixieDust cfg) {
		return Math.max(1, (int) Math.round(cfg.safeFallSeconds * TICKS_PER_SECOND));
	}

	/** Normalizes a full 3D look vector (including pitch); falls back to +Z if degenerate. */
	public static double[] normalizedLookVector(double dx, double dy, double dz) {
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (len < 1e-6) {
			return new double[]{0.0, 0.0, 1.0};
		}
		return new double[]{dx / len, dy / len, dz / len};
	}

	/** Computes directional flight speed in blocks/tick relative to the player's vanilla base movement speed attribute. */
	public static double flightSpeedBlocksPerTick(double vanillaBaseAttrSpeed, double flightSpeedMultiplier) {
		double baseWalk = Math.max(0.0, vanillaBaseAttrSpeed) * VANILLA_WALK_BLOCKS_PER_TICK_PER_ATTR;
		return baseWalk * Math.max(0.0, flightSpeedMultiplier);
	}

	/**
	 * Computes the exact non-compounding 3D velocity vector for Level III airborne directional flight.
	 * Uses the normalized look vector (including pitch), so diagonals never move faster than axial flight.
	 */
	public static double[] flightVelocity(
			double lookX, double lookY, double lookZ,
			double vanillaBaseAttrSpeed, double flightSpeedMultiplier) {
		double[] dir = normalizedLookVector(lookX, lookY, lookZ);
		double speed = flightSpeedBlocksPerTick(vanillaBaseAttrSpeed, flightSpeedMultiplier);
		return new double[]{dir[0] * speed, dir[1] * speed, dir[2] * speed};
	}

	/**
	 * Computes the {@code ADD_MULTIPLIED_TOTAL} modifier amount on {@code Attributes.MOVEMENT_SPEED} so that
	 * the player's effective ground speed equals {@code targetGroundMultiplier * vanillaBaseAttrSpeed} WITHOUT
	 * accidentally stacking on top of Speed I (1.2x) or other active speed effects.
	 *
	 * <p>Callers must remove the Pixie Dust modifier BEFORE reading {@code currentAttrWithoutOurs}.
	 * Returns {@code 0.0} when already at or above the target multiplier.
	 */
	public static double groundSpeedModifierAmount(
			double vanillaBaseAttrSpeed, double currentAttrWithoutOurs, double targetGroundMultiplier) {
		if (vanillaBaseAttrSpeed <= 1e-6 || currentAttrWithoutOurs <= 1e-6) {
			return 0.0;
		}
		double effectMult = currentAttrWithoutOurs / vanillaBaseAttrSpeed;
		if (effectMult <= 1e-6 || effectMult >= targetGroundMultiplier) {
			return 0.0;
		}
		return (targetGroundMultiplier / effectMult) - 1.0;
	}

	/**
	 * @deprecated Legacy hover velocity clamp kept for backward compatibility.
	 */
	@Deprecated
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

	/** Preserves the player's true pre-ability {@code noGravity} flag even when Pixie Dust is recast mid-flight. */
	public static boolean effectiveOriginalNoGravity(boolean currentEntityNoGravity, Boolean existingSavedFlag) {
		return existingSavedFlag != null ? existingSavedFlag : currentEntityNoGravity;
	}
}
