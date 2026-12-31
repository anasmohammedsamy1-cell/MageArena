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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Boggart (25 HP, spec 10): emerges from mud/ground to ambush, strikes, and burrows back
 * without destroying any blocks. Bounded local checks only.
 */
public class BoggartEntity extends Monster {
	private static final EntityDataAccessor<Boolean> BURROWED =
			SynchedEntityData.defineId(BoggartEntity.class, EntityDataSerializers.BOOLEAN);

	private int stateTicks = 0;
	private int burrowCooldownTicks = 40;
	private int attackCooldownTicks = 0;

	public BoggartEntity(EntityType<? extends BoggartEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.boggartHp)
				.add(Attributes.MOVEMENT_SPEED, 0.27)
				.add(Attributes.FOLLOW_RANGE, 20.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.boggartAttackDamage);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.9));
		this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(BURROWED, false);
	}

	public boolean isBurrowed() {
		return this.entityData.get(BURROWED);
	}

	public void setBurrowed(boolean burrowed) {
		this.entityData.set(BURROWED, burrowed);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("BoggartBurrowed", isBurrowed());
		output.putInt("BoggartStateTicks", this.stateTicks);
		output.putInt("BoggartBurrowCooldown", this.burrowCooldownTicks);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setBurrowed(input.getBooleanOr("BoggartBurrowed", false));
		this.stateTicks = input.getIntOr("BoggartStateTicks", 0);
		this.burrowCooldownTicks = input.getIntOr("BoggartBurrowCooldown", 40);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel sl) || !this.isAlive() || this.isNoAi()) {
			return;
		}
		if (this.attackCooldownTicks > 0) {
			this.attackCooldownTicks--;
		}
		if (this.burrowCooldownTicks > 0) {
			this.burrowCooldownTicks--;
		}
		if (this.stateTicks > 0) {
			this.stateTicks--;
		}
		LivingEntity target = this.getTarget();
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;

		if (isBurrowed()) {
			this.getNavigation().stop();
			boolean targetClose = target != null && target.isAlive() && this.distanceTo(target) <= cfg.boggartAmbushRange;
			if (this.stateTicks <= 0 || targetClose) {
				setBurrowed(false);
				this.stateTicks = cfg.boggartSurfaceTicks;
				sl.playSound(null, this.getX(), this.getY(), this.getZ(),
						SoundEvents.SLIME_JUMP, SoundSource.HOSTILE, 0.75F, 0.65F);
			}
			return;
		}

		if (target == null || !target.isAlive() || target.isSpectator()) {
			return;
		}
		double dist = this.distanceTo(target);
		this.getLookControl().setLookAt(target, 30.0F, 30.0F);
		if (dist <= 2.1 && this.attackCooldownTicks <= 0) {
			target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.boggartAttackDamage);
			this.attackCooldownTicks = 22;
			if (this.burrowCooldownTicks <= 0) {
				setBurrowed(true);
				this.stateTicks = cfg.boggartBurrowTicks;
				this.burrowCooldownTicks = cfg.boggartBurrowCooldownTicks;
				sl.playSound(null, this.getX(), this.getY(), this.getZ(),
						SoundEvents.SLIME_JUMP, SoundSource.HOSTILE, 0.6F, 0.5F);
			}
			return;
		}
		this.getNavigation().moveTo(target, 1.15);
	}
}
