package com.magearena.world.dungeon;

import com.magearena.world.flag.FlagChainMath;

import java.util.Map;

/**
 * Pure gameplay rules for dungeons (spec 11.2). Zero Minecraft dependencies for JUnit testing.
 */
public final class DungeonRules {
	public static final long TICKS_PER_MINUTE = 60L * 20L;

	private DungeonRules() {
	}

	/** True when every seal chamber in the dungeon has been cleared. */
	public static boolean isSealCountComplete(int clearedSeals, int totalSeals) {
		return totalSeals > 0 && clearedSeals >= totalSeals;
	}

	/**
	 * Spec 11.2 reset rule: a non-cleared dungeon that has been empty for {@code resetMinutes}
	 * (default 20 min = 24,000 ticks) resets back to its initial state.
	 * A cleared dungeon NEVER resets.
	 */
	public static boolean shouldResetEmpty(boolean cleared, boolean hasProgress,
			boolean anyPlayerInside, long nowGameTime, long lastPlayerSeenGameTime, int resetMinutes) {
		if (cleared || !hasProgress || anyPlayerInside) {
			return false;
		}
		long thresholdTicks = Math.max(1L, resetMinutes) * TICKS_PER_MINUTE;
		return (nowGameTime - lastPlayerSeenGameTime) >= thresholdTicks;
	}

	/** True when the dungeon gate may open for a player with the given flag progress map. */
	public static boolean canOpenGate(int flagIndex, Map<String, Integer> flagProgress, boolean dungeonCleared) {
		return dungeonCleared || FlagChainMath.canEnterDungeon(flagIndex, flagProgress);
	}

	/** True when a dungeon has started (any chamber wave/clear or boss spawned) but isn't cleared. */
	public static boolean hasUnfinishedProgress(DungeonState state) {
		if (state == null || state.cleared()) {
			return false;
		}
		if (state.bossSpawned()) {
			return true;
		}
		for (DungeonState.ChamberState ch : state.chambers()) {
			if (ch.currentWave() > 0 || ch.cleared()) {
				return true;
			}
		}
		return false;
	}

	/** Converts elapsed ticks into a discrete altar visual rise stage 0..3. */
	public static int riseStageForTicks(int elapsedTicks, int totalRiseTicks) {
		if (totalRiseTicks <= 0 || elapsedTicks >= totalRiseTicks) {
			return 3;
		}
		if (elapsedTicks <= 0) {
			return 0;
		}
		double frac = (double) elapsedTicks / totalRiseTicks;
		if (frac < 0.33) {
			return 1;
		}
		if (frac < 0.75) {
			return 2;
		}
		return 3;
	}
}
