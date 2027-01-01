package com.magearena.mobs;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.phys.AABB;

/**
 * Sporeling (16 HP, spec 10): rushes target and bursts into a toxic spore cloud ONCE
 * (Nausea + Blindness + small damage in bounded radius, zero block destruction).
 */
public class SporelingEntity extends Monster {
	private boolean hasBurst = false;

	public SporelingEntity(EntityType<? extends SporelingEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.sporelingHp)
				.add(Attributes.MOVEMENT_SPEED, cfg.sporelingSpeed)
				.add(Attributes.FOLLOW_RANGE, 20.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.sporelingBurstDamage);
	}

	public boolean hasBurst() {
		return this.hasBurst;
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1.0));
		this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("SporelingHasBurst", this.hasBurst);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.hasBurst = input.getBooleanOr("SporelingHasBurst", false);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel sl) || !this.isAlive() || this.isNoAi() || this.hasBurst) {
			return;
		}
		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive() || target.isSpectator()) {
			return;
		}
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		this.getLookControl().setLookAt(target, 30.0F, 30.0F);
		if (this.distanceTo(target) <= cfg.sporelingBurstRange) {
			burst(sl);
			return;
		}
		this.getNavigation().moveTo(target, 1.25);
	}

	/** Triggers the one-shot spore burst (no block destruction). Returns true only on the first call. */
	public boolean burst(ServerLevel sl) {
		if (this.hasBurst) {
			return false;
		}
		this.hasBurst = true;
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		double radius = cfg.sporelingBurstRadius;
		AABB box = this.getBoundingBox().inflate(radius);
		double rSq = radius * radius;
		for (LivingEntity entity : sl.getEntitiesOfClass(LivingEntity.class, box)) {
			if (entity == this || !entity.isAlive() || entity.isSpectator() || entity instanceof SporelingEntity) {
				continue;
			}
			if (entity.distanceToSqr(this) <= rSq) {
				entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, cfg.sporelingNauseaTicks, 0));
				entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, cfg.sporelingBlindTicks, 0));
				if (cfg.sporelingBurstDamage > 0.0) {
					entity.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.sporelingBurstDamage);
				}
			}
		}
		sl.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, this.getX(), this.getY() + 0.5, this.getZ(), 24, 1.2, 0.7, 1.2, 0.04);
		sl.playSound(null, this.getX(), this.getY(), this.getZ(),
				SoundEvents.SLIME_JUMP, SoundSource.HOSTILE, 0.9F, 1.6F);
		this.discard();
		return true;
	}
}
