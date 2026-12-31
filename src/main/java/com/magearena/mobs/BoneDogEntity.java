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

/** Bone Dog (30 HP, spec 10): fast skeletal hound with distinct circle/strafe then leap phases. */
public class BoneDogEntity extends Monster {
	private static final EntityDataAccessor<Boolean> LEAPING =
			SynchedEntityData.defineId(BoneDogEntity.class, EntityDataSerializers.BOOLEAN);

	private int leapCooldownTicks = 25;
	private int attackCooldownTicks = 0;
	private int leapAirTicks = 0;
	private boolean clockwise = true;

	public BoneDogEntity(EntityType<? extends BoneDogEntity> type, Level level) {
		super(type, level);
		this.clockwise = this.getRandom().nextBoolean();
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.boneDogHp)
				.add(Attributes.MOVEMENT_SPEED, cfg.boneDogSpeed)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.boneDogAttackDamage);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(LEAPING, false);
	}

	public boolean isLeaping() {
		return this.entityData.get(LEAPING);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel sl) || !this.isAlive() || this.isNoAi()) {
			return;
		}
		if (this.leapCooldownTicks > 0) {
			this.leapCooldownTicks--;
		}
		if (this.attackCooldownTicks > 0) {
			this.attackCooldownTicks--;
		}
		if (this.leapAirTicks > 0) {
			this.leapAirTicks--;
			if (this.leapAirTicks == 0 || this.onGround()) {
				this.entityData.set(LEAPING, false);
			}
		}
		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive() || target.isSpectator()) {
			return;
		}
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		double dist = this.distanceTo(target);
		this.getLookControl().setLookAt(target, 30.0F, 30.0F);

		if (dist <= 2.1 && this.attackCooldownTicks <= 0) {
			target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.boneDogAttackDamage);
			this.attackCooldownTicks = 20;
			this.clockwise = !this.clockwise;
			return;
		}

		if (this.onGround() && this.leapCooldownTicks <= 0 && dist <= cfg.boneDogLeapRange && dist >= 2.2) {
			double[] v = MobBehaviorMath.scaledDirection(
					this.getX(), this.getY(), this.getZ(),
					target.getX(), target.getY() + 0.4, target.getZ(),
					cfg.boneDogLeapVelocity, 0.34);
			this.setDeltaMovement(new Vec3(v[0], v[1], v[2]));
			this.syncVelocity = true;
			this.entityData.set(LEAPING, true);
			this.leapAirTicks = 18;
			this.leapCooldownTicks = cfg.boneDogLeapCooldownTicks;
			sl.playSound(null, this.getX(), this.getY(), this.getZ(),
					SoundEvents.SLIME_JUMP, SoundSource.HOSTILE, 0.65F, 1.35F);
			return;
		}

		// Circle/strafe around the target before leaping.
		double[] circle = MobBehaviorMath.boneDogCircleVector(
				this.getX(), this.getZ(), target.getX(), target.getZ(), cfg.boneDogCircleRange, this.clockwise);
		this.getNavigation().moveTo(
				this.getX() + circle[0] * 3.0,
				target.getY(),
				this.getZ() + circle[1] * 3.0,
				1.18);
	}
}
