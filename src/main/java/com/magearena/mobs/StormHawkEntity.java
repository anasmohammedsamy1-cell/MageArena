package com.magearena.mobs;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Storm Hawk (42 HP, Rare Elite threat, spec 10): genuine 3D flying predator using
 * {@link FlyingMoveControl}, {@link FlyingPathNavigation}, zero-gravity cruising/circling,
 * altitude maintenance, aerial swoop-dives, recovery climbs, synchronized flight pitch/banking,
 * and stronger bounded wind-charge-like knockback.
 */
public class StormHawkEntity extends Monster {
	private static final EntityDataAccessor<Boolean> DIVING =
			SynchedEntityData.defineId(StormHawkEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> AIRBORNE =
			SynchedEntityData.defineId(StormHawkEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> PITCH_MRAD =
			SynchedEntityData.defineId(StormHawkEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> BANK_MRAD =
			SynchedEntityData.defineId(StormHawkEntity.class, EntityDataSerializers.INT);

	private int diveCooldownTicks = 20;
	private int diveTicks = 0;
	private int recoverTicks = 0;
	private int attackCooldownTicks = 0;
	private double orbitAngle = 0.0;
	private double orbitSign = 1.0;

	public StormHawkEntity(EntityType<? extends StormHawkEntity> type, Level level) {
		super(type, level);
		this.moveControl = new FlyingMoveControl(this, 24, true);
		this.setNoGravity(true);
		this.orbitAngle = this.getRandom().nextDouble() * Math.PI * 2.0;
		this.orbitSign = this.getRandom().nextBoolean() ? 1.0 : -1.0;
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
		nav.setCanFloat(true);
		return nav;
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.stormHawkHp)
				.add(Attributes.ARMOR, cfg.stormHawkArmor)
				.add(Attributes.FLYING_SPEED, cfg.stormHawkFlyingSpeed)
				.add(Attributes.MOVEMENT_SPEED, 0.34)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.stormHawkAttackDamage)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.2);
	}

