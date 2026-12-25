package com.magearena.spell.breath;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.LevelMultipliers;
import com.magearena.spell.SpellLevel;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure math helpers for Dragon's Breath (S07, spec 05 / 06).
 * Decoupled from Minecraft classes so JUnit tests can run without game bootstrap.
 */
public final class DragonsBreathMath {
	private static final int TICKS_PER_SECOND = 20;
	/** Interval between client cone FX packets (ticks) for a continuous breathing stream (10 Hz). */
	public static final int CONE_FX_INTERVAL_TICKS = 2;
	/** Visual forward offset from eye position so the cone erupts visibly ahead of the first-person camera. */
	public static final double CONE_FX_FORWARD_OFFSET = 0.65;
	/** Visual downward offset from eye position so the cone originates near the chest/Spell Book height. */
	public static final double CONE_FX_DOWN_OFFSET = 0.25;

	/** Pure sampled cone particle offset + velocity + visual layer flags (no MC imports). */
	public record ConeParticle(
			double ox, double oy, double oz,
			double vx, double vy, double vz,
			boolean outer,
			boolean accent
	) {
	}

	private DragonsBreathMath() {
	}

	/** Cone active duration in ticks for the given spell level. */
	public static int durationTicks(SpellLevel level, MageArenaConfig.DragonsBreath cfg) {
		double seconds = switch (level) {
			case I -> cfg.durationLevel1;
			case II -> cfg.durationLevel2;
			case III -> cfg.durationLevel3;
		};
		return Math.max(1, (int) Math.round(seconds * TICKS_PER_SECOND));
	}

	/** Forward cone reach in blocks for the given spell level. */
	public static double range(SpellLevel level, MageArenaConfig.DragonsBreath cfg) {
		return switch (level) {
			case I -> cfg.rangeLevel1;
			case II -> cfg.rangeLevel2;
			case III -> cfg.rangeLevel3;
		};
	}

	/** Forward cone half-angle in degrees (wider at Level II and III). */
	public static double halfAngleDegrees(SpellLevel level, MageArenaConfig.DragonsBreath cfg) {
		return switch (level) {
			case I -> cfg.coneHalfAngleLevel1;
			case II -> cfg.coneHalfAngleLevel2;
			case III -> cfg.coneHalfAngleLevel3;
		};
	}

	/** Lingering cloud duration in ticks. */
	public static int cloudDurationTicks(MageArenaConfig.DragonsBreath cfg) {
		return Math.max(1, (int) Math.round(cfg.cloudDurationSeconds * TICKS_PER_SECOND));
	}

	/** Lingering cloud radius in blocks for the given spell level. */
	public static double cloudRadius(SpellLevel level, MageArenaConfig.DragonsBreath cfg) {
		return switch (level) {
			case I -> cfg.cloudRadiusLevel1;
			case II -> cfg.cloudRadiusLevel2;
			case III -> cfg.cloudRadiusLevel3;
		};
	}

	/** Whether Level III's lingering cloud deals damage as an active pool. */
	public static boolean cloudDealsDamage(SpellLevel level) {
		return level == SpellLevel.III;
	}

	/** Number of damage pulses fired across the active cone duration. */
	public static int pulseCount(int durationTicks, int tickInterval) {
		int interval = Math.max(1, tickInterval);
		return Math.max(1, (int) Math.ceil((double) durationTicks / interval));
	}

	/**
	 * Damage dealt per cone pulse so the SUM over all pulses equals {@code totalDamage * cappedMult}.
	 * Guarantees Dragon's Breath never applies full damage every tick.
	 */
	public static float damagePerPulse(double baseTotalDamage, SpellLevel level,
			MageArenaConfig.Levels levels, double damageMultiplierCap,
			int durationTicks, int tickInterval) {
		double mult = LevelMultipliers.forLevel(level, levels).damage();
		double cappedMult = Math.max(0.0, Math.min(damageMultiplierCap, mult));
		double total = Math.max(0.0, baseTotalDamage * cappedMult);
		int pulses = pulseCount(durationTicks, tickInterval);
		return (float) (total / pulses);
	}

	/** Damage dealt per pulse inside Level III's lingering damage pool. */
	public static float poolDamagePerPulse(double poolDamagePerSecond, int tickInterval) {
		int interval = Math.max(1, tickInterval);
		double secondsPerPulse = (double) interval / TICKS_PER_SECOND;
		return (float) Math.max(0.0, poolDamagePerSecond * secondsPerPulse);
	}

	/**
	 * Checks whether a target point lies inside a forward-facing cone starting at {@code (ox, oy, oz)}
	 * pointing along {@code (dx, dy, dz)} with reach {@code range} and half-angle {@code halfAngleDeg}.
	 */
	public static boolean coneContains(
			double ox, double oy, double oz,
			double dx, double dy, double dz,
			double tx, double ty, double tz,
			double range, double halfAngleDeg) {
		double dirLen = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (dirLen < 1e-6 || range <= 0.0) {
			return false;
		}
		double vx = tx - ox;
		double vy = ty - oy;
		double vz = tz - oz;
		double distSq = vx * vx + vy * vy + vz * vz;
		if (distSq > range * range) {
			return false;
		}
		if (distSq < 1e-6) {
			return true;
		}
		double dist = Math.sqrt(distSq);
		double dot = (vx * dx + vy * dy + vz * dz) / (dist * dirLen);
		double minCos = Math.cos(Math.toRadians(Math.max(0.0, Math.min(89.0, halfAngleDeg))));
		return dot >= minCos;
	}

