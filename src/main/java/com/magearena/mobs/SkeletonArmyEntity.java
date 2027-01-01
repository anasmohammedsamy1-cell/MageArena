package com.magearena.mobs;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Skeleton Army variant (24 HP, armor 4, spec 10): coordinates nearby Skeleton Army allies into bounded
 * pack/surround engagements without recursive spawning.
 */
public class SkeletonArmyEntity extends Skeleton {
	private int rallyCooldownTicks = 40;

	public SkeletonArmyEntity(EntityType<? extends SkeletonArmyEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.skeletonArmyHp)
				.add(Attributes.ARMOR, cfg.skeletonArmyArmor)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.15)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.skeletonPackAttackDamage);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel sl) || !this.isAlive() || this.isNoAi()) {
			return;
		}
		if (this.rallyCooldownTicks > 0) {
			this.rallyCooldownTicks--;
			return;
		}
		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive() || target.isSpectator()) {
			return;
		}
		this.rallyCooldownTicks = 60;
		rallyNearbyAllies(sl, target);
	}

	/** Bounded nearby ally rally (no spawning, capped by mobs.skeletonPackMaxAllies). */
	public int rallyNearbyAllies(ServerLevel sl, LivingEntity target) {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		double r = cfg.skeletonPackRallyRange;
		int maxAllies = MobBehaviorMath.clampPackAllies(cfg.skeletonPackMaxAllies, cfg.skeletonPackMaxAllies);
		AABB box = this.getBoundingBox().inflate(r, 4.0, r);
		List<SkeletonArmyEntity> allies = sl.getEntitiesOfClass(SkeletonArmyEntity.class, box,
				ally -> ally != this && ally.isAlive() && ally.getTarget() == null);
		int rallied = 0;
		for (int i = 0; i < allies.size() && rallied < maxAllies; i++) {
			SkeletonArmyEntity ally = allies.get(i);
			ally.setTarget(target);
			double angle = (2.0 * Math.PI * i) / Math.max(1, maxAllies);
			double fx = target.getX() + Math.cos(angle) * 2.5;
			double fz = target.getZ() + Math.sin(angle) * 2.5;
			ally.getNavigation().moveTo(fx, target.getY(), fz, 1.15);
			rallied++;
		}
		return rallied;
	}
}
