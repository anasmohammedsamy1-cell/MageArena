package com.magearena.mobs;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import net.minecraft.core.particles.ParticleTypes;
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
 * Bone Dog (32 HP, Common threat, spec 10): fast quadrupedal skeletal hound that circles its
 * target then executes a true ballistic leap aimed at the target's actual 3D position.
 * Navigation is explicitly stopped during airborne leap frames so it never cancels the arc.
 */
public class BoneDogEntity extends Monster {
	private static final EntityDataAccessor<Boolean> LEAPING =
			SynchedEntityData.defineId(BoneDogEntity.class, EntityDataSerializers.BOOLEAN);

	private int leapCooldownTicks = 12;
	private int attackCooldownTicks = 0;
	private int leapAirTicks = 0;
	private int leapGraceTicks = 0;
	private boolean clockwise = true;

	public BoneDogEntity(EntityType<? extends BoneDogEntity> type, Level level) {
		super(type, level);
		this.clockwise = this.getRandom().nextBoolean();
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.boneDogHp)
				.add(Attributes.ARMOR, cfg.boneDogArmor)
				.add(Attributes.MOVEMENT_SPEED, cfg.boneDogSpeed)
				.add(Attributes.FOLLOW_RANGE, 26.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.boneDogAttackDamage);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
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

	/** Launches a ballistic leap toward {@code target}'s actual position without teleporting. */
	public boolean performBallisticLeap(ServerLevel sl, LivingEntity target) {
		if (target == null || !target.isAlive() || isLeaping()) {
			return false;
		}
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		double[] v = MobBehaviorMath.ballisticLeapVelocity(
				this.getX(), this.getY(), this.getZ(),
				target.getX(), target.getY() + target.getBbHeight() * 0.25, target.getZ(),
				cfg.boneDogLeapVelocity, cfg.boneDogLeapMinLift, cfg.boneDogLeapMaxLift);
		this.getNavigation().stop();
		this.setDeltaMovement(new Vec3(v[0], v[1], v[2]));
		this.syncVelocity = true;
		this.entityData.set(LEAPING, true);
		this.leapAirTicks = 24;
		this.leapGraceTicks = 3;
		this.leapCooldownTicks = cfg.boneDogLeapCooldownTicks;
		sl.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.2, this.getZ(), 6, 0.25, 0.1, 0.25, 0.04);
		sl.playSound(null, this.getX(), this.getY(), this.getZ(),
				SoundEvents.SLIME_JUMP, SoundSource.HOSTILE, 0.8F, 1.3F);
		return true;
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
		if (this.leapGraceTicks > 0) {
			this.leapGraceTicks--;
		}

		LivingEntity target = this.getTarget();
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;

		// While airborne on a leap, prevent ground navigation from overriding the ballistic velocity.
		if (this.leapAirTicks > 0) {
			this.leapAirTicks--;
			this.getNavigation().stop();
			if (target != null && target.isAlive() && !target.isSpectator()
					&& this.distanceTo(target) <= 2.3 && this.attackCooldownTicks <= 0) {
				target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.boneDogAttackDamage);
				this.attackCooldownTicks = cfg.boneDogAttackCooldownTicks;
				this.clockwise = !this.clockwise;
			}
			if (this.leapAirTicks == 0 || (this.leapGraceTicks <= 0 && this.onGround())) {
				this.entityData.set(LEAPING, false);
				this.leapAirTicks = 0;
			}
			return;
		}

		if (target == null || !target.isAlive() || target.isSpectator()) {
			return;
		}
		double dist = this.distanceTo(target);
		this.getLookControl().setLookAt(target, 35.0F, 35.0F);

		if (dist <= 2.2 && this.attackCooldownTicks <= 0) {
			target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.boneDogAttackDamage);
			this.attackCooldownTicks = cfg.boneDogAttackCooldownTicks;
			this.clockwise = !this.clockwise;
			return;
		}

		if (this.onGround() && this.leapCooldownTicks <= 0 && dist <= cfg.boneDogLeapRange
				&& dist >= 2.1 && this.hasLineOfSight(target)) {
			performBallisticLeap(sl, target);
			return;
		}

		// Circle/strafe around the target before leaping.
		double[] circle = MobBehaviorMath.boneDogCircleVector(
				this.getX(), this.getZ(), target.getX(), target.getZ(), cfg.boneDogCircleRange, this.clockwise);
		this.getNavigation().moveTo(
				this.getX() + circle[0] * 3.0,
				target.getY(),
				this.getZ() + circle[1] * 3.0,
				1.24);
	}
}
