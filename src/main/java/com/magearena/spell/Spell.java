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

	/** Runs the spell effect. Called on the server thread only. */
	void cast(ServerPlayer caster, SpellLevel level);
}
