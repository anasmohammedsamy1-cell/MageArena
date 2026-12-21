package com.magearena.spell;

/** Outcome of {@link CastService#tryCast}. Only SUCCESS consumes mana and starts a cooldown. */
public enum CastResult {
	SUCCESS,
	UNKNOWN_SPELL,
	NOT_LEARNED,
	FIZZLE_NOT_ENOUGH_MANA,
	ON_COOLDOWN,
	/** The cast source is not compiled into this build (for example DEV_CHAT in a release build). */
	SOURCE_DISABLED
}
