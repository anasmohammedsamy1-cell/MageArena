package com.magearena.spell;

import net.minecraft.server.level.ServerPlayer;

/**
 * A book spell. Mana cost and cooldown come from config (spec 05 level I values).
 * Only {@link CastService} calls {@link #cast}; it has already validated learned level, mana and cooldown.
 */
public interface Spell {
	/** Stable id used in saves, config and commands, for example {@code magic_missile}. */
	String id();

	/** Level I base mana cost (before the level multiplier). */
	int baseManaCost();

	/** Level I base cooldown in seconds (before the level multiplier). */
	double baseCooldownSeconds();

	/** Optional pre-cast check (e.g. forbidden structure check). Returning false consumes no mana or cooldown. */
	default boolean canCast(ServerPlayer caster, SpellLevel level) {
		return true;
	}

	/** If true, the spell starts its cooldown itself (e.g. Worm Hole starts 15 s after expiry). */
	default boolean managesOwnCooldown() {
		return false;
	}

	/** Runs the spell effect. Called on the server thread only. */
	void cast(ServerPlayer caster, SpellLevel level);

	/**
	 * Runs a fused (effective level IV–VI) or orbiting ({@code areaMultiplier = 1.5}) cast.
	 * Default delegates to {@link #cast(ServerPlayer, SpellLevel)} for non-eligible spells.
	 */
	default void castFused(ServerPlayer caster, int effectiveLevel, double areaMultiplier) {
		SpellLevel clamped = SpellLevel.ofNumber(Math.max(1, Math.min(3, effectiveLevel)));
		cast(caster, clamped != null ? clamped : SpellLevel.I);
	}
}
