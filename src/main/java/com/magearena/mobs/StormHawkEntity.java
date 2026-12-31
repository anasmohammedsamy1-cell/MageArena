package com.magearena.mobs;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Storm Hawk (24 HP, spec 10): aerial dive attacker applying bounded wind-push knockback.
 */
public class StormHawkEntity extends Monster {
	private static final EntityDataAccessor<Boolean> DIVING =
			SynchedEntityData.defineId(StormHawkEntity.class, EntityDataSerializers.BOOLEAN);

	private int diveCooldownTicks = 25;
	private int diveTicks = 0;
	private int attackCooldownTicks = 0;

	public StormHawkEntity(EntityType<? extends StormHawkEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.stormHawkHp)
				.add(Attributes.MOVEMENT_SPEED, 0.34)
				.add(Attributes.FOLLOW_RANGE, 28.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.stormHawkAttackDamage);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1.0));
		this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 16.0F));
		this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DIVING, false);
	}

	public boolean isDiving() {
		return this.entityData.get(DIVING);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel sl) || !this.isAlive() || this.isNoAi()) {
			return;
		}
		this.resetFallDistance();
		if (this.diveCooldownTicks > 0) {
			this.diveCooldownTicks--;
		}
		if (this.attackCooldownTicks > 0) {
			this.attackCooldownTicks--;
		}
		if (this.diveTicks > 0) {
			this.diveTicks--;
			if (this.diveTicks == 0) {
				this.entityData.set(DIVING, false);
			}
		}
		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive() || target.isSpectator()) {
			return;
		}
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		double dist = this.distanceTo(target);
		this.getLookControl().setLookAt(target, 35.0F, 35.0F);

		if (dist <= 2.4 && this.attackCooldownTicks <= 0) {
			target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.stormHawkAttackDamage);
			applyWindPush(sl, target, cfg.stormHawkWindPushStrength, cfg.stormHawkMaxLaunchVelocity);
			this.attackCooldownTicks = 24;
			this.entityData.set(DIVING, false);
			return;
		}

		if (this.diveCooldownTicks <= 0 && dist <= cfg.stormHawkDiveTriggerRange && dist >= 3.0) {
			double[] v = MobBehaviorMath.scaledDirection(
					this.getX(), this.getY(), this.getZ(),
					target.getX(), target.getY() + 0.6, target.getZ(),
					cfg.stormHawkDiveSpeed, 0.14);
			this.setDeltaMovement(new Vec3(v[0], v[1], v[2]));
			this.syncVelocity = true;
			this.entityData.set(DIVING, true);
			this.diveTicks = 24;
			this.diveCooldownTicks = cfg.stormHawkDiveCooldownTicks;
			sl.playSound(null, this.getX(), this.getY(), this.getZ(),
					SoundEvents.WIND_CHARGE_BURST, SoundSource.HOSTILE, 0.65F, 1.4F);
			return;
		}
		this.getNavigation().moveTo(target, 1.15);
	}

	/** Applies bounded wind knockback away from the diving hawk. */
	public void applyWindPush(ServerLevel sl, LivingEntity target, double strength, double maxMagnitude) {
		double[] away = MobBehaviorMath.retreatOffset(target.getX(), target.getZ(), this.getX(), this.getZ(), strength);
		double[] clamped = MobBehaviorMath.clampHorizontalVelocity(away[0], 0.28, away[1], maxMagnitude);
		target.setDeltaMovement(new Vec3(clamped[0], clamped[1], clamped[2]));
		target.syncVelocity = true;
		sl.playSound(null, target.getX(), target.getY(), target.getZ(),
				SoundEvents.WIND_CHARGE_BURST, SoundSource.HOSTILE, 0.55F, 1.15F);
	}
}
