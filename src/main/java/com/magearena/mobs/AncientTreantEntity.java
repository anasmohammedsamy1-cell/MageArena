package com.magearena.mobs;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Ancient Treant — Flag Dungeon 1 boss (Hollow Titan Oak, spec 10 &amp; 11.1).
 *
 * <ul>
 *   <li>200 HP default (configurable via {@code bosses.ancientTreant.hp} and {@code world.bossDefaultHpMultiplier}).</li>
 *   <li>Listed in {@code #mage_arena:bosses} so spec 06 rules apply automatically (immune to Freeze, Polymorph,
 *       Worm Hole entry, Sticky Tongue pulls; 50% Fire Ball damage).</li>
 *   <li>Displays a server-synced {@link ServerBossEvent} boss health bar (green in Phase 1, red in Phase 2).</li>
 *   <li>Telegraphed heavy branch melee, dodgeable Root Slam AoE with radial falloff + Slowness, and
 *       Phase 2 (&le;50% HP) enraged speed/cooldowns + bounded Thorn/Skeleton guard summons.</li>
 *   <li>Never spawns naturally; summoned by the Hollow Titan Oak dungeon engine once all seals clear.</li>
 * </ul>
 */
public class AncientTreantEntity extends Monster {
	private static final EntityDataAccessor<Integer> SLAM_PHASE =
			SynchedEntityData.defineId(AncientTreantEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> SLAM_TICKS =
			SynchedEntityData.defineId(AncientTreantEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> SLAM_TOTAL =
			SynchedEntityData.defineId(AncientTreantEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> PHASE_2 =
			SynchedEntityData.defineId(AncientTreantEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> MELEE_SWING_TICKS =
			SynchedEntityData.defineId(AncientTreantEntity.class, EntityDataSerializers.INT);

	private final ServerBossEvent bossEvent;

	private int meleeCooldownTicks = 0;
	private int slamCooldownTicks = 60;
	private int summonCooldownTicks = 120;
	private int slamRecoveryTicks = 0;
	private final List<String> activeSummonUuids = new ArrayList<>();

	public AncientTreantEntity(EntityType<? extends AncientTreantEntity> type, Level level) {
		super(type, level);
		this.bossEvent = new ServerBossEvent(
				this.getUUID(),
				Component.translatable("entity.mage_arena.ancient_treant"),
				BossEvent.BossBarColor.GREEN,
				BossEvent.BossBarOverlay.NOTCHED_10);
		this.xpReward = 120;
	}

	public static AttributeSupplier.Builder attributes() {
		MageArenaConfig.AncientTreant cfg = ConfigManager.get().bosses.ancientTreant;
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, cfg.hp)
				.add(Attributes.ARMOR, cfg.armor)
				.add(Attributes.MOVEMENT_SPEED, cfg.moveSpeed)
				.add(Attributes.FOLLOW_RANGE, 36.0)
				.add(Attributes.ATTACK_DAMAGE, cfg.attackDamage)
				.add(Attributes.KNOCKBACK_RESISTANCE, cfg.knockbackResistance);
	}

	/** Applies live config stats (including world.bossDefaultHpMultiplier) on spawn and in GameTests. */
	public void applyConfiguredStats() {
		MageArenaConfig.AncientTreant cfg = ConfigManager.get().bosses.ancientTreant;
		double hpMult = Math.max(0.25, ConfigManager.get().world.bossDefaultHpMultiplier);
		double maxHp = Math.max(1.0, Math.round(cfg.hp * hpMult));
		var maxHpAttr = this.getAttribute(Attributes.MAX_HEALTH);
		if (maxHpAttr != null) {
			maxHpAttr.setBaseValue(maxHp);
		}
		var armorAttr = this.getAttribute(Attributes.ARMOR);
		if (armorAttr != null) {
			armorAttr.setBaseValue(cfg.armor);
		}
		var speedAttr = this.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speedAttr != null) {
			speedAttr.setBaseValue(AncientTreantMath.effectiveMoveSpeed(
					cfg.moveSpeed, isPhase2(), cfg.phase2SpeedMultiplier));
		}
		var dmgAttr = this.getAttribute(Attributes.ATTACK_DAMAGE);
		if (dmgAttr != null) {
			dmgAttr.setBaseValue(cfg.attackDamage);
		}
		var kbAttr = this.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
		if (kbAttr != null) {
			kbAttr.setBaseValue(cfg.knockbackResistance);
		}
		this.setHealth((float) maxHp);
		this.bossEvent.setProgress(AncientTreantMath.healthFraction(this.getHealth(), this.getMaxHealth()));
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.7));
		this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 20.0F));
		this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(SLAM_PHASE, AncientTreantMath.SlamPhase.IDLE.ordinal());
		builder.define(SLAM_TICKS, 0);
		builder.define(SLAM_TOTAL, 22);
		builder.define(PHASE_2, false);
		builder.define(MELEE_SWING_TICKS, 0);
	}

	public AncientTreantMath.SlamPhase slamPhase() {
		return AncientTreantMath.SlamPhase.fromOrdinal(this.entityData.get(SLAM_PHASE));
	}

	public int slamPhaseOrdinal() {
		return this.entityData.get(SLAM_PHASE);
	}

	public float slamProgress() {
		return AncientTreantMath.telegraphProgress(this.entityData.get(SLAM_TICKS), this.entityData.get(SLAM_TOTAL));
	}

	public boolean isPhase2() {
		return this.entityData.get(PHASE_2);
	}

	public int meleeSwingTicks() {
		return this.entityData.get(MELEE_SWING_TICKS);
	}

	private void setSlamState(AncientTreantMath.SlamPhase phase, int ticks, int total) {
		this.entityData.set(SLAM_PHASE, phase.ordinal());
		this.entityData.set(SLAM_TICKS, ticks);
		this.entityData.set(SLAM_TOTAL, Math.max(1, total));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("AncientTreantPhase2", isPhase2());
		output.putInt("AncientTreantSlamCd", this.slamCooldownTicks);
		output.putInt("AncientTreantSummonCd", this.summonCooldownTicks);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		boolean p2 = input.getBooleanOr("AncientTreantPhase2", false);
		this.entityData.set(PHASE_2, p2);
		this.slamCooldownTicks = input.getIntOr("AncientTreantSlamCd", 60);
		this.summonCooldownTicks = input.getIntOr("AncientTreantSummonCd", 120);
		updateBossBarStyle(p2);
	}

	@Override
	public void setCustomName(Component name) {
		super.setCustomName(name);
		this.bossEvent.setName(this.getDisplayName());
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		this.bossEvent.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		this.bossEvent.removePlayer(player);
	}

	@Override
	public void die(DamageSource source) {
		if (this.level() instanceof ServerLevel sl) {
			cleanupSummons(sl);
		}
		this.bossEvent.removeAllPlayers();
		super.die(source);
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		if (this.level() instanceof ServerLevel sl) {
			cleanupSummons(sl);
		}
		this.bossEvent.removeAllPlayers();
		super.remove(reason);
	}

	/** Exposes the active boss event progress for GameTests. */
	public float bossBarProgress() {
		return this.bossEvent.getProgress();
	}

	private void updateBossBarStyle(boolean phase2) {
		this.bossEvent.setColor(phase2 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.GREEN);
		this.bossEvent.setName(phase2
				? Component.translatable("mage_arena.boss.ancient_treant.phase2")
				: Component.translatable("entity.mage_arena.ancient_treant"));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel sl) || !this.isAlive()) {
			return;
		}
		MageArenaConfig.AncientTreant cfg = ConfigManager.get().bosses.ancientTreant;
		this.bossEvent.setProgress(AncientTreantMath.healthFraction(this.getHealth(), this.getMaxHealth()));

		// Check Phase 2 transition (<= 50% HP default).
		boolean shouldBePhase2 = AncientTreantMath.isPhase2(this.getHealth(), this.getMaxHealth(), cfg.phase2HpFraction);
		if (shouldBePhase2 && !isPhase2()) {
			enterPhase2(sl, cfg);
		}

		// Sync visual melee swing decay.
		int swing = this.entityData.get(MELEE_SWING_TICKS);
		if (swing > 0) {
			this.entityData.set(MELEE_SWING_TICKS, swing - 1);
		}

		if (this.isNoAi()) {
			return;
		}
		if (this.meleeCooldownTicks > 0) {
			this.meleeCooldownTicks--;
		}
		if (this.slamCooldownTicks > 0) {
			this.slamCooldownTicks--;
		}
		if (this.summonCooldownTicks > 0) {
			this.summonCooldownTicks--;
		}

		// Handle active Root Slam state machine.
		AncientTreantMath.SlamPhase phase = slamPhase();
		if (phase == AncientTreantMath.SlamPhase.TELEGRAPHING) {
			int elapsed = this.entityData.get(SLAM_TICKS) + 1;
			int total = Math.max(8, cfg.rootSlamTelegraphTicks);
			this.getNavigation().stop();
			spawnTelegraphRing(sl, cfg.rootSlamRadius, elapsed, total);
			if (elapsed >= total) {
				executeRootSlam(sl, cfg);
				setSlamState(AncientTreantMath.SlamPhase.SLAMMING, 0, 12);
				this.slamRecoveryTicks = 12;
			} else {
				setSlamState(AncientTreantMath.SlamPhase.TELEGRAPHING, elapsed, total);
			}
			return;
		}
		if (phase == AncientTreantMath.SlamPhase.SLAMMING) {
			int elapsed = this.entityData.get(SLAM_TICKS) + 1;
			if (--this.slamRecoveryTicks <= 0) {
				setSlamState(AncientTreantMath.SlamPhase.IDLE, 0, 1);
			} else {
				setSlamState(AncientTreantMath.SlamPhase.SLAMMING, elapsed, 12);
			}
			return;
		}

		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive() || target.isSpectator()) {
			return;
		}
		double dist = this.distanceTo(target);
		this.getLookControl().setLookAt(target, 24.0F, 24.0F);
		boolean p2 = isPhase2();

		// Priority 1: Telegraphed Root Slam AoE pressures close players.
		if (this.slamCooldownTicks <= 0 && dist <= cfg.rootSlamRadius + 1.5) {
			int total = Math.max(8, cfg.rootSlamTelegraphTicks);
			setSlamState(AncientTreantMath.SlamPhase.TELEGRAPHING, 0, total);
			this.slamCooldownTicks = AncientTreantMath.effectiveCooldownTicks(
					cfg.rootSlamCooldownTicks, p2, cfg.phase2CooldownMultiplier);
			sl.playSound(null, this.getX(), this.getY(), this.getZ(),
					resolveSound("minecraft:block.wood.break", SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES),
					SoundSource.HOSTILE, 1.4F, 0.5F);
			return;
		}

		// Priority 2: Phase 2 bounded guard summon.
		if (p2 && this.summonCooldownTicks <= 0) {
			trySummonGuards(sl, cfg);
			this.summonCooldownTicks = AncientTreantMath.effectiveCooldownTicks(
					cfg.summonCooldownTicks, true, cfg.phase2CooldownMultiplier);
		}

		// Priority 3: Heavy branch melee.
		if (dist <= cfg.meleeReach && this.meleeCooldownTicks <= 0) {
			this.entityData.set(MELEE_SWING_TICKS, 12);
			target.hurtServer(sl, sl.damageSources().mobAttack(this), (float) cfg.attackDamage);
			Vec3 push = target.position().subtract(this.position());
			double len = Math.hypot(push.x, push.z);
			if (len > 0.001) {
				target.push(push.x / len * 0.65, 0.25, push.z / len * 0.65);
			}
			sl.playSound(null, this.getX(), this.getY(), this.getZ(),
					resolveSound("minecraft:block.wood.hit", SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES),
					SoundSource.HOSTILE, 1.2F, 0.55F);
			this.meleeCooldownTicks = AncientTreantMath.effectiveCooldownTicks(
					cfg.meleeCooldownTicks, p2, cfg.phase2CooldownMultiplier);
			return;
		}

		double speedFactor = p2 ? cfg.phase2SpeedMultiplier : 1.0;
		this.getNavigation().moveTo(target, speedFactor);
	}

	private void enterPhase2(ServerLevel sl, MageArenaConfig.AncientTreant cfg) {
		this.entityData.set(PHASE_2, true);
		updateBossBarStyle(true);
		var speedAttr = this.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speedAttr != null) {
			speedAttr.setBaseValue(AncientTreantMath.effectiveMoveSpeed(
					cfg.moveSpeed, true, cfg.phase2SpeedMultiplier));
		}
		this.slamCooldownTicks = Math.min(this.slamCooldownTicks, 20);
		this.summonCooldownTicks = Math.min(this.summonCooldownTicks, 40);
		sl.playSound(null, this.getX(), this.getY(), this.getZ(),
				resolveSound("minecraft:entity.ravager.roar", SoundEvents.FIRE_EXTINGUISH),
				SoundSource.HOSTILE, 1.6F, 0.55F);
		if (!ConfigManager.get().accessibility.reduceMotion) {
			sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
					this.getX(), this.getY() + 2.2, this.getZ(), 18, 1.2, 1.2, 1.2, 0.04);
		}
		for (ServerPlayer p : sl.players()) {
			if (AncientTreantMath.isWithinBossBarRange(p.distanceToSqr(this), cfg.bossBarRange)) {
				p.sendSystemMessage(Component.translatable("mage_arena.boss.ancient_treant.phase2_alert"));
			}
		}
	}

	private void spawnTelegraphRing(ServerLevel sl, double radius, int elapsed, int total) {
		if (elapsed % 3 != 0) {
			return;
		}
		int count = ConfigManager.get().accessibility.reduceMotion ? 8 : 16;
		double frac = AncientTreantMath.telegraphProgress(elapsed, total);
		double r = radius * (0.4 + 0.6 * frac);
		for (int i = 0; i < count; i++) {
			double angle = (Math.PI * 2.0 * i) / count;
			double px = this.getX() + Math.cos(angle) * r;
			double pz = this.getZ() + Math.sin(angle) * r;
			sl.sendParticles(ParticleTypes.CRIT, px, this.getY() + 0.15, pz, 1, 0.0, 0.05, 0.0, 0.0);
		}
	}

	private void executeRootSlam(ServerLevel sl, MageArenaConfig.AncientTreant cfg) {
		double r = cfg.rootSlamRadius;
		AABB box = this.getBoundingBox().inflate(r, 2.5, r);
		for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box,
				ent -> ent != this && ent.isAlive() && !ent.isSpectator()
						&& ent instanceof Player)) {
			double dist = Math.hypot(e.getX() - this.getX(), e.getZ() - this.getZ());
			double dmg = AncientTreantMath.rootSlamDamageAtDistance(dist, r, cfg.rootSlamDamage);
			if (dmg > 0.0) {
				e.hurtServer(sl, sl.damageSources().mobAttack(this), (float) dmg);
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, cfg.rootSlowTicks, cfg.rootSlowAmplifier));
				double dx = e.getX() - this.getX();
				double dz = e.getZ() - this.getZ();
				double len = Math.max(0.001, Math.hypot(dx, dz));
				e.push(dx / len * 0.55, 0.42, dz / len * 0.55);
			}
		}
		sl.playSound(null, this.getX(), this.getY(), this.getZ(),
				resolveSound("minecraft:entity.generic.explode", SoundEvents.FIRE_EXTINGUISH),
				SoundSource.HOSTILE, 1.3F, 0.6F);
		int burst = ConfigManager.get().accessibility.reduceMotion ? 10 : 28;
		sl.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.3, this.getZ(),
				burst, r * 0.45, 0.25, r * 0.45, 0.05);
	}

	private void trySummonGuards(ServerLevel sl, MageArenaConfig.AncientTreant cfg) {
		this.activeSummonUuids.removeIf(id -> {
			Entity e = findEntity(sl, id);
			return e == null || !e.isAlive();
		});
		int count = AncientTreantMath.allowedSummonCount(
				this.activeSummonUuids.size(), cfg.summonMaxActive, cfg.summonCount);
		if (count <= 0) {
			return;
		}
		for (int i = 0; i < count; i++) {
			double angle = this.random.nextDouble() * Math.PI * 2.0;
			double sx = this.getX() + Math.cos(angle) * 4.0;
			double sz = this.getZ() + Math.sin(angle) * 4.0;
			SkeletonArmyEntity guard = new SkeletonArmyEntity(S15Mobs.SKELETON_ARMY, sl);
			guard.setPos(sx, this.getY(), sz);
			guard.setPersistenceRequired();
			guard.addTag("mage_arena_dungeon_mob");
			guard.addTag("mage_arena_treant_add");
			sl.addFreshEntity(guard);
			this.activeSummonUuids.add(guard.getUUID().toString());
		}
		sl.playSound(null, this.getX(), this.getY(), this.getZ(),
				SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.HOSTILE, 1.2F, 0.45F);
	}

	private void cleanupSummons(ServerLevel sl) {
		for (String id : this.activeSummonUuids) {
			Entity e = findEntity(sl, id);
			if (e != null) {
				e.discard();
			}
		}
		this.activeSummonUuids.clear();
	}

	private static Entity findEntity(ServerLevel sl, String raw) {
		try {
			return sl.getEntity(UUID.fromString(raw));
		} catch (IllegalArgumentException ex) {
			return null;
		}
	}

	private static SoundEvent resolveSound(String id, SoundEvent fallback) {
		int colon = id.indexOf(':');
		String ns = colon < 0 ? "minecraft" : id.substring(0, colon);
		String path = colon < 0 ? id : id.substring(colon + 1);
		return BuiltInRegistries.SOUND_EVENT
				.getOptional(Identifier.fromNamespaceAndPath(ns, path))
				.orElse(fallback);
	}
}
