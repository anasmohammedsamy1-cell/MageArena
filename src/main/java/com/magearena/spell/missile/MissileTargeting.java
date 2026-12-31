package com.magearena.spell.missile;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Who Magic Missile may hit (spec 05, human decision for fix pass 2). The player never aims. Filters are config flags.
 * Players are valid only when the pvp rule is on. Bosses are always valid. Villagers, tamed mobs and passive mobs
 * are excluded unless their flag is set.
 */
final class MissileTargeting {
	private MissileTargeting() {
	}

	/** Whether this living entity may be a Magic Missile target for this player caster right now. */
	static boolean isValid(ServerLevel level, ServerPlayer caster, LivingEntity e) {
		return isValid(level, caster, e, false);
	}

	/** Whether this living entity may be a Magic Missile target for this caster right now. */
	static boolean isValid(ServerLevel level, Entity caster, LivingEntity e, boolean mobCaster) {
		if (!e.isAlive() || e.isSpectator() || (caster != null && e.getUUID().equals(caster.getUUID()))) {
			return false;
		}
		if (mobCaster) {
			if (e instanceof ServerPlayer) {
				return true;
			}
			if (e.getType().getCategory() == MobCategory.MONSTER || SpellRules.isBoss(e)) {
				return false;
			}
			return e instanceof Mob mob && caster != null && mob.getTarget() == caster;
		}
		MageArenaConfig.MagicMissile mm = ConfigManager.get().spells.magicMissile;
		if (e instanceof ServerPlayer) {
			return SpellRules.mayDamage(level, e); // pvp rule only
		}
		if (isTamed(e)) {
			return mm.targetTamed;
		}
		if (e instanceof AbstractVillager) {
			return mm.targetVillagers;
		}
		if (SpellRules.isBoss(e)) {
			return true;
		}
		if (e.getType().getCategory() == MobCategory.MONSTER) {
			return mm.targetHostile;
		}
		if (e instanceof Mob mob && caster != null && mob.getTarget() == caster) {
			return mm.targetAggroOnCaster;
		}
		return mm.targetPassive;
	}

	private static boolean isTamed(Entity e) {
		if (e instanceof TamableAnimal tamable) {
			return tamable.isTame();
		}
		return e instanceof OwnableEntity owned && owned.getOwner() != null;
	}

	/** Valid targets within {@code range} of {@code origin} that are not behind a wall, nearest first. */
	static List<LivingEntity> nearest(ServerLevel level, ServerPlayer caster, Vec3 origin, double range) {
		return nearest(level, caster, origin, range, false);
	}

	/** Valid targets within {@code range} of {@code origin} that are not behind a wall, nearest first. */
	static List<LivingEntity> nearest(ServerLevel level, Entity caster, Vec3 origin, double range, boolean mobCaster) {
		AABB box = AABB.ofSize(origin, range * 2, range * 2, range * 2);
		double maxDistSq = range * range;
		return level.getEntitiesOfClass(LivingEntity.class, box, e ->
						e.position().distanceToSqr(origin) <= maxDistSq
						&& isValid(level, caster, e, mobCaster)
						&& hasLineOfSight(level, origin, e))
				.stream()
				.sorted(Comparator.comparingDouble(e -> e.distanceToSqr(origin)))
				.toList();
	}

	/** Resolves a locked target. Returns null if it died, left the range, or is no longer valid. */
	static LivingEntity resolve(ServerLevel level, ServerPlayer caster, UUID id, Vec3 origin, double range) {
		return resolve(level, caster, id, origin, range, false);
	}

	/** Resolves a locked target. Returns null if it died, left the range, or is no longer valid. */
	static LivingEntity resolve(ServerLevel level, Entity caster, UUID id, Vec3 origin, double range, boolean mobCaster) {
		if (id == null) {
			return null;
		}
		if (!(level.getEntity(id) instanceof LivingEntity living)) {
			return null;
		}
		if (living.position().distanceToSqr(origin) > range * range) {
			return null;
		}
		return isValid(level, caster, living, mobCaster) && hasLineOfSight(level, origin, living) ? living : null;
	}

	static Vec3 aimPoint(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.5, 0);
	}

	/** Line of sight from origin to the entity's centre. Only block colliders count; the target is the clip context entity. */
	static boolean hasLineOfSight(ServerLevel level, Vec3 origin, LivingEntity e) {
		HitResult hit = level.clip(new ClipContext(origin, aimPoint(e), ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, e));
		return hit.getType() == HitResult.Type.MISS;
	}
}
