package com.magearena.items;

/** Rules for holding the Spell Book, kept free of game types so they can be unit-tested. */
public final class SpellBookRules {
	private SpellBookRules() {
	}

	/**
	 * A Spell Book in either hand forbids breaking blocks: no break starts, no damage, no crack texture, no drop.
	 * Right click (using blocks) and attacking entities are not affected by this rule.
	 */
	public static boolean forbidsBlockBreak(boolean bookInEitherHand) {
		return bookInEitherHand;
	}
}