	/** Cross-sectional cone radius at {@code distance} blocks ahead for the given half-angle. */
	public static double coneRadiusAt(double distance, double halfAngleDeg) {
		double d = Math.max(0.0, distance);
		double clampedAngle = Math.max(2.0, Math.min(80.0, halfAngleDeg));
		return d * Math.tan(Math.toRadians(clampedAngle));
	}

	/** Computes the visual cone origin shifted slightly forward and below eye height for clear 1P/3P visibility. */
	public static double[] coneFxOrigin(
			double eyeX, double eyeY, double eyeZ,
			double dirX, double dirY, double dirZ,
			double forwardOffset, double downOffset) {
		double len = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
		double fx = len < 1e-6 ? 0.0 : dirX / len;
		double fy = len < 1e-6 ? 0.0 : dirY / len;
		double fz = len < 1e-6 ? 1.0 : dirZ / len;
		return new double[]{
				eyeX + fx * forwardOffset,
				eyeY + fy * forwardOffset - downOffset,
				eyeZ + fz * forwardOffset
		};
	}

	/**
	 * Produces deterministic layered 3D cone samples: an inner rushing core plus expanding outer rings
	 * whose radii scale directly with {@code tan(halfAngleDeg)} so the visual cone matches the hitbox cone
	 * and visibly widens with distance and spell level.
	 */
	public static List<ConeParticle> sampleCone(
			double dirX, double dirY, double dirZ,
			double length, double halfAngleDeg,
			int maxPoints, double phaseRad, boolean reduceMotion) {
		int limit = Math.max(0, maxPoints);
		if (limit == 0 || length <= 0.0) {
			return List.of();
		}
		double len = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
		double fx = len < 1e-6 ? 0.0 : dirX / len;
		double fy = len < 1e-6 ? 0.0 : dirY / len;
		double fz = len < 1e-6 ? 1.0 : dirZ / len;

		// Build orthonormal right (u) and up (v) axes perpendicular to forward (f).
		double refX = Math.abs(fy) > 0.9 ? 1.0 : 0.0;
		double refY = Math.abs(fy) > 0.9 ? 0.0 : 1.0;
		double ux = refY * fz;
		double uy = -refX * fz;
		double uz = refX * fy - refY * fx;
		double uLen = Math.sqrt(ux * ux + uy * uy + uz * uz);
		if (uLen < 1e-6) {
			ux = 1.0;
			uy = 0.0;
			uz = 0.0;
		} else {
			ux /= uLen;
			uy /= uLen;
			uz /= uLen;
		}
		double vx = fy * uz - fz * uy;
		double vy = fz * ux - fx * uz;
		double vz = fx * uy - fy * ux;

		double safeLen = Math.max(1.0, length);
		// Visual outer envelope uses a softened 0.72 factor of tan(halfAngle) so wide II/III cones read clearly as a dense stream.
		double visualAngle = Math.max(8.0, Math.min(60.0, halfAngleDeg * 0.72));
		int slices = reduceMotion ? Math.max(3, Math.min(4, limit / 3)) : Math.max(4, Math.min(6, limit / 4));
		double spin = reduceMotion ? 0.0 : phaseRad;
		double pushSpeed = reduceMotion ? 0.04 : 0.14;

		List<ConeParticle> out = new ArrayList<>(limit);
		for (int s = 0; s < slices && out.size() < limit; s++) {
			double t = slices == 1 ? 0.5 : 0.08 + 0.90 * ((double) s / (slices - 1));
			double along = safeLen * t;
			double ringRadius = coneRadiusAt(along, visualAngle);

			// Inner bright core point along the cone axis so there is never an empty hole down the middle.
			double coreJitterR = reduceMotion ? 0.0 : ringRadius * 0.14;
			double coreAngle = spin * 1.3 + s * 1.7;
			double cx = fx * along + (ux * Math.cos(coreAngle) + vx * Math.sin(coreAngle)) * coreJitterR;
			double cy = fy * along + (uy * Math.cos(coreAngle) + vy * Math.sin(coreAngle)) * coreJitterR;
			double cz = fz * along + (uz * Math.cos(coreAngle) + vz * Math.sin(coreAngle)) * coreJitterR;
			out.add(new ConeParticle(cx, cy, cz, fx * pushSpeed, fy * pushSpeed, fz * pushSpeed, false, false));

			// Outer ring points expanding smoothly along the cone.
			int remainingSlices = slices - s;
			int ringPoints = Math.max(2, (limit - out.size()) / remainingSlices);
			ringPoints = Math.min(ringPoints, limit - out.size());
			double slicePhase = spin + s * 0.65;
			for (int i = 0; i < ringPoints && out.size() < limit; i++) {
				double angle = slicePhase + (2.0 * Math.PI * i / ringPoints);
				double c = Math.cos(angle);
				double sn = Math.sin(angle);
				double rx = ux * c + vx * sn;
				double ry = uy * c + vy * sn;
				double rz = uz * c + vz * sn;
				double rad = (i % 3 == 0) ? ringRadius * 0.62 : ringRadius;
				boolean isOuter = i % 3 != 0;
				boolean isAccent = !reduceMotion && (i % 4 == 0);
				double speedOut = reduceMotion ? 0.01 : 0.035;
				out.add(new ConeParticle(
						fx * along + rx * rad,
						fy * along + ry * rad,
						fz * along + rz * rad,
						fx * pushSpeed + rx * speedOut,
						fy * pushSpeed + ry * speedOut,
						fz * pushSpeed + rz * speedOut,
						isOuter,
						isAccent
				));
			}
		}
		return out;
	}
}
