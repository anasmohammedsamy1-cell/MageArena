package com.magearena.items;

import java.util.Optional;

/**
 * Pure stacking, duration, and effect calculations for the 5 soups (S11, spec 08).
 */
public final class SoupRules {
	public static final String LOG_SOUP = "log_soup";
	public static final String ROCK_SOUP = "rock_soup";
	public static final String CRYSTAL_SOUP = "crystal_soup";
	public static final String MUSHROOM_SOUP = "mushroom_soup";
	public static final String FROG_SOUP = "frog_soup";

	public static final int HARD_STACK_CAP = 3;

	public enum SoupType {
		LOG(LOG_SOUP),
		ROCK(ROCK_SOUP),
		CRYSTAL(CRYSTAL_SOUP),
		MUSHROOM(MUSHROOM_SOUP),
		FROG(FROG_SOUP);

		private final String id;

		SoupType(String id) {
			this.id = id;
		}

		public String id() {
			return id;
		}

		public static Optional<SoupType> byId(String id) {
			if (id == null) {
				return Optional.empty();
			}
			for (SoupType t : values()) {
				if (t.id.equals(id)) {
					return Optional.of(t);
				}
			}
			return Optional.empty();
		}
	}

	public record SoupState(int stacks, int remainingTicks) {
		public boolean active() {
			return stacks > 0 && remainingTicks > 0;
		}
	}

	private SoupRules() {
	}

	public static int clampMaxStacks(int configuredMax) {
		return Math.max(1, Math.min(HARD_STACK_CAP, configuredMax));
	}

	public static int durationTicks(int durationSeconds) {
		int clampedSeconds = Math.max(600, Math.min(900, durationSeconds));
		return clampedSeconds * 20;
	}

	/** Computes the new soup stack and refreshed duration when drinking a soup. */
	public static SoupState applyDrink(SoupState current, int durationTicks, int configuredMaxStacks) {
		int max = clampMaxStacks(configuredMaxStacks);
		int prevStacks = (current != null && current.active()) ? current.stacks() : 0;
		int nextStacks = Math.min(max, prevStacks + 1);
		int safeTicks = Math.max(1, durationTicks);
		return new SoupState(nextStacks, safeTicks);
	}

	/** Decrements remaining ticks by {@code elapsedTicks}; returns empty when expired. */
	public static Optional<SoupState> tickDown(SoupState current, int elapsedTicks) {
		if (current == null || !current.active()) {
			return Optional.empty();
		}
		int nextTicks = current.remainingTicks() - Math.max(0, elapsedTicks);
		if (nextTicks <= 0) {
			return Optional.empty();
		}
		return Optional.of(new SoupState(current.stacks(), nextTicks));
	}

	/** Total extra max HP granted by Log Soup stacks (+4 HP / +2 hearts per stack by default). */
	public static double logSoupHealthBonus(int stacks, double hpPerStack, int maxStacks) {
		int clamped = Math.max(0, Math.min(clampMaxStacks(maxStacks), stacks));
		return clamped * Math.max(0.0, hpPerStack);
	}

	/**
	 * Applies Rock Soup bonus to Fire Ball or Dark Blast while strictly respecting the global
	 * {@code damageMultiplierCap} (4.0 hard ceiling).
	 */
	public static double applyRockSoupMultiplier(double baseMultiplier, int stacks, double bonusPerStack,
			int maxStacks, double globalCap) {
		double safeBase = Math.max(0.0, baseMultiplier);
		double safeCap = Math.max(1.0, Math.min(4.0, globalCap));
		int clampedStacks = Math.max(0, Math.min(clampMaxStacks(maxStacks), stacks));
		double bonus = 1.0 + clampedStacks * Math.max(0.0, bonusPerStack);
		return Math.min(safeCap, safeBase * bonus);
	}

	/** Computes per-second mana regeneration with Crystal Soup stacks (composes cleanly with base regen). */
	public static int applyCrystalSoupRegen(int baseRegenPerSecond, int stacks, double bonusPerStack,
			int maxStacks, boolean manaStormActive) {
		int safeBase = Math.max(0, baseRegenPerSecond);
		if (safeBase == 0) {
			return 0;
		}
		int clampedStacks = Math.max(0, Math.min(clampMaxStacks(maxStacks), stacks));
		double stormMult = manaStormActive ? 2.0 : 1.0;
		double mult = (1.0 + clampedStacks * Math.max(0.0, bonusPerStack)) * stormMult;
		return Math.max(safeBase, (int) Math.round(safeBase * mult));
	}

	public static int cooldownTicks(double seconds) {
		return Math.max(1, (int) Math.round(Math.max(0.0, seconds) * 20.0));
	}
}
