package com.magearena.spell.missile;

import com.magearena.spell.CastBudget;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A group of missiles that share one centre, one velocity and one target. Level I and II use one bolt per missile.
 * Level III uses one bolt with seven members, and that bolt may split per target once (see MissileManager).
 * Server-side only. Visuals are particles (spec 05).
 */
final class Bolt {
	final ServerLevel level;
	final UUID caster;
	/** Level III unified bolt may split once, after {@code splitDistance} blocks of travel. */
	boolean canSplit;
	/** Prism Core relic (S12): allows at most one ricochet per missile. */
	boolean canRicochet = true;
	Vec3 center;
	/** Direction times speed, in blocks per tick. */
	Vec3 velocity;
	/** Current target, or null when flying straight. */
	UUID target;
	/** Ticks until the bolt expires (lifetime cap, spec: no stalling forever). */
	int ticksLeft;
	int age;
	double travelled;
	/** Ticks left before the next target search while there is no target. */
	int retargetCooldown;
	final List<Missile> members;
	final CastBudget budget;
	final int spellLevel;
	final boolean mobCaster;

	Bolt(ServerLevel level, UUID caster, boolean canSplit, Vec3 center, Vec3 velocity, UUID target,
			int ticksLeft, List<Missile> members, CastBudget budget) {
		this(level, caster, canSplit, center, velocity, target, ticksLeft, members, budget, canSplit ? 3 : 1, false);
	}

	Bolt(ServerLevel level, UUID caster, boolean canSplit, Vec3 center, Vec3 velocity, UUID target,
			int ticksLeft, List<Missile> members, CastBudget budget, int spellLevel) {
		this(level, caster, canSplit, center, velocity, target, ticksLeft, members, budget, spellLevel, false);
	}

	Bolt(ServerLevel level, UUID caster, boolean canSplit, Vec3 center, Vec3 velocity, UUID target,
			int ticksLeft, List<Missile> members, CastBudget budget, int spellLevel, boolean mobCaster) {
		this.level = level;
		this.caster = caster;
		this.canSplit = canSplit;
		this.center = center;
		this.velocity = velocity;
		this.target = target;
		this.ticksLeft = ticksLeft;
		this.members = new ArrayList<>(members); // mutable: hits and walls remove members
		this.budget = budget;
		this.spellLevel = Math.max(1, Math.min(3, spellLevel));
		this.mobCaster = mobCaster;
	}

	/** Copy for a split: same centre, direction and age, its own target and members. */
	Bolt splitInto(UUID newTarget, List<Missile> newMembers) {
		Bolt b = new Bolt(level, caster, false, center, velocity, newTarget, ticksLeft, newMembers, budget, spellLevel, mobCaster);
		b.age = age;
		b.travelled = travelled;
		b.canRicochet = canRicochet;
		return b;
	}
}
