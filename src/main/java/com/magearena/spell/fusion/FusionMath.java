package com.magearena.spell.fusion;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.LevelMultipliers;
import com.magearena.spell.SpellBalance;
import com.magearena.spell.SpellLevel;

import java.util.List;
import java.util.UUID;

/**
 * Pure Java math and deterministic pairing logic for S10 Co-op Fusion (spec 07 / 02.3).
 *
 * <p>No {@code net.minecraft} imports so every pairing edge case, cap, multiplier, and orbit
 * calculation can be verified directly with JUnit.
 */
public final class FusionMath {
	public static final int MIN_EFFECTIVE_LEVEL = 1;
	public static final int MAX_EFFECTIVE_LEVEL = 6;

	/** Immutable snapshot of a pending cast used by deterministic partner selection. */
	public record PairingCandidate(
			long sequenceId,
			UUID casterId,
			String dimensionId,
			String spellId,
			int level,
			double x,
			double y,
			double z,
			long castTick,
			long expiresAtTick
	) {
		public double distanceSqTo(double ox, double oy, double oz) {
			double dx = x - ox;
			double dy = y - oy;
			double dz = z - oz;
			return dx * dx + dy * dy + dz * dz;
		}
	}

	private FusionMath() {
	}

	/** Sum of both casters' spell levels, clamped to {@code [1, min(6, maxEffectiveLevel)]}. */
	public static int effectiveLevel(int levelA, int levelB, int maxEffectiveLevel) {
		int cap = Math.max(3, Math.min(MAX_EFFECTIVE_LEVEL, maxEffectiveLevel));
		int sum = Math.max(MIN_EFFECTIVE_LEVEL, levelA) + Math.max(MIN_EFFECTIVE_LEVEL, levelB);
		return Math.max(MIN_EFFECTIVE_LEVEL, Math.min(cap, sum));
	}

	/** Number of extra interlocking rings rendered above Level III (IV=1, V=2, VI=3). */
	public static int extraRingsAboveLevel3(int effectiveLevel) {
		return Math.max(0, effectiveLevel - 3);
	}

	/** Inclusive time-window check between two cast server ticks. */
	public static boolean isWithinWindow(long castTickA, long castTickB, int windowTicks) {
		if (windowTicks < 0) {
			return false;
		}
		return Math.abs(castTickA - castTickB) <= windowTicks;
	}

	/** Inclusive Euclidean distance check (exact 2.0-block boundary succeeds). */
	public static boolean isWithinDistance(double x1, double y1, double z1,
			double x2, double y2, double z2, double maxDistanceBlocks) {
		if (maxDistanceBlocks < 0.0 || Double.isNaN(maxDistanceBlocks)) {
			return false;
		}
		double dx = x1 - x2;
		double dy = y1 - y2;
		double dz = z1 - z2;
		double distSq = dx * dx + dy * dy + dz * dz;
		return distSq <= (maxDistanceBlocks * maxDistanceBlocks) + 1.0e-9;
	}

	/**
	 * Damage multiplier for effective levels I–VI.
	 * Levels I–III delegate directly to {@link LevelMultipliers#forLevel}; levels IV–VI use
	 * {@link MageArenaConfig.Fusion} ({@code 2.5 / 3.0 / 3.5}), strictly capped at {@code min(4.0, cap)}.
	 */
	public static double damageMultiplier(int effectiveLevel, MageArenaConfig.Fusion fusion,
			MageArenaConfig.Levels levels, double damageCap) {
		int lvl = Math.max(MIN_EFFECTIVE_LEVEL, Math.min(MAX_EFFECTIVE_LEVEL, effectiveLevel));
		double raw = switch (lvl) {
			case 1 -> LevelMultipliers.LEVEL_I.damage();
			case 2 -> levels.damageLevel2;
			case 3 -> levels.damageLevel3;
			case 4 -> fusion.damageLevel4;
			case 5 -> fusion.damageLevel5;
			default -> fusion.damageLevel6;
		};
		double ceiling = Math.min(SpellBalance.HARD_DAMAGE_MULT_CAP, Math.max(1.0, damageCap));
		return LevelMultipliers.cappedDamage(Math.max(1.0, raw), ceiling);
	}

