package com.magearena.spell.fireball;

import com.magearena.spell.CastBudget;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Runtime state for one live Fire Ball projectile (never persisted). */
final class FireBall {
	final int id;
	final ServerLevel level;
	final UUID caster;
	final int spellLevel;
	final CastBudget particleBudget;
	final CastBudget blockBudget;
	final boolean straight;
	final double speed;
	final double areaMultiplier;
	final double powerMultiplier;
	final boolean mobCaster;
	UUID lockedTarget;
	Vec3 pos;
	Vec3 velocity;
	int ticksLeft;
	int age;
	Display.ItemDisplay coreDisplay;
	Display.ItemDisplay ringDisplay;
	/** Authoritative Rock Soup stacks of the caster at spawn (0..3); drives violet visuals only. */
	int rockTier;

	FireBall(int id, ServerLevel level, UUID caster, int spellLevel, Vec3 pos, Vec3 velocity,
			int lifetimeTicks, CastBudget particleBudget, CastBudget blockBudget,
			boolean straight, double speed, UUID lockedTarget) {
		this(id, level, caster, spellLevel, pos, velocity, lifetimeTicks, particleBudget, blockBudget,
				straight, speed, lockedTarget, 1.0, 1.0, false);
	}

	FireBall(int id, ServerLevel level, UUID caster, int spellLevel, Vec3 pos, Vec3 velocity,
			int lifetimeTicks, CastBudget particleBudget, CastBudget blockBudget,
			boolean straight, double speed, UUID lockedTarget, double areaMultiplier) {
		this(id, level, caster, spellLevel, pos, velocity, lifetimeTicks, particleBudget, blockBudget,
				straight, speed, lockedTarget, areaMultiplier, 1.0, false);
	}

	FireBall(int id, ServerLevel level, UUID caster, int spellLevel, Vec3 pos, Vec3 velocity,
			int lifetimeTicks, CastBudget particleBudget, CastBudget blockBudget,
			boolean straight, double speed, UUID lockedTarget, double areaMultiplier, double powerMultiplier) {
		this(id, level, caster, spellLevel, pos, velocity, lifetimeTicks, particleBudget, blockBudget,
				straight, speed, lockedTarget, areaMultiplier, powerMultiplier, false);
	}

	FireBall(int id, ServerLevel level, UUID caster, int spellLevel, Vec3 pos, Vec3 velocity,
			int lifetimeTicks, CastBudget particleBudget, CastBudget blockBudget,
			boolean straight, double speed, UUID lockedTarget, double areaMultiplier, double powerMultiplier,
			boolean mobCaster) {
		this.id = id;
		this.level = level;
		this.caster = caster;
		this.spellLevel = spellLevel;
		this.pos = pos;
		this.velocity = velocity;
		this.ticksLeft = lifetimeTicks;
		this.particleBudget = particleBudget;
		this.blockBudget = blockBudget;
		this.straight = straight;
		this.speed = speed;
		this.lockedTarget = lockedTarget;
		this.areaMultiplier = com.magearena.spell.fusion.FusionMath.safeOrbitAreaMultiplier(areaMultiplier);
		this.powerMultiplier = Double.isFinite(powerMultiplier) ? Math.max(0.1, Math.min(1.0, powerMultiplier)) : 1.0;
		this.mobCaster = mobCaster;
	}
}
