package com.magearena.spell.darkblast;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.LevelMultipliers;
import com.magearena.spell.SpellLevel;

/**
 * Pure math helpers for Dark Blast (S08, spec 05.2 / 06).
 * Decoupled from Minecraft classes so JUnit tests can run without game bootstrap.
 */
public final class DarkBlastMath {
	private DarkBlastMath() {
	}

	/** Beam half-width (radius) in blocks; thicker at higher levels per spec 05.2. */
	public static double beamRadius(SpellLevel level, MageArenaConfig.DarkBlast cfg) {
		return switch (level) {
			case I -> Math.max(0.2, cfg.widthLevel1);
			case II -> Math.max(0.2, cfg.widthLevel2);
			case III -> Math.max(0.2, cfg.widthLevel3);
		};
	}

	/** Beam damage after applying level multiplier and global damage multiplier cap. */
	public static float beamDamage(double baseDamage, SpellLevel level, MageArenaConfig.Levels levels, double cap) {
		double mult = LevelMultipliers.cappedDamage(LevelMultipliers.forLevel(level, levels).damage(), cap);
		return (float) Math.max(0.0, baseDamage * mult);
	}

	/** Effective beam range scaled by level area multiplier (clamped safely to 64 blocks). */
	public static double beamRange(SpellLevel level, MageArenaConfig.DarkBlast cfg, MageArenaConfig.Levels levels) {
		double areaMult = LevelMultipliers.forLevel(level, levels).area();
		return Math.max(4.0, Math.min(64.0, cfg.range * Math.max(1.0, areaMult)));
	}

	/**
	 * True when a block's hardness ({@code destroySpeed}) allows Dark Blast to pierce it.
	 * Unbreakable blocks (bedrock, barriers, end portals: {@code destroySpeed < 0}) and very hard blocks
	 * (obsidian = 50) always stop the beam.
	 */
	public static boolean isPierceableHardness(float destroySpeed, double maxBreakableHardness) {
		if (Float.isNaN(destroySpeed) || destroySpeed < 0.0F) {
			return false;
		}
		return destroySpeed <= maxBreakableHardness;
	}

	/** Computes controlled caster knockback velocity directed opposite the aim vector. */
	public static double[] casterKnockback(double dirX, double dirY, double dirZ,
			double horizontalSpeed, double verticalLift) {
		double hLen = Math.hypot(dirX, dirZ);
		double hx;
		double hz;
		if (hLen < 1e-6) {
			hx = 0.0;
			hz = 0.0;
		} else {
			hx = -(dirX / hLen) * Math.max(0.0, horizontalSpeed);
			hz = -(dirZ / hLen) * Math.max(0.0, horizontalSpeed);
		}
		double vy = Math.max(0.0, Math.min(1.5, verticalLift));
		return new double[]{hx, vy, hz};
	}

	/** Effective per-cast block break cap (minimum of spell cap and global temp-block cap). */
	public static int effectiveBlockCap(int spellCap, int globalCap) {
		return Math.max(0, Math.min(spellCap, globalCap));
	}

	/** Shortest distance from point P to segment AB (used for accurate piercing cylinder checks). */
	public static double pointToSegmentDistance(
			double px, double py, double pz,
			double ax, double ay, double az,
			double bx, double by, double bz) {
		double abx = bx - ax;
		double aby = by - ay;
		double abz = bz - az;
		double lenSq = abx * abx + aby * aby + abz * abz;
		if (lenSq < 1e-9) {
			double dx = px - ax;
			double dy = py - ay;
			double dz = pz - az;
			return Math.sqrt(dx * dx + dy * dy + dz * dz);
		}
		double t = ((px - ax) * abx + (py - ay) * aby + (pz - az) * abz) / lenSq;
		t = Math.max(0.0, Math.min(1.0, t));
		double cx = ax + abx * t;
		double cy = ay + aby * t;
		double cz = az + abz * t;
		double dx = px - cx;
		double dy = py - cy;
		double dz = pz - cz;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}
}
