package com.magearena.client.fx;

import com.magearena.config.ConfigManager;
import com.magearena.fx.BookMath;
import com.magearena.fx.FxTier;
import com.magearena.fx.ScreenShakeMath;
import net.minecraft.client.player.LocalPlayer;

/**
 * Client-side radius-based, level-scaled screen-shake service (S03c / spec 04 & AGENTS rule 12).
 * Applies strictly reversible yaw/pitch deltas each frame and returns zero under {@code reduceMotion}.
 */
public final class ScreenShakeService {
	private static long startNanos;
	private static double durationSeconds;
	private static double peakStrengthDeg;
	private static boolean active;

	private static float appliedYawDeg;
	private static float appliedPitchDeg;

	private ScreenShakeService() {
	}

	/** Triggers a shake burst at {@code (x, y, z)} scaled by {@code level} and distance from the player. */
	public static void trigger(LocalPlayer player, int level, double x, double y, double z) {
		if (player == null) {
			return;
		}
		boolean reduceMotion = ConfigManager.get().accessibility.reduceMotion;
		if (reduceMotion) {
			return;
		}
		var fx = ConfigManager.get().fx;
		FxTier tier = FxTier.forLevel(level, fx.particleBudgetLevel1, fx.particleBudgetLevel3);
		double dist = Math.sqrt(player.distanceToSqr(x, y, z));
		double strength = ScreenShakeMath.effectiveStrength(
				tier.shakeStrengthDeg(), dist, tier.shakeRadiusBlocks(), false);
		if (strength <= 1e-4 || tier.shakeDurationSeconds() <= 0.0) {
			return;
		}
		long now = System.nanoTime();
		if (active) {
			double elapsed = (now - startNanos) / 1.0e9;
			double remaining = Math.max(0.0, 1.0 - elapsed / Math.max(1e-4, durationSeconds));
			double currentPeak = peakStrengthDeg * remaining * remaining;
			if (strength < currentPeak) {
				return; // Do not let a tiny shake override a stronger ongoing shake.
			}
		}
		startNanos = now;
		durationSeconds = tier.shakeDurationSeconds();
		peakStrengthDeg = strength;
		active = true;
	}

	/** Triggers a camera shake from a Fire Ball-caused Creeper or TNT explosion. Strictly zero under {@code reduceMotion}. */
	public static void triggerExplosion(LocalPlayer player, float power, double x, double y, double z, double maxRadius) {
		if (player == null) {
			return;
		}
		boolean reduceMotion = ConfigManager.get().accessibility.reduceMotion;
		if (reduceMotion) {
			return;
		}
		double dist = Math.sqrt(player.distanceToSqr(x, y, z));
		double strength = ScreenShakeMath.explosionStrength(power, dist, maxRadius, false);
		if (strength <= 1e-4) {
			return;
		}
		double duration = Math.min(0.85, 0.30 + power * 0.03);
		activate(strength, duration);
	}

	/** Triggers a custom spell camera shake burst (e.g., Fire Ball meteor launch). Strictly zero under {@code reduceMotion}. */
	public static void triggerCustom(LocalPlayer player, double peakDeg, double durationSec,
			double x, double y, double z, double maxRadius) {
		if (player == null || durationSec <= 0.0) {
			return;
		}
		boolean reduceMotion = ConfigManager.get().accessibility.reduceMotion;
		if (reduceMotion) {
			return;
		}
		double dist = Math.sqrt(player.distanceToSqr(x, y, z));
		double strength = ScreenShakeMath.effectiveStrength(peakDeg, dist, maxRadius, false);
		if (strength <= 1e-4) {
			return;
		}
		activate(strength, durationSec);
	}

	private static void activate(double strength, double duration) {
		long now = System.nanoTime();
		if (active) {
			double elapsed = (now - startNanos) / 1.0e9;
			double remaining = Math.max(0.0, 1.0 - elapsed / Math.max(1e-4, durationSeconds));
			double currentPeak = peakStrengthDeg * remaining * remaining;
			if (strength < currentPeak) {
				return;
			}
		}
		startNanos = now;
		durationSeconds = duration;
		peakStrengthDeg = strength;
		active = true;
	}

	/**
	 * Applies this frame's reversible shake perturbation to the local player's view angles.
	 * Called once per frame from {@code SpellBookRenderer} (or client render tick); safely reverts on stop.
	 */
	public static void applyFrame(LocalPlayer player, long nowNanos) {
		if (player == null) {
			appliedYawDeg = 0.0F;
			appliedPitchDeg = 0.0F;
			active = false;
			return;
		}
		boolean reduceMotion = ConfigManager.get().accessibility.reduceMotion;
		float targetYaw = 0.0F;
		float targetPitch = 0.0F;
		if (active && !reduceMotion) {
			double elapsed = (nowNanos - startNanos) / 1.0e9;
			if (elapsed >= durationSeconds) {
				active = false;
			} else {
				double[] sample = ScreenShakeMath.sample(elapsed, durationSeconds, peakStrengthDeg, false);
				targetYaw = (float) sample[0];
				targetPitch = (float) sample[1];
			}
		} else {
			active = false;
		}

		float dy = targetYaw - appliedYawDeg;
		float dp = targetPitch - appliedPitchDeg;
		if (Math.abs(dy) > 1e-4F || Math.abs(dp) > 1e-4F) {
			player.setYRot(player.getYRot() + dy);
			player.setXRot((float) BookMath.clamp(player.getXRot() + dp, -90.0, 90.0));
			appliedYawDeg = targetYaw;
			appliedPitchDeg = targetPitch;
		}
	}

	/** Reverts any pending shake delta and clears state (on disconnect or world leave). */
	public static void reset(LocalPlayer player) {
		if (player != null && (appliedYawDeg != 0.0F || appliedPitchDeg != 0.0F)) {
			player.setYRot(player.getYRot() - appliedYawDeg);
			player.setXRot((float) BookMath.clamp(player.getXRot() - appliedPitchDeg, -90.0, 90.0));
		}
		appliedYawDeg = 0.0F;
		appliedPitchDeg = 0.0F;
		active = false;
		peakStrengthDeg = 0.0;
		durationSeconds = 0.0;
	}
}
