package com.magearena.spell;

/** Spell levels I-III (spec 02 2.3). Level I is the first activation. */
public enum SpellLevel {
	I(1), II(2), III(3);

	private final int number;

	SpellLevel(int number) {
		this.number = number;
	}

	public int number() {
		return number;
	}

	/** Returns the level for 1..3, or null when out of range. */
	public static SpellLevel ofNumber(int number) {
		for (SpellLevel level : values()) {
			if (level.number == number) {
				return level;
			}
		}
		return null;
	}
}
