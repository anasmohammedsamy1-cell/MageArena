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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Boggart (38 HP, Intermediate threat, spec 10): explicit synchronized state machine:
 * SURFACED → TELEGRAPHING → SINKING → BURROWED → EMERGING → SURFACED.
 * Demonstrates burrowing quickly on first encounter, stops melee while underground, emits mud/dust
 * particles and sounds, never breaks or alters blocks, and stays partially counterable via AoE/spells.
 */
public class BoggartEntity extends Monster {
	private static final EntityDataAccessor<Integer> BURROW_PHASE =
			SynchedEntityData.defineId(BoggartEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PHASE_TICKS =
			SynchedEntityData.defineId(BoggartEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PHASE_TOTAL =
			SynchedEntityData.defineId(BoggartEntity.class, EntityDataSerializers.INT);

	private int burrowCooldownTicks = 0;
	private int attackCooldownTicks = 0;
	private int surfaceElapsedTicks = 0;
	private boolean hasDemonstratedBurrow = false;

	public BoggartEntity(EntityType<? extends BoggartEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.boggartHp)
				.add(Attributes.ARMOR, cfg.boggartArmor)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.FOLLOW_RANGE, 22.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.boggartAttackDamage)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.25);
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
		builder.define(BURROW_PHASE, MobBehaviorMath.BoggartPhase.SURFACED.ordinal());
		builder.define(PHASE_TICKS, 0);
		builder.define(PHASE_TOTAL, 1);
	}

	public MobBehaviorMath.BoggartPhase burrowPhase() {
		return MobBehaviorMath.BoggartPhase.fromOrdinal(this.entityData.get(BURROW_PHASE));
	}

	public int burrowPhaseOrdinal() {
		return this.entityData.get(BURROW_PHASE);
	}

	public float burrowProgress() {
		return MobBehaviorMath.boggartPhaseProgress(this.entityData.get(PHASE_TICKS), this.entityData.get(PHASE_TOTAL));
	}

	public boolean isBurrowed() {
		return burrowPhase() == MobBehaviorMath.BoggartPhase.BURROWED;
	}

	public void setBurrowed(boolean burrowed) {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		if (burrowed) {
			enterPhase(MobBehaviorMath.BoggartPhase.BURROWED, cfg.boggartBurrowTicks);
		} else {
			enterPhase(MobBehaviorMath.BoggartPhase.SURFACED, 0);
		}
	}

	public boolean canPerformMeleeAttack() {
		return MobBehaviorMath.boggartCanMelee(burrowPhase());
	}

	private void enterPhase(MobBehaviorMath.BoggartPhase phase, int durationTicks) {
		int safeTicks = Math.max(0, durationTicks);
		this.entityData.set(BURROW_PHASE, phase.ordinal());
		this.entityData.set(PHASE_TICKS, safeTicks);
		this.entityData.set(PHASE_TOTAL, Math.max(1, safeTicks));
	}

	/** Starts the explicit telegraph → sink → burrow → emerge ambush sequence (safe hook for GameTests). */
	public boolean startBurrowCycle(ServerLevel sl) {
		if (burrowPhase() != MobBehaviorMath.BoggartPhase.SURFACED) {
			return false;
		}
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		this.getNavigation().stop();
		this.hasDemonstratedBurrow = true;
		this.surfaceElapsedTicks = 0;
		this.burrowCooldownTicks = cfg.boggartBurrowCooldownTicks;
		enterPhase(MobBehaviorMath.BoggartPhase.TELEGRAPHING, cfg.boggartTelegraphTicks);
		sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.15, this.getZ(), 10, 0.35, 0.12, 0.35, 0.02);
		sl.playSound(null, this.getX(), this.getY(), this.getZ(),
				SoundEvents.SLIME_JUMP, SoundSource.HOSTILE, 0.7F, 0.52F);
		return true;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("BoggartPhase", burrowPhaseOrdinal());
		output.putInt("BoggartPhaseTicks", this.entityData.get(PHASE_TICKS));
		output.putInt("BoggartPhaseTotal", this.entityData.get(PHASE_TOTAL));
		output.putInt("BoggartBurrowCooldown", this.burrowCooldownTicks);
		output.putBoolean("BoggartDemonstratedBurrow", this.hasDemonstratedBurrow);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		int phaseOrd = input.getIntOr("BoggartPhase", 0);
		int ticks = input.getIntOr("BoggartPhaseTicks", 0);
		int total = Math.max(1, input.getIntOr("BoggartPhaseTotal", 1));
		this.entityData.set(BURROW_PHASE, MobBehaviorMath.BoggartPhase.fromOrdinal(phaseOrd).ordinal());
		this.entityData.set(PHASE_TICKS, Math.max(0, ticks));
		this.entityData.set(PHASE_TOTAL, total);
		this.burrowCooldownTicks = Math.max(0, input.getIntOr("BoggartBurrowCooldown", 0));
		this.hasDemonstratedBurrow = input.getBooleanOr("BoggartDemonstratedBurrow", false);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		// Burrowed Boggarts take reduced damage (never permanent invulnerability so AoE/counterplay stays fair).
		float effective = isBurrowed() ? amount * 0.5F : amount;
		return super.hurtServer(level, source, effective);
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

		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		MobBehaviorMath.BoggartPhase phase = burrowPhase();
		LivingEntity target = this.getTarget();

		if (phase != MobBehaviorMath.BoggartPhase.SURFACED) {
			this.getNavigation().stop();
			int rem = Math.max(0, this.entityData.get(PHASE_TICKS) - 1);
			this.entityData.set(PHASE_TICKS, rem);

			if (phase == MobBehaviorMath.BoggartPhase.SINKING || phase == MobBehaviorMath.BoggartPhase.EMERGING) {
				if (rem % 3 == 0) {
					sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 0.12, this.getZ(),
							3, 0.28, 0.08, 0.28, 0.01);
				}
			} else if (phase == MobBehaviorMath.BoggartPhase.BURROWED && rem % 6 == 0) {
				sl.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.08, this.getZ(),
						2, 0.22, 0.04, 0.22, 0.01);
			}

			MobBehaviorMath.BoggartPhase next = MobBehaviorMath.nextBoggartPhase(phase, rem, false);
			if (next != phase) {
				switch (next) {
					case SINKING -> {
						enterPhase(next, cfg.boggartSinkTicks);
						sl.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.2, this.getZ(),
								8, 0.35, 0.1, 0.35, 0.03);
						sl.playSound(null, this.getX(), this.getY(), this.getZ(),
								SoundEvents.STONE_HIT, SoundSource.HOSTILE, 0.8F, 0.55F);
					}
					case BURROWED -> enterPhase(next, cfg.boggartBurrowTicks);
					case EMERGING -> {
						enterPhase(next, cfg.boggartEmergeTicks);
						sl.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.25, this.getZ(),
								12, 0.4, 0.18, 0.4, 0.05);
						sl.playSound(null, this.getX(), this.getY(), this.getZ(),
								SoundEvents.SLIME_JUMP, SoundSource.HOSTILE, 0.85F, 0.65F);
					}
					case SURFACED -> {
						enterPhase(next, 0);
						this.surfaceElapsedTicks = 0;
						this.attackCooldownTicks = 4; // Crisp ambush strike right after emerging!
						if (target != null && target.isAlive() && !target.isSpectator() && this.distanceTo(target) <= 3.2) {
							target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) (cfg.boggartAttackDamage * 1.15));
							this.attackCooldownTicks = cfg.boggartAttackCooldownTicks;
						}
					}
					default -> enterPhase(next, 0);
				}
			}
			return;
		}

		if (target == null || !target.isAlive() || target.isSpectator()) {
			return;
		}
		this.surfaceElapsedTicks++;
		double dist = this.distanceTo(target);
		this.getLookControl().setLookAt(target, 30.0F, 30.0F);

		// First encounter immediately demonstrates burrowing without waiting on a long cooldown.
		if (!this.hasDemonstratedBurrow && dist <= cfg.boggartAmbushRange && this.onGround()) {
			startBurrowCycle(sl);
			return;
		}

		if (dist <= 2.25 && this.attackCooldownTicks <= 0) {
			target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.boggartAttackDamage);
			this.attackCooldownTicks = cfg.boggartAttackCooldownTicks;
			if (this.burrowCooldownTicks <= 0 && this.onGround()) {
				startBurrowCycle(sl);
			}
			return;
		}

		if (this.burrowCooldownTicks <= 0 && this.surfaceElapsedTicks >= cfg.boggartSurfaceTicks
				&& dist <= cfg.boggartAmbushRange && this.onGround()) {
			startBurrowCycle(sl);
			return;
		}

		this.getNavigation().moveTo(target, 1.16);
	}
}
