package com.magearena.spell;

/** Pure mana arithmetic (spec 02 2.1). No game types, so it can be unit-tested. */
public final class ManaMath {
	private ManaMath() {
	}

	/** Max mana = base plus armor bonus, never above the hard cap. */
	public static int maxMana(int baseMax, int armorBonus, int cap) {
		return Math.max(0, Math.min(cap, baseMax + Math.max(0, armorBonus)));
	}

	/** Mana after one second of regeneration, clamped to [0, max]. */
	public static int regenOneSecond(int current, int max, int perSecond) {
		return clamp(current + Math.max(0, perSecond), 0, max);
	}

	/** Clamps a value to [0, max]. */
	public static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	/** Mana cost after the level multiplier, rounded up so a multiplier never makes a spell cheaper than shown. */
	public static int manaCost(int baseCost, double multiplier) {
		return (int) Math.ceil(baseCost * multiplier - 1e-9);
	}

	public static boolean canAfford(int current, int cost) {
		return current >= cost;
	}
}
