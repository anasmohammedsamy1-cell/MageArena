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
 * Frog Warrior (44 HP, Intermediate threat, spec 10): armed swamp frog-folk distinct from vanilla
 * {@code minecraft:frog}. Synchronizes visible mouth-tongue extension/retraction and aim pitch with
 * the server-side pull & damage event, and drops {@code mage_arena:toad} via its loot table.
 */
public class FrogWarriorEntity extends Monster {
	private static final EntityDataAccessor<Integer> TONGUE_TICKS =
			SynchedEntityData.defineId(FrogWarriorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TONGUE_DURATION =
			SynchedEntityData.defineId(FrogWarriorEntity.class, EntityDataSerializers.INT);
	/** Fixed-point aim pitch (radians * 1000) so no extra serializer beyond INT is needed. */
	private static final EntityDataAccessor<Integer> TONGUE_PITCH_MRAD =
			SynchedEntityData.defineId(FrogWarriorEntity.class, EntityDataSerializers.INT);

	private int tongueCooldownTicks = 18;
	private int attackCooldownTicks = 0;

	public FrogWarriorEntity(EntityType<? extends FrogWarriorEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.frogWarriorHp)
				.add(Attributes.ARMOR, cfg.frogWarriorArmor)
				.add(Attributes.MOVEMENT_SPEED, 0.29)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.frogWarriorAttackDamage)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.25);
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
		builder.define(TONGUE_DURATION, 14);
		builder.define(TONGUE_PITCH_MRAD, 0);
	}

	public int tongueTicks() {
		return this.entityData.get(TONGUE_TICKS);
	}

	public int tongueDurationTicks() {
		return Math.max(1, this.entityData.get(TONGUE_DURATION));
	}

	public float tonguePitch() {
		return this.entityData.get(TONGUE_PITCH_MRAD) / 1000.0F;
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
		this.getLookControl().setLookAt(target, 35.0F, 35.0F);

		if (dist <= 2.35 && this.attackCooldownTicks <= 0) {
			target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.frogWarriorAttackDamage);
			this.attackCooldownTicks = cfg.frogWarriorAttackCooldownTicks;
			return;
		}

		if (this.tongueCooldownTicks <= 0 && dist > 2.5 && dist <= cfg.frogWarriorTongueRange && this.hasLineOfSight(target)) {
			lashTongue(sl, target, cfg.frogWarriorPullStrength, cfg.frogWarriorTongueDamage);
			this.tongueCooldownTicks = cfg.frogWarriorTongueCooldownTicks;
			return;
		}
		this.getNavigation().moveTo(target, 1.12);
	}

	/**
	 * Pulls target toward this Frog Warrior using bounded velocity while synchronizing the visible
	 * mouth-anchored tongue extension, duration, and vertical aim pitch to every client.
	 */
	public void lashTongue(ServerLevel sl, LivingEntity target, double pullStrength, double damage) {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		int dur = Math.max(6, cfg.frogWarriorTongueDurationTicks);
		double dy = (target.getY() + target.getBbHeight() * 0.5) - (this.getY() + this.getBbHeight() * 0.72);
		double dh = Math.max(0.1, Math.hypot(target.getX() - this.getX(), target.getZ() - this.getZ()));
		float pitch = (float) Math.max(-0.65, Math.min(0.65, -Math.atan2(dy, dh)));

		this.entityData.set(TONGUE_DURATION, dur);
		this.entityData.set(TONGUE_TICKS, dur);
		this.entityData.set(TONGUE_PITCH_MRAD, Math.round(pitch * 1000.0F));

		double[] pull = MobBehaviorMath.scaledDirection(
				target.getX(), target.getY(), target.getZ(),
				this.getX(), this.getY() + 0.35, this.getZ(),
				pullStrength, 0.28);
		target.setDeltaMovement(new Vec3(pull[0], pull[1], pull[2]));
		target.syncVelocity = true;
		if (damage > 0.0) {
			target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) damage);
		}
		sl.playSound(null, this.getX(), this.getY(), this.getZ(),
				SoundEvents.FROG_TONGUE, SoundSource.HOSTILE, 0.95F, 0.92F);
	}
}
