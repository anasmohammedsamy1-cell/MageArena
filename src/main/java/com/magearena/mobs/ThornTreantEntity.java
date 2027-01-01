package com.magearena.mobs;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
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

/**
 * Thorn Treant (95 HP, armor 6, spec 10): slow forest guardian that entangles targets with roots (Slowness)
 * and takes amplified damage from fire server-side (including mage_arena:magic_fire via #minecraft:is_fire).
 */
public class ThornTreantEntity extends Monster {
	private int rootCooldownTicks = 35;
	private int attackCooldownTicks = 0;

	public ThornTreantEntity(EntityType<? extends ThornTreantEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.thornTreantHp)
				.add(Attributes.ARMOR, cfg.thornTreantArmor)
				.add(Attributes.MOVEMENT_SPEED, cfg.thornTreantSpeed)
				.add(Attributes.FOLLOW_RANGE, 22.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.thornTreantAttackDamage)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.85);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 12.0F));
		this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean isFire = source.is(DamageTypeTags.IS_FIRE);
		float effective = (float) MobBehaviorMath.applyFireWeakness(
				amount, isFire, ConfigManager.get().mobs.thornTreantFireWeaknessMultiplier);
		return super.hurtServer(level, source, effective);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel sl) || !this.isAlive() || this.isNoAi()) {
			return;
		}
		if (this.rootCooldownTicks > 0) {
			this.rootCooldownTicks--;
		}
		if (this.attackCooldownTicks > 0) {
			this.attackCooldownTicks--;
		}
		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive() || target.isSpectator()) {
			return;
		}
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		double dist = this.distanceTo(target);
		this.getLookControl().setLookAt(target, 20.0F, 20.0F);

		if (dist <= 2.9 && this.attackCooldownTicks <= 0) {
			target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.thornTreantAttackDamage);
			this.attackCooldownTicks = cfg.thornTreantAttackCooldownTicks;
			return;
		}
		if (this.rootCooldownTicks <= 0 && dist <= cfg.thornTreantRootRange && this.hasLineOfSight(target)) {
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, cfg.thornTreantRootSlowTicks, 2));
			this.rootCooldownTicks = cfg.thornTreantRootCooldownTicks;
			sl.playSound(null, target.getX(), target.getY(), target.getZ(),
					SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.HOSTILE, 0.9F, 0.55F);
			return;
		}
		this.getNavigation().moveTo(target, 1.0);
	}
}
