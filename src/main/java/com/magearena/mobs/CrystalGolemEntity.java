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
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * Crystal Golem (130 HP, 2.2x3.75m, Rare Elite threat, spec 10): enormous armored stone-and-amethyst
 * brute that shatters into shards ONCE at low HP, hiding its shoulder/back/forearm crystals afterward.
 */
public class CrystalGolemEntity extends Monster {
	private static final EntityDataAccessor<Boolean> SHATTERED =
			SynchedEntityData.defineId(CrystalGolemEntity.class, EntityDataSerializers.BOOLEAN);

	private int attackCooldownTicks = 0;

	public CrystalGolemEntity(EntityType<? extends CrystalGolemEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.crystalGolemHp)
				.add(Attributes.MOVEMENT_SPEED, 0.21)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.crystalGolemAttackDamage)
				.add(Attributes.ARMOR, cfg.crystalGolemArmor)
				.add(Attributes.ARMOR_TOUGHNESS, cfg.crystalGolemToughness)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.95);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 16.0F));
		this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(SHATTERED, false);
	}

	public boolean hasShattered() {
		return this.entityData.get(SHATTERED);
	}

	private void setShattered(boolean shattered) {
		this.entityData.set(SHATTERED, shattered);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("CrystalGolemShattered", hasShattered());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setShattered(input.getBooleanOr("CrystalGolemShattered", false));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && this.isAlive()) {
			checkShatter(level);
		}
		return hurt;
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
		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive() || target.isSpectator()) {
			return;
		}
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		this.getLookControl().setLookAt(target, 20.0F, 20.0F);
		if (this.distanceTo(target) <= cfg.crystalGolemAttackReach && this.attackCooldownTicks <= 0) {
			target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.crystalGolemAttackDamage);
			this.attackCooldownTicks = cfg.crystalGolemAttackCooldownTicks;
			sl.playSound(null, this.getX(), this.getY(), this.getZ(),
					SoundEvents.STONE_HIT, SoundSource.HOSTILE, 1.1F, 0.55F);
			return;
		}
		this.getNavigation().moveTo(target, 1.0);
	}

	/** Triggers the low-HP shard shatter exactly once across the entity's lifetime. */
	public boolean checkShatter(ServerLevel sl) {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		if (!MobBehaviorMath.shouldCrystalGolemShatter(
				hasShattered(), this.getHealth(), this.getMaxHealth(), cfg.crystalGolemShatterHpFraction)) {
			return false;
		}
		setShattered(true);
		double radius = cfg.crystalGolemShatterRadius;
		double rSq = radius * radius;
		AABB box = this.getBoundingBox().inflate(radius);
		for (LivingEntity entity : sl.getEntitiesOfClass(LivingEntity.class, box)) {
			if (entity == this || !entity.isAlive() || entity.isSpectator()) {
				continue;
			}
			if (entity.distanceToSqr(this) <= rSq && cfg.crystalGolemShatterDamage > 0.0) {
				entity.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.crystalGolemShatterDamage);
			}
		}
		int shards = Math.max(0, Math.min(12, cfg.crystalGolemShatterShards));
		for (int i = 0; i < shards; i++) {
			double angle = (2.0 * Math.PI * i) / Math.max(1, shards);
			ItemEntity drop = new ItemEntity(sl, this.getX(), this.getY() + 2.0, this.getZ(),
					new ItemStack(Items.AMETHYST_SHARD, 1));
			drop.setDeltaMovement(Math.cos(angle) * 0.34, 0.35, Math.sin(angle) * 0.34);
			sl.addFreshEntity(drop);
		}
		sl.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 2.0, this.getZ(), 40, 1.6, 1.4, 1.6, 0.25);
		sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 2.2, this.getZ(), 28, 1.5, 1.2, 1.5, 0.18);
		sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 1.8, this.getZ(), 2, 0.6, 0.6, 0.6, 0.0);
		sl.playSound(null, this.getX(), this.getY(), this.getZ(),
				SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 1.4F, 1.15F);
		sl.playSound(null, this.getX(), this.getY(), this.getZ(),
				SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 0.85F, 1.35F);
		return true;
	}
}
