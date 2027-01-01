package com.magearena.companion;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.UUID;

/**
 * Shared base entity for S16 player-owned companions (Golem & Mushroom Man).
 *
 * <p>Persists owner UUID, level, and XP across chunk unloads, world saves, and server restarts.
 * Guards against duplication by reconciling its UUID with {@link CompanionService} on load and
 * periodically during {@link #aiStep()}. Never spawns naturally.
 */
public abstract class AbstractCompanionEntity extends PathfinderMob {
	private static final EntityDataAccessor<String> OWNER_UUID =
			SynchedEntityData.defineId(AbstractCompanionEntity.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Integer> COMPANION_LEVEL =
			SynchedEntityData.defineId(AbstractCompanionEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> COMPANION_XP =
			SynchedEntityData.defineId(AbstractCompanionEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LEVEL_UP_FLASH_TICKS =
			SynchedEntityData.defineId(AbstractCompanionEntity.class, EntityDataSerializers.INT);

	private boolean deathHandled;
	private int validateCooldownTicks = 20;

	protected AbstractCompanionEntity(EntityType<? extends AbstractCompanionEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
	}

	/** Archetype represented by this companion entity. */
	public abstract CompanionType companionType();

	/** Applies level-scaled attributes (HP, damage, armor, speed) for level I/II/III. */
	public abstract void applyLevelStats(int level, boolean healToFull);

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(OWNER_UUID, "");
		builder.define(COMPANION_LEVEL, CompanionRules.LEVEL_NOVICE);
		builder.define(COMPANION_XP, 0);
		builder.define(LEVEL_UP_FLASH_TICKS, 0);
	}

	public UUID ownerUuid() {
		String raw = this.entityData.get(OWNER_UUID);
		if (raw == null || raw.isBlank()) {
			return null;
		}
		try {
			return UUID.fromString(raw);
		} catch (IllegalArgumentException ignored) {
			return null;
		}
	}

	public String ownerUuidString() {
		String raw = this.entityData.get(OWNER_UUID);
		return raw == null ? "" : raw;
	}

	public boolean hasOwner() {
		return ownerUuid() != null;
	}

	public boolean isOwnedBy(UUID uuid) {
		return CompanionRules.canControl(ownerUuid(), uuid);
	}

	public boolean isOwnedBy(Entity entity) {
		return entity != null && isOwnedBy(entity.getUUID());
	}

	public void setOwnerUuid(UUID ownerUuid) {
		this.entityData.set(OWNER_UUID, ownerUuid == null ? "" : ownerUuid.toString());
	}

	public int companionLevel() {
		return CompanionRules.clampLevel(this.entityData.get(COMPANION_LEVEL));
	}

	public int companionXp() {
		return Math.max(0, this.entityData.get(COMPANION_XP));
	}

	public void setProgression(int xp, int level, boolean healToFull) {
		int clampedXp = Math.max(0, xp);
		int clampedLevel = CompanionRules.clampLevel(level);
		this.entityData.set(COMPANION_XP, clampedXp);
		this.entityData.set(COMPANION_LEVEL, clampedLevel);
		applyLevelStats(clampedLevel, healToFull);
	}

	public int levelUpFlashTicks() {
		return Math.max(0, this.entityData.get(LEVEL_UP_FLASH_TICKS));
	}

	public void triggerLevelUpFlash() {
		this.entityData.set(LEVEL_UP_FLASH_TICKS, 24);
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putString("CompanionOwnerUuid", ownerUuidString());
		output.putInt("CompanionLevel", companionLevel());
		output.putInt("CompanionXp", companionXp());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		String rawOwner = input.getStringOr("CompanionOwnerUuid", "");
		this.entityData.set(OWNER_UUID, rawOwner == null ? "" : rawOwner);
		int loadedXp = Math.max(0, input.getIntOr("CompanionXp", 0));
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		int derivedLevel = CompanionRules.levelForXp(loadedXp, cfg.adeptXpThreshold, cfg.masterXpThreshold);
		int loadedLevel = Math.max(derivedLevel, CompanionRules.clampLevel(input.getIntOr("CompanionLevel", derivedLevel)));
		this.entityData.set(COMPANION_XP, loadedXp);
		this.entityData.set(COMPANION_LEVEL, loadedLevel);
		this.setPersistenceRequired();
		applyLevelStats(loadedLevel, false);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && this.getHealth() <= 0.01F && !this.deathHandled) {
			this.deathHandled = true;
			CompanionService.onCompanionDied(level, this);
		}
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		if (!this.deathHandled && this.level() instanceof ServerLevel sl) {
			this.deathHandled = true;
			CompanionService.onCompanionDied(sl, this);
		}
		super.die(source);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel sl)) {
			return;
		}
		int flash = levelUpFlashTicks();
		if (flash > 0) {
			this.entityData.set(LEVEL_UP_FLASH_TICKS, flash - 1);
		}
		if (!this.isAlive() || this.getHealth() <= 0.01F || this.isNoAi()) {
			return;
		}
		if (--this.validateCooldownTicks <= 0) {
			this.validateCooldownTicks = 40;
			if (!CompanionService.validateLoadedEntity(sl, this)) {
				return;
			}
		}
		ServerPlayer owner = CompanionService.onlineOwner(sl.getServer(), this);
		if (owner != null) {
			tickCompanion(sl, owner);
		}
	}

	/** Subclass server AI tick run while the companion is alive and its owner is online. */
	protected abstract void tickCompanion(ServerLevel level, ServerPlayer owner);

	/** Moves toward or safely teleports beside the owner when in the same dimension. */
	protected void followOrTeleportToOwner(ServerLevel level, ServerPlayer owner, double moveSpeed) {
		if (owner.level() != level) {
			return;
		}
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		double distSq = this.distanceToSqr(owner);
		if (CompanionRules.shouldTeleportToOwner(distSq, cfg.teleportDistance)) {
			double[] pos = CompanionService.findSafePosNearOwner(level, owner, companionType());
			this.getNavigation().stop();
			this.setPos(pos[0], pos[1], pos[2]);
			this.setDeltaMovement(0.0, 0.0, 0.0);
			this.syncVelocity = true;
			return;
		}
		if (CompanionRules.shouldFollowOwner(distSq, cfg.followStartDistance)) {
			this.getNavigation().moveTo(owner, moveSpeed);
		} else if (distSq <= cfg.followStopDistance * cfg.followStopDistance) {
			this.getNavigation().stop();
		}
	}
}
