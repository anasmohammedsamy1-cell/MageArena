package com.magearena.companion;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;
import java.util.List;

/**
 * Golem companion (crafted from Cobblestone + Amethyst Shard, spec 08/09/10).
 *
 * <p>Follows its owner, hunts hostile {@link Monster} enemies and threats attacking the owner,
 * never targets players, friendly NPCs, Iron Golems, or other companions, and scales HP/damage/armor
 * across Novice (I), Adept (II), and Master (III).
 */
public class GolemCompanionEntity extends AbstractCompanionEntity {
	private static final EntityDataAccessor<Integer> SWING_TICKS =
			SynchedEntityData.defineId(GolemCompanionEntity.class, EntityDataSerializers.INT);

	private int attackCooldownTicks = 0;
	private int scanCooldownTicks = 0;

	public GolemCompanionEntity(EntityType<? extends GolemCompanionEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.golemHpLevel1)
				.add(Attributes.ATTACK_DAMAGE, cfg.golemDamageLevel1)
				.add(Attributes.ARMOR, cfg.golemArmorLevel1)
				.add(Attributes.MOVEMENT_SPEED, cfg.golemMoveSpeed)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.65);
	}

	@Override
	public CompanionType companionType() {
		return CompanionType.GOLEM;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(SWING_TICKS, 0);
	}

	public int swingTicks() {
		return Math.max(0, this.entityData.get(SWING_TICKS));
	}

	@Override
	public void applyLevelStats(int level, boolean healToFull) {
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		double hp = CompanionRules.golemMaxHp(level, cfg.golemHpLevel1, cfg.golemHpLevel2, cfg.golemHpLevel3);
		double dmg = CompanionRules.golemAttackDamage(level, cfg.golemDamageLevel1, cfg.golemDamageLevel2, cfg.golemDamageLevel3);
		double armor = CompanionRules.golemArmor(level, cfg.golemArmorLevel1, cfg.golemArmorLevel2, cfg.golemArmorLevel3);

		AttributeInstance maxHpAttr = this.getAttribute(Attributes.MAX_HEALTH);
		if (maxHpAttr != null) {
			maxHpAttr.setBaseValue(hp);
		}
		AttributeInstance dmgAttr = this.getAttribute(Attributes.ATTACK_DAMAGE);
		if (dmgAttr != null) {
			dmgAttr.setBaseValue(dmg);
		}
		AttributeInstance armorAttr = this.getAttribute(Attributes.ARMOR);
		if (armorAttr != null) {
			armorAttr.setBaseValue(armor);
		}
		AttributeInstance speedAttr = this.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speedAttr != null) {
			speedAttr.setBaseValue(cfg.golemMoveSpeed);
		}
		if (healToFull) {
			this.setHealth((float) hp);
		} else if (this.getHealth() > (float) hp) {
			this.setHealth((float) hp);
		}
	}

	@Override
	public void setTarget(LivingEntity target) {
		if (target != null && !CompanionService.isValidHostileTarget(this, target)) {
			super.setTarget(null);
			return;
		}
		super.setTarget(target);
	}

	@Override
	protected void tickCompanion(ServerLevel level, ServerPlayer owner) {
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		int swing = swingTicks();
		if (swing > 0) {
			this.entityData.set(SWING_TICKS, swing - 1);
		}
		if (this.attackCooldownTicks > 0) {
			this.attackCooldownTicks--;
		}
		if (this.scanCooldownTicks > 0) {
			this.scanCooldownTicks--;
		}

		LivingEntity current = this.getTarget();
		if (current != null && (!CompanionService.isValidHostileTarget(this, current)
				|| current.level() != level
				|| this.distanceToSqr(current) > (cfg.golemAggroRange + 6.0) * (cfg.golemAggroRange + 6.0))) {
			current = null;
			this.setTarget(null);
		}

		if (current == null && this.scanCooldownTicks <= 0) {
			this.scanCooldownTicks = cfg.golemScanIntervalTicks;
			current = findHostileTarget(level, owner, cfg.golemAggroRange);
			if (current != null) {
				this.setTarget(current);
			}
		}

		// Keep close if owner leaves far behind, even mid-combat.
		if (owner.level() == level && CompanionRules.shouldTeleportToOwner(this.distanceToSqr(owner), cfg.teleportDistance)) {
			this.setTarget(null);
			followOrTeleportToOwner(level, owner, 1.1);
			return;
		}

		if (current != null && current.isAlive() && current.getHealth() > 0.01F) {
			this.getLookControl().setLookAt(current, 30.0F, 30.0F);
			double dist = this.distanceTo(current);
			if (dist <= cfg.golemAttackReach && this.attackCooldownTicks <= 0) {
				performMeleeAttack(level, current, cfg);
				return;
			}
			this.getNavigation().moveTo(current, 1.15);
			return;
		}

		followOrTeleportToOwner(level, owner, 1.05);
	}

	/** Performs one server-authoritative melee punch and awards XP once if it kills the target. */
	public boolean performMeleeAttack(ServerLevel level, LivingEntity target, MageArenaConfig.Companions cfg) {
		if (!CompanionService.isValidHostileTarget(this, target)) {
			return false;
		}
		float damage = (float) CompanionRules.golemAttackDamage(
				companionLevel(), cfg.golemDamageLevel1, cfg.golemDamageLevel2, cfg.golemDamageLevel3);
		boolean hurt = target.hurtServer(level, level.damageSources().mobAttack(this), damage);
		this.attackCooldownTicks = cfg.golemAttackCooldownTicks;
		this.entityData.set(SWING_TICKS, 10);
		level.playSound(null, this.getX(), this.getY(), this.getZ(),
				CompanionService.stoneHitSound(), SoundSource.NEUTRAL, 0.9F, 0.85F);
		level.playSound(null, this.getX(), this.getY(), this.getZ(),
				SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.45F, 1.25F);
		if (hurt && target.getHealth() <= 0.01F) {
			CompanionService.creditKillXp(level, this, target);
			this.setTarget(null);
		}
		return hurt;
	}

	private LivingEntity findHostileTarget(ServerLevel level, ServerPlayer owner, double range) {
		LivingEntity attacker = owner.getLastHurtByMob();
		if (attacker != null && attacker.level() == level
				&& CompanionService.isValidHostileTarget(this, attacker)
				&& this.distanceToSqr(attacker) <= range * range) {
			return attacker;
		}
		AABB box = this.getBoundingBox().inflate(range, 6.0, range);
		List<Monster> candidates = level.getEntitiesOfClass(Monster.class, box,
				mob -> CompanionService.isValidHostileTarget(this, mob));
		return candidates.stream()
				.min(Comparator.comparingDouble(this::distanceToSqr))
				.orElse(null);
	}
}
