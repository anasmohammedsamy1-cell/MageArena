package com.magearena.spell.polymorph;

import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellLevel;

/**
 * Pure math and state-transition helpers for Polymorph (S07, spec 05 / 06).
 * Decoupled from Minecraft classes so JUnit tests can run without game bootstrap.
 */
public final class PolymorphMath {
	private static final int TICKS_PER_SECOND = 20;

	private PolymorphMath() {
	}

	/** Effect radius in blocks for the given spell level (spec 05: 5 / 8 / 12). */
	public static double radius(SpellLevel level, MageArenaConfig.Polymorph cfg) {
		return switch (level) {
			case I -> cfg.radiusLevel1;
			case II -> cfg.radiusLevel2;
			case III -> cfg.radiusLevel3;
		};
	}

	/** Effect duration in ticks for the given spell level (spec 05: 8 / 12 / 12 s). */
	public static int durationTicks(SpellLevel level, MageArenaConfig.Polymorph cfg) {
		double seconds = switch (level) {
			case I -> cfg.durationLevel1;
			case II -> cfg.durationLevel2;
			case III -> cfg.durationLevel3;
		};
		return Math.max(1, (int) Math.round(seconds * TICKS_PER_SECOND));
	}

	/** Delay in ticks before damage cancels the sheep form (0 at I/II, 1 s = 20 ticks at III). */
	public static int breakDelayTicks(SpellLevel level, MageArenaConfig.Polymorph cfg) {
		if (level != SpellLevel.III) {
			return 0;
		}
		return Math.max(0, (int) Math.round(cfg.level3BreakDelaySeconds * TICKS_PER_SECOND));
	}

	/**
	 * Schedules a damage-induced break while preserving an earlier pending break if the target is hit repeatedly.
	 * Returns {@code 0} when the target should revert immediately.
	 */
	public static int scheduleBreak(int existingRemainingBreakTicks, int delayTicks) {
		if (delayTicks <= 0) {
			return 0;
		}
		if (existingRemainingBreakTicks > 0) {
			return Math.min(existingRemainingBreakTicks, delayTicks);
		}
		return delayTicks;
	}

	/**
	 * Combines remaining duration ticks when a second Polymorph hits an already-polymorphed target
	 * (keeps whichever duration lasts longer).
	 */
	public static int mergeDurationTicks(int existingRemainingTicks, int incomingDurationTicks) {
		return Math.max(existingRemainingTicks, incomingDurationTicks);
	}

	/** Higher spell level wins on overlap so Level III's delayed break is never accidentally downgraded. */
	public static SpellLevel mergeLevel(SpellLevel existing, SpellLevel incoming) {
		if (existing == null) {
			return incoming;
		}
		if (incoming == null) {
			return existing;
		}
		return incoming.number() >= existing.number() ? incoming : existing;
	}

	/**
	 * Advances a polymorph state by one tick. Returns {@code true} if the transformation should end now.
	 */
	public static boolean shouldExpireAfterTick(int nextRemainingTicks, int nextPendingBreakTicks, boolean breakArmed) {
		if (nextRemainingTicks <= 0) {
			return true;
		}
		return breakArmed && nextPendingBreakTicks <= 0;
	}
}
