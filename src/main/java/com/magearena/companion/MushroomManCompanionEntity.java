package com.magearena.companion;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellRules;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Mushroom Man companion (crafted from two mushrooms, spec 08/09/10).
 *
 * <p>Bounces cheerfully beside its owner as a distraction that draws nearby non-boss hostile
 * enemies' aggro. Intentionally does <b>not</b> perform melee attacks. Progression (Novice/Adept/Master)
 * scales its HP durability, distraction radius, and distraction pulse interval.
 */
public class MushroomManCompanionEntity extends AbstractCompanionEntity {
	private static final EntityDataAccessor<Integer> BOUNCE_TICKS =
			SynchedEntityData.defineId(MushroomManCompanionEntity.class, EntityDataSerializers.INT);

	private int bounceCooldownTicks = 16;
	private int distractionCooldownTicks = 20;

	public MushroomManCompanionEntity(EntityType<? extends MushroomManCompanionEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.mushroomHpLevel1)
				.add(Attributes.ATTACK_DAMAGE, 0.0)
				.add(Attributes.MOVEMENT_SPEED, cfg.mushroomMoveSpeed)
				.add(Attributes.FOLLOW_RANGE, 20.0);
	}

	@Override
	public CompanionType companionType() {
		return CompanionType.MUSHROOM_MAN;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(BOUNCE_TICKS, 0);
	}

	public int bounceTicks() {
		return Math.max(0, this.entityData.get(BOUNCE_TICKS));
	}

	public double currentDistractionRadius() {
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		return CompanionRules.mushroomDistractionRadius(
				companionLevel(),
				cfg.mushroomDistractionRadiusLevel1,
				cfg.mushroomDistractionRadiusLevel2,
				cfg.mushroomDistractionRadiusLevel3);
	}

	public int currentDistractionIntervalTicks() {
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		return CompanionRules.mushroomDistractionIntervalTicks(
				companionLevel(),
				cfg.mushroomDistractionIntervalLevel1,
				cfg.mushroomDistractionIntervalLevel2,
				cfg.mushroomDistractionIntervalLevel3);
	}

	@Override
	public void applyLevelStats(int level, boolean healToFull) {
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		double hp = CompanionRules.mushroomMaxHp(
				level, cfg.mushroomHpLevel1, cfg.mushroomHpLevel2, cfg.mushroomHpLevel3);

		AttributeInstance maxHpAttr = this.getAttribute(Attributes.MAX_HEALTH);
		if (maxHpAttr != null) {
			maxHpAttr.setBaseValue(hp);
		}
		AttributeInstance dmgAttr = this.getAttribute(Attributes.ATTACK_DAMAGE);
		if (dmgAttr != null) {
			dmgAttr.setBaseValue(0.0);
		}
		AttributeInstance speedAttr = this.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speedAttr != null) {
			speedAttr.setBaseValue(cfg.mushroomMoveSpeed);
		}
		if (healToFull || this.getHealth() > (float) hp) {
			this.setHealth((float) hp);
		}
	}

	@Override
	public void setTarget(LivingEntity target) {
		// Mushroom Man is strictly a non-attacking distraction companion.
		super.setTarget(null);
	}

	@Override
	protected void tickCompanion(ServerLevel level, ServerPlayer owner) {
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		int bounce = bounceTicks();
		if (bounce > 0) {
			this.entityData.set(BOUNCE_TICKS, bounce - 1);
		}
		if (this.bounceCooldownTicks > 0) {
			this.bounceCooldownTicks--;
		}
		if (this.distractionCooldownTicks > 0) {
			this.distractionCooldownTicks--;
		}

		followOrTeleportToOwner(level, owner, 1.05);

		// Playful periodic hop beside the owner.
		if (this.bounceCooldownTicks <= 0 && this.onGround()) {
			performBounce(level, cfg);
		}

		// Periodic non-lethal distraction pulse drawing nearby non-boss hostile mobs.
		if (this.distractionCooldownTicks <= 0) {
			triggerDistractionPulse(level, owner, cfg);
		}
	}

	/** Performs a cheerful vertical hop with soft spring sound and animation sync. */
	public void performBounce(ServerLevel level, MageArenaConfig.Companions cfg) {
		Vec3 vel = this.getDeltaMovement();
		this.setDeltaMovement(vel.x, cfg.mushroomBounceVelocity, vel.z);
		this.syncVelocity = true;
		this.entityData.set(BOUNCE_TICKS, 12);
		this.bounceCooldownTicks = cfg.mushroomBounceIntervalTicks;
		level.playSound(null, this.getX(), this.getY(), this.getZ(),
				SoundEvents.SLIME_JUMP, SoundSource.NEUTRAL, 0.45F, 1.55F);
	}

	/**
	 * Diverts nearby non-boss hostile {@link Monster}s to target this Mushroom Man instead of the
	 * owner, and registers distraction credit so defeating them awards XP to this companion once.
	 * Returns the number of hostile mobs distracted.
	 */
	public int triggerDistractionPulse(ServerLevel level, ServerPlayer owner, MageArenaConfig.Companions cfg) {
		double radius = currentDistractionRadius();
		this.distractionCooldownTicks = currentDistractionIntervalTicks();
		AABB box = this.getBoundingBox().inflate(radius, 4.0, radius);
		List<Monster> hostiles = level.getEntitiesOfClass(Monster.class, box,
				mob -> mob.isAlive()
						&& mob.getHealth() > 0.01F
						&& !SpellRules.isBoss(mob)
						&& CompanionService.isValidHostileTarget(this, mob));
		int distracted = 0;
		double rSq = radius * radius;
		for (Monster mob : hostiles) {
			if (mob.distanceToSqr(this) > rSq) {
				continue;
			}
			mob.setTarget(this);
			CompanionService.markDistracted(mob.getUUID(), owner.getUUID());
			distracted++;
		}
		if (distracted > 0 && !ConfigManager.get().accessibility.reduceMotion && cfg.mushroomDistractionParticleCount > 0) {
			level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR,
					this.getX(), this.getY() + 0.75, this.getZ(),
					cfg.mushroomDistractionParticleCount, 0.65, 0.35, 0.65, 0.03);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
					this.getX(), this.getY() + 0.9, this.getZ(),
					Math.min(4, cfg.mushroomDistractionParticleCount), 0.4, 0.25, 0.4, 0.02);
		}
		return distracted;
	}
}
