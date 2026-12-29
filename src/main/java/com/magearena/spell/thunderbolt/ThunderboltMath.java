package com.magearena.spell.thunderbolt;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.LevelMultipliers;
import com.magearena.spell.SpellLevel;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure math helpers for Thunderbolt (S08, spec 05.2 / 06).
 * Decoupled from Minecraft classes so JUnit tests can run without game bootstrap.
 */
public final class ThunderboltMath {
	private ThunderboltMath() {
	}

	/** Number of lightning strikes for the given spell level (I=1, II/III multi-strike). */
	public static int strikeCount(SpellLevel level, MageArenaConfig.Thunderbolt cfg) {
		return switch (level) {
			case I -> Math.max(1, cfg.strikesLevel1);
			case II -> Math.max(1, cfg.strikesLevel2);
			case III -> Math.max(1, cfg.strikesLevel3);
		};
	}

	/** Effective magic_lightning damage per strike after applying level multiplier and global cap. */
	public static float damagePerStrike(double baseDamage, SpellLevel level, MageArenaConfig.Levels levels, double cap) {
		double mult = LevelMultipliers.cappedDamage(LevelMultipliers.forLevel(level, levels).damage(), cap);
		return (float) Math.max(0.0, baseDamage * mult);
	}

	/** Effective magic_lightning damage per strike honoring Thunderbolt's optional L2/L3 overrides and global cap. */
	public static float damagePerStrike(MageArenaConfig.Thunderbolt cfg, SpellLevel level,
			MageArenaConfig.Levels levels, double cap) {
		double override = switch (level) {
			case I -> -1.0;
			case II -> cfg.damageMultLevel2;
			case III -> cfg.damageMultLevel3;
		};
		double rawMult = override >= 0.0 ? override : LevelMultipliers.forLevel(level, levels).damage();
		double mult = LevelMultipliers.cappedDamage(rawMult, cap);
		return (float) Math.max(0.0, cfg.baseDamage * mult);
	}

	/** Effective target raycast range scaled by level area multiplier (clamped safely). */
	public static double targetRange(SpellLevel level, MageArenaConfig.Thunderbolt cfg, MageArenaConfig.Levels levels) {
		double areaMult = LevelMultipliers.forLevel(level, levels).area();
		return Math.max(4.0, Math.min(96.0, cfg.targetRange * Math.max(1.0, areaMult)));
	}

	/**
	 * Deterministic XZ strike offsets around the primary target spot.
	 * Strike 0 is always directly at {@code (0, 0)}; additional strikes fan out evenly on a ring.
	 */
	public static List<double[]> strikeOffsets(int count, double spreadRadius) {
		int n = Math.max(1, count);
		List<double[]> out = new ArrayList<>(n);
		out.add(new double[]{0.0, 0.0});
		if (n == 1 || spreadRadius <= 0.0) {
			for (int i = 1; i < n; i++) {
				out.add(new double[]{0.0, 0.0});
			}
			return out;
		}
		int extra = n - 1;
		for (int i = 0; i < extra; i++) {
			double angle = (2.0 * Math.PI * i) / extra;
			out.add(new double[]{Math.cos(angle) * spreadRadius, Math.sin(angle) * spreadRadius});
		}
		return out;
	}

	/**
	 * Deterministic integer XZ block offsets inside {@code radius}, sorted center-out
	 * and capped at {@code maxFires}, used by Thunderbolt Level III fire ignition.
	 */
	public static List<int[]> fireOffsets(double radius, int maxFires) {
		int cap = Math.max(0, maxFires);
		if (cap == 0) {
			return List.of();
		}
		double r = Math.max(0.0, radius);
		int bound = (int) Math.floor(r);
		double rSq = r * r + 1e-6;
		List<int[]> candidates = new ArrayList<>();
		for (int dx = -bound; dx <= bound; dx++) {
			for (int dz = -bound; dz <= bound; dz++) {
				int distSq = dx * dx + dz * dz;
				if (distSq <= rSq) {
					candidates.add(new int[]{dx, dz});
				}
			}
		}
		candidates.sort((a, b) -> {
			int cmp = Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]);
			if (cmp != 0) {
				return cmp;
			}
			cmp = Integer.compare(a[0], b[0]);
			return cmp != 0 ? cmp : Integer.compare(a[1], b[1]);
		});
		if (candidates.size() > cap) {
			return new ArrayList<>(candidates.subList(0, cap));
		}
		return candidates;
	}
}