	@Override
	protected void registerGoals() {
		// Deliberately NO WaterAvoidingRandomStrollGoal: Storm Hawk patrols & fights in 3D airspace.
		this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 20.0F));
		this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DIVING, false);
		builder.define(AIRBORNE, true);
		builder.define(PITCH_MRAD, 0);
		builder.define(BANK_MRAD, 0);
	}

	public boolean isDiving() {
		return this.entityData.get(DIVING);
	}

	public boolean isAirborne() {
		return this.entityData.get(AIRBORNE);
	}

	public float flightPitch() {
		return this.entityData.get(PITCH_MRAD) / 1000.0F;
	}

	public float flightBank() {
		return this.entityData.get(BANK_MRAD) / 1000.0F;
	}

	private void updateFlightVisuals(Vec3 vel, float bank) {
		double horiz = Math.max(0.01, Math.hypot(vel.x, vel.z));
		float pitch = (float) Math.max(-0.75, Math.min(0.85, -Math.atan2(vel.y, horiz)));
		this.entityData.set(AIRBORNE, !this.onGround() || vel.y > 0.04);
		this.entityData.set(PITCH_MRAD, Math.round(pitch * 1000.0F));
		this.entityData.set(BANK_MRAD, Math.round(Math.max(-0.55F, Math.min(0.55F, bank)) * 1000.0F));
	}

	private double groundBelowY(ServerLevel sl) {
		BlockPos.MutableBlockPos cursor = this.blockPosition().mutable();
		for (int i = 0; i < 16; i++) {
			cursor.move(0, -1, 0);
			if (!sl.isLoaded(cursor)) {
				break;
			}
			if (!sl.getBlockState(cursor).getCollisionShape(sl, cursor).isEmpty()) {
				return cursor.getY() + 1.0;
			}
		}
		return this.getY() - 5.5;
	}

	private double safeTargetAltitude(ServerLevel sl, double desiredY) {
		// Respect solid ceilings directly overhead so the hawk doesn't wedge into caves/trees.
		BlockPos.MutableBlockPos probe = BlockPos.containing(this.getX(), this.getY() + 1.0, this.getZ()).mutable();
		for (int i = 0; i < 5; i++) {
			if (!sl.isLoaded(probe) || !sl.getBlockState(probe).getCollisionShape(sl, probe).isEmpty()) {
				return Math.min(desiredY, probe.getY() - 1.2);
			}
			probe.move(0, 1, 0);
		}
		return desiredY;
	}

	private void steerToward(Vec3 desiredPos, double speed, float bank) {
		Vec3 diff = desiredPos.subtract(this.position());
		double dist = diff.length();
		if (dist < 1e-3) {
			return;
		}
		Vec3 desiredVel = diff.scale(speed / dist);
		Vec3 cur = this.getDeltaMovement();
		Vec3 blended = new Vec3(
				cur.x + (desiredVel.x - cur.x) * 0.24,
				cur.y + (desiredVel.y - cur.y) * 0.24,
				cur.z + (desiredVel.z - cur.z) * 0.24);
		this.setDeltaMovement(blended);
		this.syncVelocity = true;
		float targetYaw = (float) (Math.atan2(blended.z, blended.x) * (180.0 / Math.PI)) - 90.0F;
		this.setYRot(targetYaw);
		this.yBodyRot = targetYaw;
		this.yHeadRot = targetYaw;
		updateFlightVisuals(blended, bank);
	}

	/** Starts an airborne swoop dive aimed at {@code target}. */
	public boolean startDive(ServerLevel sl, LivingEntity target) {
		if (target == null || !target.isAlive()) {
			return false;
		}
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		double[] v = MobBehaviorMath.scaledDirection(
				this.getX(), this.getY(), this.getZ(),
				target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
				cfg.stormHawkDiveSpeed, -0.05);
		Vec3 diveVel = new Vec3(v[0], v[1], v[2]);
		this.setNoGravity(true);
		this.setDeltaMovement(diveVel);
		this.syncVelocity = true;
		this.entityData.set(DIVING, true);
		this.entityData.set(AIRBORNE, true);
		this.diveTicks = 26;
		this.diveCooldownTicks = cfg.stormHawkDiveCooldownTicks;
		updateFlightVisuals(diveVel, 0.0F);
		sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 0.4, this.getZ(), 8, 0.35, 0.2, 0.35, 0.08);
		sl.playSound(null, this.getX(), this.getY(), this.getZ(),
				SoundEvents.WIND_CHARGE_BURST, SoundSource.HOSTILE, 0.85F, 1.35F);
		return true;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel sl) || !this.isAlive() || this.isNoAi()) {
			return;
		}
		this.setNoGravity(true);
		this.resetFallDistance();
		if (this.diveCooldownTicks > 0) {
			this.diveCooldownTicks--;
		}
		if (this.attackCooldownTicks > 0) {
			this.attackCooldownTicks--;
		}
		if (this.recoverTicks > 0) {
			this.recoverTicks--;
		}

		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		LivingEntity target = this.getTarget();
		double cruiseAlt = cfg.stormHawkCruiseAltitude;
		double flySpeed = cfg.stormHawkFlyingSpeed;

		// Active aerial dive state: swoop straight toward target & strike with strong bounded wind push.
		if (this.diveTicks > 0) {
			this.diveTicks--;
			if (target != null && target.isAlive() && !target.isSpectator()) {
				double dist = this.distanceTo(target);
				if (dist <= 2.6 && this.attackCooldownTicks <= 0) {
					target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.stormHawkAttackDamage);
					applyWindPush(sl, target, cfg.stormHawkWindPushStrength, cfg.stormHawkMaxLaunchVelocity);
					this.attackCooldownTicks = cfg.stormHawkAttackCooldownTicks;
					this.diveTicks = 0;
					this.recoverTicks = 28;
					this.entityData.set(DIVING, false);
					// Pull up cleanly back into airspace after striking!
					this.setDeltaMovement(new Vec3(this.getDeltaMovement().x * 0.6, 0.36, this.getDeltaMovement().z * 0.6));
					this.syncVelocity = true;
					return;
				}
				steerToward(target.position().add(0.0, target.getBbHeight() * 0.45, 0.0), cfg.stormHawkDiveSpeed, 0.0F);
			}
			if (this.diveTicks == 0) {
				this.entityData.set(DIVING, false);
				this.recoverTicks = 20;
			}
			return;
		}

		// Passive aerial patrolling when idle: maintain cruising altitude and circle smoothly overhead.
		if (target == null || !target.isAlive() || target.isSpectator()) {
			this.orbitAngle += 0.045 * this.orbitSign;
			double desiredY = safeTargetAltitude(sl, groundBelowY(sl) + cruiseAlt);
			Vec3 patrol = new Vec3(
					this.getX() + Math.cos(this.orbitAngle) * 3.5,
					desiredY,
					this.getZ() + Math.sin(this.orbitAngle) * 3.5);
			steerToward(patrol, flySpeed * 0.62, (float) (0.28 * this.orbitSign));
			return;
		}

		this.getLookControl().setLookAt(target, 40.0F, 40.0F);
		double dist = this.distanceTo(target);
		double targetAlt = safeTargetAltitude(sl, target.getY() + cruiseAlt);

		// Post-dive climb recovery so the hawk always returns to commanding airspace.
		if (this.recoverTicks > 0 || this.getY() < target.getY() + 2.2) {
			this.orbitAngle += 0.075 * this.orbitSign;
			Vec3 climbPos = new Vec3(
					target.getX() + Math.cos(this.orbitAngle) * cfg.stormHawkOrbitRadius,
					targetAlt,
					target.getZ() + Math.sin(this.orbitAngle) * cfg.stormHawkOrbitRadius);
			steerToward(climbPos, flySpeed * 0.92, (float) (0.36 * this.orbitSign));
			return;
		}

		// Dive when high enough and within trigger range with clear line of sight.
		if (this.diveCooldownTicks <= 0 && dist <= cfg.stormHawkDiveTriggerRange && dist >= 3.2 && this.hasLineOfSight(target)) {
			startDive(sl, target);
			return;
		}

		// Orbit gracefully overhead while waiting for dive cooldown.
		this.orbitAngle += 0.065 * this.orbitSign;
		Vec3 orbitPos = new Vec3(
				target.getX() + Math.cos(this.orbitAngle) * cfg.stormHawkOrbitRadius,
				targetAlt,
				target.getZ() + Math.sin(this.orbitAngle) * cfg.stormHawkOrbitRadius);
		steerToward(orbitPos, flySpeed * 0.85, (float) (0.38 * this.orbitSign));
	}

	/**
	 * Applies stronger, bounded wind-charge-like knockback away from the diving hawk.
	 * Preserves the 3-argument signature used by existing tests while using configurable vertical lift.
	 */
	public void applyWindPush(ServerLevel sl, LivingEntity target, double strength, double maxMagnitude) {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		double[] clamped = MobBehaviorMath.computeStormHawkWindPush(
				this.getX(), this.getZ(), target.getX(), target.getZ(),
				strength, cfg.stormHawkWindVerticalLift, maxMagnitude);
		target.setDeltaMovement(new Vec3(clamped[0], clamped[1], clamped[2]));
		target.syncVelocity = true;
		sl.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY() + 0.6, target.getZ(), 10, 0.45, 0.3, 0.45, 0.12);
		sl.playSound(null, target.getX(), target.getY(), target.getZ(),
				SoundEvents.WIND_CHARGE_BURST, SoundSource.HOSTILE, 0.9F, 1.05F);
	}
}
