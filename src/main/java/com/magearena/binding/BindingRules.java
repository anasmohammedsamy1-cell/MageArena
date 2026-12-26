package com.magearena.binding;

/**
 * Pure, engine-independent validation and cost rules for spell binding and upgrades (S08, spec 02.3 &amp; 02.4).
 * Zero {@code net.minecraft} imports so unit tests can cover every edge case directly.
 */
public final class BindingRules {
	public static final int MAX_LEVEL = 3;

	private BindingRules() {
	}

	/** Returns the next spell level (0 -> 1, 1 -> 2, 2 -> 3), or -1 if already maxed or invalid. */
	public static int nextLevel(int currentLevel) {
		if (currentLevel < 0 || currentLevel >= MAX_LEVEL) {
			return -1;
		}
		return currentLevel + 1;
	}

	/**
	 * Returns the cost to advance from {@code currentLevel} to {@code currentLevel + 1},
	 * or {@code null} when already at or above {@link #MAX_LEVEL} or {@code currentLevel < 0}.
	 */
	public static BindingCost costForUpgrade(
			int currentLevel,
			int initialPages,
			int level2Pages,
			int level2ManaDust,
			int level3Pages,
			int level3ManaDust,
			int level3ArcaneCores) {
		return switch (currentLevel) {
			case 0 -> new BindingCost(initialPages, 0, 0);
			case 1 -> new BindingCost(level2Pages, level2ManaDust, 0);
			case 2 -> new BindingCost(level3Pages, level3ManaDust, level3ArcaneCores);
			default -> null;
		};
	}

	/**
	 * Validates whether a binding transaction can proceed.
	 *
	 * <p>If an upgrade step requires Mana Dust or Arcane Cores whose registry items do not exist yet (S11),
	 * returns {@link BindingResult#RESOURCES_UNAVAILABLE} so upgrades never silently become free.
	 */
	public static BindingResult validate(
			boolean spellExists,
			boolean isPageSpell,
			boolean pageMatches,
			int currentLevel,
			BindingCost cost,
			int availablePages,
			boolean manaDustAvailable,
			int availableManaDust,
			boolean arcaneCoreAvailable,
			int availableArcaneCores) {
		if (!spellExists) {
			return BindingResult.INVALID_SPELL;
		}
		if (!isPageSpell) {
			return BindingResult.NOT_A_PAGE_SPELL;
		}
		if (!pageMatches) {
			return BindingResult.WRONG_PAGE_TYPE;
		}
		if (currentLevel < 0 || currentLevel >= MAX_LEVEL || cost == null) {
			return BindingResult.ALREADY_MAX_LEVEL;
		}
		if (availablePages < cost.pages()) {
			return BindingResult.INSUFFICIENT_PAGES;
		}
		if (cost.manaDust() > 0) {
			if (!manaDustAvailable) {
				return BindingResult.RESOURCES_UNAVAILABLE;
			}
			if (availableManaDust < cost.manaDust()) {
				return BindingResult.INSUFFICIENT_MANA_DUST;
			}
		}
		if (cost.arcaneCores() > 0) {
			if (!arcaneCoreAvailable) {
				return BindingResult.RESOURCES_UNAVAILABLE;
			}
			if (availableArcaneCores < cost.arcaneCores()) {
				return BindingResult.INSUFFICIENT_ARCANE_CORE;
			}
		}
		return BindingResult.SUCCESS;
	}
}
