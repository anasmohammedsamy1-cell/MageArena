package com.magearena.mobs;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.spell.fireball.FireBallManager;
import com.magearena.spell.freeze.FreezeManager;
import com.magearena.spell.missile.MissileManager;
import com.magearena.spell.wormhole.WormHoleManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.phys.Vec3;

/**
 * Shared server-authoritative spellcaster base for Shadow Wizard and Ember Wizard (spec 10).
 * Casts real Fire Ball, Magic Missile, and Freeze via the mod's spell managers (no fake players)
 * and Blinks away with bounded safe-ground collision checks when approached.
 */
public abstract class AbstractWizardMob extends Monster {
	private static final EntityDataAccessor<Boolean> CASTING =
			SynchedEntityData.defineId(AbstractWizardMob.class, EntityDataSerializers.BOOLEAN);

	private int spellCooldownTicks = 30;
	private int blinkCooldownTicks = 0;
	private int castAnimTicks = 0;
	private int spellIndex = 0;

	protected AbstractWizardMob(EntityType<? extends AbstractWizardMob> type, Level level) {
		super(type, level);
	}

	protected int spellCastLevel() {
		return 1;
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.85));
		this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 12.0F));
		this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(CASTING, false);
	}

	public boolean isCasting() {
		return this.entityData.get(CASTING);
	}

	private void setCasting(boolean casting) {
		this.entityData.set(CASTING, casting);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("WizardSpellIndex", this.spellIndex);
		output.putInt("WizardSpellCooldown", this.spellCooldownTicks);
		output.putInt("WizardBlinkCooldown", this.blinkCooldownTicks);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.spellIndex = input.getIntOr("WizardSpellIndex", 0);
		this.spellCooldownTicks = input.getIntOr("WizardSpellCooldown", 30);
		this.blinkCooldownTicks = input.getIntOr("WizardBlinkCooldown", 0);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel sl) || !this.isAlive() || this.isNoAi()) {
			return;
		}
		if (this.spellCooldownTicks > 0) {
			this.spellCooldownTicks--;
		}
		if (this.blinkCooldownTicks > 0) {
			this.blinkCooldownTicks--;
		}
		if (this.castAnimTicks > 0) {
			this.castAnimTicks--;
			if (this.castAnimTicks == 0) {
				setCasting(false);
			}
		}

		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive() || target.isSpectator()) {
			return;
		}
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		double dist = this.distanceTo(target);
		this.getLookControl().setLookAt(target, 30.0F, 30.0F);

		if (MobBehaviorMath.shouldWizardBlink(dist, cfg.wizardBlinkTriggerRange, this.blinkCooldownTicks)) {
			if (tryBlinkAway(sl, target, cfg.wizardBlinkDistance)) {
				this.blinkCooldownTicks = cfg.wizardBlinkCooldownTicks;
				return;
			}
		}

		if (dist <= cfg.wizardCastRange && this.spellCooldownTicks <= 0 && this.hasLineOfSight(target)) {
			String spell = MobBehaviorMath.selectWizardSpell(this.spellIndex++);
			castRealSpell(sl, target, spell);
			this.spellCooldownTicks = cfg.wizardSpellCooldownTicks;
			this.castAnimTicks = 14;
			setCasting(true);
		}
	}

	/** Fires a real spell through the server spell managers (public hook for GameTests). */
	public boolean castRealSpell(ServerLevel sl, LivingEntity target, String spellId) {
		if (target == null || !target.isAlive()) {
			return false;
		}
		Vec3 eye = this.getEyePosition();
		Vec3 aim = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(eye);
		if (aim.lengthSqr() < 1e-6) {
			return false;
		}
		int level = spellCastLevel();
		boolean fired = switch (spellId) {
			case "fire_ball" -> {
				Vec3 dir = aim.normalize();
				Vec3 origin = eye.add(dir.scale(0.9));
				boolean ok = FireBallManager.spawnForMob(sl, this, origin, dir, level);
				if (ok) {
					sl.playSound(null, this.getX(), this.getY(), this.getZ(),
							SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 0.85F, 0.9F);
				}
				yield ok;
			}
			case "magic_missile" -> {
				boolean ok = MissileManager.spawnForMob(sl, this, target, level);
				if (ok) {
					sl.playSound(null, this.getX(), this.getY(), this.getZ(),
							SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.HOSTILE, 0.9F, 1.15F);
				}
				yield ok;
			}
			case "freeze" -> {
				boolean ok = FreezeManager.castRayForMob(sl, this, target, level);
				sl.playSound(null, this.getX(), this.getY(), this.getZ(),
						SoundEvents.SNOWBALL_THROW, SoundSource.HOSTILE, 0.9F, 0.7F);
				yield ok;
			}
			default -> false;
		};
		return fired;
	}

	private boolean tryBlinkAway(ServerLevel sl, LivingEntity threat, double distance) {
		double[] baseOff = MobBehaviorMath.retreatOffset(this.getX(), this.getZ(), threat.getX(), threat.getZ(), distance);
		double[][] candidates = new double[][] {
				{ baseOff[0], baseOff[1] },
				{ -baseOff[1] * 0.85, baseOff[0] * 0.85 },
				{ baseOff[1] * 0.85, -baseOff[0] * 0.85 },
				{ baseOff[0] * 0.6, baseOff[1] * 0.6 }
		};
		for (double[] off : candidates) {
			BlockPos base = BlockPos.containing(this.getX() + off[0], this.getY(), this.getZ() + off[1]);
			for (int dy = 2; dy >= -2; dy--) {
				BlockPos dest = base.offset(0, dy, 0);
				if (!sl.isLoaded(dest) || WormHoleManager.isForbiddenStructure(sl, dest)) {
					continue;
				}
				BlockPos head = dest.above();
				BlockPos ground = dest.below();
				if (sl.getBlockState(dest).getCollisionShape(sl, dest).isEmpty()
						&& sl.getBlockState(head).getCollisionShape(sl, head).isEmpty()
						&& !sl.getBlockState(ground).getCollisionShape(sl, ground).isEmpty()) {
					sl.playSound(null, this.getX(), this.getY(), this.getZ(),
							SoundEvents.WIND_CHARGE_BURST, SoundSource.HOSTILE, 0.6F, 1.35F);
					this.setPos(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5);
					this.setDeltaMovement(Vec3.ZERO);
					this.resetFallDistance();
					sl.playSound(null, this.getX(), this.getY(), this.getZ(),
							SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 0.7F, 1.25F);
					return true;
				}
			}
		}
		return false;
	}
}
