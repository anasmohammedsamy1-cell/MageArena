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
 * Frog Warrior (30 HP, spec 10): armed swamp frog-folk distinct from vanilla minecraft:frog.
 * Uses a tongue-lash pull with cooldown and drops mage_arena:toad via its loot table.
 */
public class FrogWarriorEntity extends Monster {
	private static final EntityDataAccessor<Integer> TONGUE_TICKS =
			SynchedEntityData.defineId(FrogWarriorEntity.class, EntityDataSerializers.INT);

	private int tongueCooldownTicks = 30;
	private int attackCooldownTicks = 0;

	public FrogWarriorEntity(EntityType<? extends FrogWarriorEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.frogWarriorHp)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.FOLLOW_RANGE, 22.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.frogWarriorAttackDamage);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.95));
		this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(TONGUE_TICKS, 0);
	}

	public int tongueTicks() {
		return this.entityData.get(TONGUE_TICKS);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel sl) || !this.isAlive() || this.isNoAi()) {
			return;
		}
		if (this.tongueCooldownTicks > 0) {
			this.tongueCooldownTicks--;
		}
		if (this.attackCooldownTicks > 0) {
			this.attackCooldownTicks--;
		}
		int tTicks = tongueTicks();
		if (tTicks > 0) {
			this.entityData.set(TONGUE_TICKS, tTicks - 1);
		}
		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive() || target.isSpectator()) {
			return;
		}
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		double dist = this.distanceTo(target);
		this.getLookControl().setLookAt(target, 30.0F, 30.0F);

		if (dist <= 2.2 && this.attackCooldownTicks <= 0) {
			target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.frogWarriorAttackDamage);
			this.attackCooldownTicks = 22;
			return;
		}

		if (this.tongueCooldownTicks <= 0 && dist > 2.6 && dist <= cfg.frogWarriorTongueRange && this.hasLineOfSight(target)) {
			lashTongue(sl, target, cfg.frogWarriorPullStrength, cfg.frogWarriorAttackDamage * 0.5);
			this.tongueCooldownTicks = cfg.frogWarriorTongueCooldownTicks;
			this.entityData.set(TONGUE_TICKS, 10);
			return;
		}
		this.getNavigation().moveTo(target, 1.08);
	}

	/** Pulls target gently toward this Frog Warrior using bounded velocity. */
	public void lashTongue(ServerLevel sl, LivingEntity target, double pullStrength, double damage) {
		double[] pull = MobBehaviorMath.scaledDirection(
				target.getX(), target.getY(), target.getZ(),
				this.getX(), this.getY() + 0.3, this.getZ(),
				pullStrength, 0.22);
		target.setDeltaMovement(new Vec3(pull[0], pull[1], pull[2]));
		target.syncVelocity = true;
		if (damage > 0.0) {
			target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) damage);
		}
		sl.playSound(null, this.getX(), this.getY(), this.getZ(),
				SoundEvents.FROG_TONGUE, SoundSource.HOSTILE, 0.9F, 0.95F);
	}
}