	/**
	 * Area/range multiplier for effective levels I–VI.
	 * Levels I–III delegate directly to {@link LevelMultipliers#forLevel}; levels IV–VI use
	 * {@link MageArenaConfig.Fusion} ({@code 2.5 / 3.0 / 3.5}).
	 */
	public static double areaMultiplier(int effectiveLevel, MageArenaConfig.Fusion fusion,
			MageArenaConfig.Levels levels) {
		int lvl = Math.max(MIN_EFFECTIVE_LEVEL, Math.min(MAX_EFFECTIVE_LEVEL, effectiveLevel));
		return switch (lvl) {
			case 1 -> LevelMultipliers.LEVEL_I.area();
			case 2 -> levels.areaLevel2;
			case 3 -> levels.areaLevel3;
			case 4 -> Math.max(1.0, fusion.areaLevel4);
			case 5 -> Math.max(1.0, fusion.areaLevel5);
			default -> Math.max(1.0, fusion.areaLevel6);
		};
	}

	/**
	 * Scales a radius/range cleanly for both normal/orbit casts (levels I–III) and fused casts (IV–VI).
	 * For I–III returns {@code existingLevelArea * orbitAreaMultiplier}. For IV–VI scales
	 * {@code level1BaseArea * areaMultiplier(effectiveLevel)} (multiplied by {@code orbitAreaMultiplier} if any).
	 */
	public static double scaledArea(double existingLevelArea, double level1BaseArea, int effectiveLevel,
			double orbitAreaMultiplier, MageArenaConfig.Fusion fusion, MageArenaConfig.Levels levels) {
		double orbitMul = Math.max(1.0, orbitAreaMultiplier);
		if (effectiveLevel <= 3) {
			return Math.max(0.0, existingLevelArea) * orbitMul;
		}
		double extMult = areaMultiplier(effectiveLevel, fusion, levels);
		return Math.max(0.0, level1BaseArea) * extMult * orbitMul;
	}

	/**
	 * Scales a radius/range from the Level III area for spells whose Level I area is zero (e.g. Freeze ray).
	 */
	public static double scaledAreaFromLevel3(double existingLevelArea, double level3BaseArea, int effectiveLevel,
			double orbitAreaMultiplier, MageArenaConfig.Fusion fusion, MageArenaConfig.Levels levels) {
		double orbitMul = Math.max(1.0, orbitAreaMultiplier);
		if (effectiveLevel <= 3) {
			return Math.max(0.0, existingLevelArea) * orbitMul;
		}
		double l3Area = Math.max(1.0, levels.areaLevel3);
		double ratio = areaMultiplier(effectiveLevel, fusion, levels) / l3Area;
		return Math.max(0.0, level3BaseArea) * Math.max(1.0, ratio) * orbitMul;
	}

	/**
	 * Creeper explosion power for effective levels I–VI, strictly capped at {@code min(16, configuredCap)}.
	 * Preserves the existing S04 Fire Ball progression ({@code 8 / 10 / 12}) for I–III and extends
	 * IV–VI via {@link MageArenaConfig.Fusion} ({@code 14 / 16 / 16}).
	 */
	public static double explosionPower(int effectiveLevel, MageArenaConfig.FireBall fb,
			MageArenaConfig.Fusion fusion, double configuredCap) {
		int lvl = Math.max(MIN_EFFECTIVE_LEVEL, Math.min(MAX_EFFECTIVE_LEVEL, effectiveLevel));
		double raw = switch (lvl) {
			case 1 -> fb.creeperPowerLevel1;
			case 2 -> fb.creeperPowerLevel2;
			case 3 -> fb.creeperPowerLevel3;
			case 4 -> Math.max(fb.creeperPowerLevel3, fusion.explosionPowerLevel4);
			case 5 -> Math.max(fb.creeperPowerLevel3, fusion.explosionPowerLevel5);
			default -> Math.max(fb.creeperPowerLevel3, fusion.explosionPowerLevel6);
		};
		double ceiling = Math.min(SpellBalance.HARD_EXPLOSION_POWER_CAP, Math.max(0.0, configuredCap));
		return Math.min(ceiling, Math.max(0.0, raw));
	}

	/** Clamps any effective level down to {@link SpellLevel} I–III for legacy APIs/UI tiers. */
	public static SpellLevel clampedBaseLevel(int effectiveLevel) {
		return SpellLevel.ofNumber(Math.max(1, Math.min(3, effectiveLevel)));
	}

