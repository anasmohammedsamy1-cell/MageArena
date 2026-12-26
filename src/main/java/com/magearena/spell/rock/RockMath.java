package com.magearena.spell.rock;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure math helpers for Rock (S08, spec 05.2 / 06).
 * Decoupled from Minecraft classes so JUnit tests can run without game bootstrap.
 */
public final class RockMath {
	private static final int TICKS_PER_SECOND = 20;

	private RockMath() {
	}

	/** Number of pillars erupted at the given spell level (higher levels erupt several). */
	public static int pillarCount(SpellLevel level, MageArenaConfig.Rock cfg) {
		return switch (level) {
			case I -> Math.max(1, cfg.pillarsLevel1);
			case II -> Math.max(1, cfg.pillarsLevel2);
			case III -> Math.max(1, cfg.pillarsLevel3);
		};
	}

	/** Pillar lifetime in ticks (spec 05.2: 25 s = 500 ticks). */
	public static int durationTicks(MageArenaConfig.Rock cfg) {
		return Math.max(20, (int) Math.round(cfg.durationSeconds * TICKS_PER_SECOND));
	}

	/** Ticks shaved off a pillar's remaining lifetime each time a player hits it. */
	public static int shatterReductionTicks(MageArenaConfig.Rock cfg) {
		return Math.max(10, (int) Math.round(cfg.shatterSecondsPerHit * TICKS_PER_SECOND));
	}

	/** Half-extent of a square pillar of {@code width} (e.g. width=3 -> radius=1, covering -1..+1). */
	public static int halfWidth(int width) {
		return Math.max(0, (Math.max(1, width) - 1) / 2);
	}

	/**
	 * Horizontal XZ offsets for {@code count} pillars arranged perpendicular to the caster's facing direction.
	 * Pillar 0 is always at {@code (0, 0)} for single-pillar casts; multi-pillar casts spread evenly.
	 */
	public static List<int[]> pillarOffsets(int count, double spacing, double lookX, double lookZ) {
		int n = Math.max(1, count);
		List<int[]> out = new ArrayList<>(n);
		if (n == 1) {
			out.add(new int[]{0, 0});
			return out;
		}
		double hLen = Math.hypot(lookX, lookZ);
		double rx;
		double rz;
		if (hLen < 1e-6) {
			rx = 1.0;
			rz = 0.0;
		} else {
			// Right-hand perpendicular vector on XZ plane
			rx = -lookZ / hLen;
			rz = lookX / hLen;
		}
		double mid = (n - 1) / 2.0;
		for (int i = 0; i < n; i++) {
			double offset = (i - mid) * Math.max(1.0, spacing);
			out.add(new int[]{(int) Math.round(rx * offset), (int) Math.round(rz * offset)});
		}
		return out;
	}

	/** True when a single pillar footprint fits inside the remaining cast block budget (stone + ladders). */
	public static int estimatedBlocksPerPillar(int width, int height) {
		int safeW = Math.max(1, width);
		int safeH = Math.max(1, height);
		return safeW * safeW * safeH + 4 * safeH;
	}
}
