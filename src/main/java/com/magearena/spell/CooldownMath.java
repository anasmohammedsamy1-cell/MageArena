package com.magearena.spell;

/** Pure cooldown arithmetic. Ticks are game ticks (20 per second). */
public final class CooldownMath {
	public static final int TICKS_PER_SECOND = 20;

	private CooldownMath() {
	}

	/** Effective cooldown in ticks: base seconds times the level multiplier, floored at the global floor. */
	public static long cooldownTicks(double baseSeconds, double levelMultiplier, double floor) {
		double multiplier = LevelMultipliers.flooredCooldown(levelMultiplier, floor);
		return Math.round(baseSeconds * multiplier * TICKS_PER_SECOND);
	}

	/** Seconds with one decimal, for chat (spec 03.1). */
	public static String secondsOneDecimal(long ticks) {
		return String.format(java.util.Locale.ROOT, "%.1f", Math.max(0, ticks) / (double) TICKS_PER_SECOND);
	}
}