	/**
	 * Deterministic partner selector when 2+ players cast inside the same fusion window.
	 *
	 * <p>Policy:
	 * <ol>
	 *   <li>Rejects self, different dimensions, expired casts, and casts beyond {@code distanceBlocks}.</li>
	 *   <li>Prefers an exact <b>same-spell</b> match over a different-spell orbit match.</li>
	 *   <li>Breaks ties by earliest {@code castTick} (FIFO), then smallest monotonic {@code sequenceId}.</li>
	 * </ol>
	 * Returns {@code null} when no valid partner exists.
	 */
	public static PairingCandidate selectBestPartner(List<PairingCandidate> pending,
			UUID incomingCasterId, String dimensionId, String incomingSpellId,
			double ix, double iy, double iz,
			long nowTick, int windowTicks, double maxDistanceBlocks) {
		if (pending == null || pending.isEmpty() || incomingCasterId == null
				|| dimensionId == null || !FusionEligibility.isEligible(incomingSpellId)) {
			return null;
		}
		PairingCandidate bestSame = null;
		PairingCandidate bestDiff = null;
		for (PairingCandidate c : pending) {
			if (c == null || c.casterId() == null || c.casterId().equals(incomingCasterId)) {
				continue;
			}
			if (!dimensionId.equals(c.dimensionId()) || !FusionEligibility.isEligible(c.spellId())) {
				continue;
			}
			if (nowTick > c.expiresAtTick() || !isWithinWindow(c.castTick(), nowTick, windowTicks)) {
				continue;
			}
			if (!isWithinDistance(c.x(), c.y(), c.z(), ix, iy, iz, maxDistanceBlocks)) {
				continue;
			}
			boolean sameSpell = incomingSpellId.equals(c.spellId());
			if (sameSpell) {
				if (isHigherPriority(c, bestSame)) {
					bestSame = c;
				}
			} else {
				if (isHigherPriority(c, bestDiff)) {
					bestDiff = c;
				}
			}
		}
		return bestSame != null ? bestSame : bestDiff;
	}

	private static boolean isHigherPriority(PairingCandidate candidate, PairingCandidate currentBest) {
		if (currentBest == null) {
			return true;
		}
		if (candidate.castTick() != currentBest.castTick()) {
			return candidate.castTick() < currentBest.castTick();
		}
		return candidate.sequenceId() < currentBest.sequenceId();
	}

	/**
	 * Computes a synchronized perpendicular helix offset around travel direction {@code (dx, dy, dz)}.
	 * Two orbiting spells pass {@code angleRad} and {@code angleRad + Math.PI} so they stay opposite.
	 */
	public static double[] orbitHelixOffset(double dx, double dy, double dz, double radius, double angleRad) {
		double r = Math.max(0.0, radius);
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		double fx = len > 1.0e-6 ? dx / len : 0.0;
		double fy = len > 1.0e-6 ? dy / len : 0.0;
		double fz = len > 1.0e-6 ? dz / len : 1.0;

		// Build orthonormal right/up basis perpendicular to travel direction.
		double refX = Math.abs(fy) > 0.92 ? 1.0 : 0.0;
		double refY = Math.abs(fy) > 0.92 ? 0.0 : 1.0;
		double refZ = 0.0;
		double rx = fy * refZ - fz * refY;
		double ry = fz * refX - fx * refZ;
		double rz = fx * refY - fy * refX;
		double rLen = Math.sqrt(rx * rx + ry * ry + rz * rz);
		if (rLen < 1.0e-6) {
			return new double[]{r * Math.cos(angleRad), r * Math.sin(angleRad), 0.0};
		}
		rx /= rLen;
		ry /= rLen;
		rz /= rLen;
		double ux = ry * fz - rz * fy;
		double uy = rz * fx - rx * fz;
		double uz = rx * fy - ry * fx;

		double c = Math.cos(angleRad) * r;
		double s = Math.sin(angleRad) * r;
		return new double[]{rx * c + ux * s, ry * c + uy * s, rz * c + uz * s};
	}

	/** Validates and sanitizes an orbit area multiplier passed into spell managers. */
	public static double safeOrbitAreaMultiplier(double raw) {
		return Double.isNaN(raw) || raw < 1.0 ? 1.0 : Math.min(3.0, raw);
	}
}
