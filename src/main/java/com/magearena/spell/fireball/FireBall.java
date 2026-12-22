package com.magearena.spell.fireball;

import com.magearena.spell.CastBudget;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Runtime state for one live arcing Fire Ball projectile (never persisted). */
final class FireBall {
	final ServerLevel level;
	final UUID caster;
	final int spellLevel;
	final CastBudget particleBudget;
	final CastBudget blockBudget;
	Vec3 pos;
	Vec3 velocity;
	int ticksLeft;
	int age;

	FireBall(ServerLevel level, UUID caster, int spellLevel, Vec3 pos, Vec3 velocity,
			int lifetimeTicks, CastBudget particleBudget, CastBudget blockBudget) {
		this.level = level;
		this.caster = caster;
		this.spellLevel = spellLevel;
		this.pos = pos;
		this.velocity = velocity;
		this.ticksLeft = lifetimeTicks;
		this.particleBudget = particleBudget;
		this.blockBudget = blockBudget;
	}
}
