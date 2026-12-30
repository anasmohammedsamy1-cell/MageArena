package com.magearena.items;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.spell.SpellRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative runtime manager for S11 crafted tools (spec 08).
 *
 * <ul>
 *   <li>Ray of Shrink: reversible {@code Attributes.SCALE} modifier with expiry/respawn/disconnect cleanup.</li>
 *   <li>Throwing Stone: active stone projectiles that intercept eligible Magic Missiles only.</li>
 *   <li>Bramble Spikes: bounded ~2 min area hazards with slow + damage pulses.</li>
 *   <li>Spore Frog: bounded smoke cloud applying Blindness/Nausea with particle budget discipline.</li>
 *   <li>Walking Stick / Fungal Walking Stick: transient held movement-speed modifier.</li>
 * </ul>
 */
public final class ToolManager {
	public static final Identifier SHRINK_MODIFIER_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "ray_of_shrink_scale");
	public static final Identifier WALKING_STICK_MODIFIER_ID = Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "walking_stick_speed");

	private static final Map<UUID, ShrinkEntry> SHRUNK = new ConcurrentHashMap<>();
	private static final List<StoneProjectile> STONES = new ArrayList<>();
	private static final List<BrambleHazard> BRAMBLES = new ArrayList<>();
	private static final List<SporeCloud> SPORE_CLOUDS = new ArrayList<>();

	private static final class ShrinkEntry {
		final UUID entityId;
		final ResourceKey<Level> dimension;
		int remainingTicks;

		ShrinkEntry(UUID entityId, ResourceKey<Level> dimension, int remainingTicks) {
			this.entityId = entityId;
			this.dimension = dimension;
			this.remainingTicks = remainingTicks;
		}
	}

	private static final class StoneProjectile {
		final ResourceKey<Level> dimension;
		final UUID ownerId;
		Vec3 pos;
		Vec3 velocity;
		int remainingTicks;
		double travelled;
		final double maxRange;
		final double interceptRadius;
		final double damage;

		StoneProjectile(ResourceKey<Level> dimension, UUID ownerId, Vec3 pos, Vec3 velocity,
				int lifetimeTicks, double maxRange, double interceptRadius, double damage) {
			this.dimension = dimension;
			this.ownerId = ownerId;
			this.pos = pos;
			this.velocity = velocity;
			this.remainingTicks = lifetimeTicks;
			this.maxRange = maxRange;
			this.interceptRadius = interceptRadius;
			this.damage = damage;
		}
	}

	private static final class BrambleHazard {
		final ResourceKey<Level> dimension;
		final UUID ownerId;
		final Vec3 center;
		final double radius;
		final double damage;
		final int intervalTicks;
		final int slowTicks;
		int remainingTicks;
		int tickCounter;

		BrambleHazard(ResourceKey<Level> dimension, UUID ownerId, Vec3 center, double radius,
				double damage, int intervalTicks, int slowTicks, int durationTicks) {
			this.dimension = dimension;
			this.ownerId = ownerId;
			this.center = center;
			this.radius = radius;
			this.damage = damage;
			this.intervalTicks = Math.max(5, intervalTicks);
			this.slowTicks = Math.max(0, slowTicks);
			this.remainingTicks = Math.max(20, durationTicks);
		}
	}

	private static final class SporeCloud {
		final ResourceKey<Level> dimension;
		final UUID ownerId;
		final Vec3 center;
		final double radius;
		final int blindTicks;
		final int nauseaTicks;
		final int particleBudget;
		int remainingTicks;

		SporeCloud(ResourceKey<Level> dimension, UUID ownerId, Vec3 center, double radius,
				int blindTicks, int nauseaTicks, int particleBudget, int durationTicks) {
			this.dimension = dimension;
			this.ownerId = ownerId;
			this.center = center;
			this.radius = radius;
			this.blindTicks = blindTicks;
			this.nauseaTicks = nauseaTicks;
			this.particleBudget = Math.max(4, particleBudget);
			this.remainingTicks = Math.max(20, durationTicks);
		}
	}

	private ToolManager() {
	}

	// =========================================================================
	// Public Tool Triggers
	// =========================================================================

	/**
	 * Server-authoritative melee hook registered via {@code AttackEntityCallback.EVENT}.
	 * Runs before vanilla damage sets i-frames and avoids MC 26.4.1 {@code Item#hurtEnemy} signature drift.
	 */
	public static InteractionResult onAttackEntity(Player player, Level level, InteractionHand hand,
			Entity entity, EntityHitResult hitResult) {
		if (player == null || level == null || !(entity instanceof LivingEntity target)) {
			return InteractionResult.PASS;
		}
		ItemStack held = player.getItemInHand(hand);
		if (held.isEmpty()) {
			return InteractionResult.PASS;
		}
		boolean isExcalibur = held.is(S11Items.EXCALIBUR);
		boolean isWalk = held.is(S11Items.WALKING_STICK);
		boolean isFungal = held.is(S11Items.FUNGAL_WALKING_STICK);
		boolean isBoinger = held.is(S11Items.BOINGER);
		if (!isExcalibur && !isWalk && !isFungal && !isBoinger) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide() || !(level instanceof ServerLevel sl)) {
			return InteractionResult.SUCCESS;
		}
		if (player.getCooldowns().isOnCooldown(held)) {
			return InteractionResult.FAIL;
		}
		MageArenaConfig.Tools cfg = ConfigManager.get().items.tools;
		EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
		if (isExcalibur) {
			if (SpellRules.mayDamage(sl, target)) {
				double dmg = Math.min(ToolRules.DIAMOND_SWORD_BONUS_DAMAGE - 0.5, Math.max(1.0, cfg.excaliburAttackDamage));
				if (SpellRules.isUndead(target)) {
					dmg += Math.max(0.0, cfg.excaliburUndeadBonus);
				}
				target.hurtServer(sl, sl.damageSources().playerAttack(player), (float) dmg);
				held.hurtAndBreak(1, player, slot);
			}
			return InteractionResult.SUCCESS;
		}
		if (isWalk || isFungal) {
			if (SpellRules.mayDamage(sl, target)) {
				double dmg = isFungal ? cfg.fungalStickAttackDamage : cfg.walkingStickAttackDamage;
				target.hurtServer(sl, sl.damageSources().playerAttack(player), (float) Math.max(1.0, Math.min(6.0, dmg)));
				if (isFungal && cfg.fungalStickSlowTicks > 0 && !SpellRules.isBoss(target)) {
					target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, cfg.fungalStickSlowTicks, 0));
				}
				held.hurtAndBreak(1, player, slot);
			}
			return InteractionResult.SUCCESS;
		}
		// Boinger
		if (SpellRules.isBoss(target)) {
			if (player instanceof ServerPlayer sp) {
				notifyBossImmune(sp, target);
			}
			return InteractionResult.FAIL;
		}
		if (SpellRules.mayDamage(sl, target)) {
			Vec3 push = target.position().subtract(player.position());
			Vec3 flat = new Vec3(push.x, 0.0, push.z);
			Vec3 dir = flat.lengthSqr() > 1e-6 ? flat.normalize() : player.getLookAngle();
			double kb = Math.max(0.2, Math.min(3.0, cfg.boingerKnockback));
			double up = Math.max(0.0, Math.min(1.2, cfg.boingerUpwardBoost));
			target.setDeltaMovement(dir.x * kb, Math.max(target.getDeltaMovement().y, up), dir.z * kb);
			target.syncVelocity = true;
			sl.playSound(null, target.blockPosition(), unwrap(SoundEvents.SLIME_JUMP),
					SoundSource.PLAYERS, 0.9F, 1.1F);
			player.getCooldowns().addCooldown(held, ToolRules.secondsToTicks(cfg.boingerCooldownSeconds));
			held.hurtAndBreak(1, player, slot);
		}
		return InteractionResult.SUCCESS;
	}

	public static boolean applyShrink(ServerLevel level, LivingEntity target, double scale, int durationSeconds) {
		if (level == null || target == null || !target.isAlive() || SpellRules.isBoss(target)) {
			return false;
		}
		AttributeInstance attr = target.getAttribute(Attributes.SCALE);
		if (attr == null) {
			return false;
		}
		double clampedScale = ToolRules.clampShrinkScale(scale);
		double delta = clampedScale - 1.0;
		attr.removeModifier(SHRINK_MODIFIER_ID);
		attr.addTransientModifier(new AttributeModifier(
				SHRINK_MODIFIER_ID, delta, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		int ticks = Math.max(20, ToolRules.secondsToTicks(durationSeconds));
		SHRUNK.put(target.getUUID(), new ShrinkEntry(target.getUUID(), level.dimension(), ticks));
		level.playSound(null, target.blockPosition(), unwrap(SoundEvents.AMETHYST_BLOCK_CHIME),
				SoundSource.PLAYERS, 0.8F, 1.8F);
		return true;
	}

	public static boolean isShrunk(UUID entityId) {
		return entityId != null && SHRUNK.containsKey(entityId);
	}

	public static void restoreShrink(LivingEntity entity) {
		if (entity == null) {
			return;
		}
		SHRUNK.remove(entity.getUUID());
		AttributeInstance attr = entity.getAttribute(Attributes.SCALE);
		if (attr != null) {
			attr.removeModifier(SHRINK_MODIFIER_ID);
		}
	}

	public static void launchThrowingStone(ServerLevel level, ServerPlayer owner, Vec3 origin, Vec3 direction) {
		MageArenaConfig.Tools cfg = ConfigManager.get().items.tools;
		Vec3 dir = direction.lengthSqr() > 1e-6 ? direction.normalize() : new Vec3(0.0, 0.0, 1.0);
		double speed = Math.max(0.4, Math.min(3.0, cfg.throwingStoneSpeed));
		int life = Math.max(10, cfg.throwingStoneLifetimeTicks);
		double maxRange = ToolRules.clampRange(cfg.throwingStoneRange, 4.0, 32.0);
		double radius = ToolRules.clampRange(cfg.throwingStoneInterceptRadius, 0.5, 4.0);
		double dmg = Math.max(0.0, Math.min(6.0, cfg.throwingStoneDamage));
		synchronized (STONES) {
			if (STONES.size() >= 128) {
				STONES.remove(0);
			}
			STONES.add(new StoneProjectile(level.dimension(), owner == null ? null : owner.getUUID(),
					origin, dir.scale(speed), life, maxRange, radius, dmg));
		}
		level.playSound(null, BlockPos.containing(origin), unwrap(SoundEvents.SNOWBALL_THROW),
				SoundSource.PLAYERS, 0.85F, 0.75F);
	}

	/**
	 * Hook called from {@code MissileManager} for each Magic Missile position.
	 * Returns true if an active Throwing Stone (or a player actively holding one in defensive window)
	 * intercepts that Magic Missile without globally disabling Magic Missile.
	 */
	public static boolean interceptMagicMissile(ServerLevel level, Vec3 missilePos, UUID casterId) {
		if (level == null || missilePos == null) {
			return false;
		}
		synchronized (STONES) {
			var it = STONES.iterator();
			while (it.hasNext()) {
				StoneProjectile s = it.next();
				if (!s.dimension.equals(level.dimension())) {
					continue;
				}
				if (casterId != null && casterId.equals(s.ownerId)) {
					continue;
				}
				if (ToolRules.withinRadius(s.pos.x, s.pos.y, s.pos.z,
						missilePos.x, missilePos.y, missilePos.z, s.interceptRadius)) {
					level.sendParticles(ParticleTypes.CRIT, missilePos.x, missilePos.y, missilePos.z,
							6, 0.15, 0.15, 0.15, 0.05);
					level.playSound(null, BlockPos.containing(missilePos),
							vanillaSound("block.stone.hit", unwrap(SoundEvents.AMETHYST_BLOCK_CHIME)),
							SoundSource.PLAYERS, 0.9F, 1.3F);
					it.remove();
					return true;
				}
			}
		}
		return false;
	}

	public static int activeThrowingStoneCount() {
		synchronized (STONES) {
			return STONES.size();
		}
	}

	public static boolean deployBrambleSpikes(ServerLevel level, ServerPlayer owner, Vec3 center) {
		if (level == null || center == null) {
			return false;
		}
		MageArenaConfig.Tools cfg = ConfigManager.get().items.tools;
		int max = Math.max(1, cfg.maxActiveBrambles);
		synchronized (BRAMBLES) {
			if (BRAMBLES.size() >= max) {
				BRAMBLES.remove(0);
			}
			BRAMBLES.add(new BrambleHazard(
					level.dimension(),
					owner == null ? null : owner.getUUID(),
					center,
					ToolRules.clampRange(cfg.brambleSpikesRadius, 0.75, 5.0),
					Math.max(0.5, cfg.brambleSpikesDamage),
					cfg.brambleSpikesDamageIntervalTicks,
					cfg.brambleSpikesSlowTicks,
					ToolRules.secondsToTicks(cfg.brambleSpikesDurationSeconds)));
		}
		level.sendParticles(ParticleTypes.CLOUD, center.x, center.y + 0.2, center.z,
				8, 0.8, 0.15, 0.8, 0.01);
		return true;
	}

	public static int activeBrambleCount() {
		synchronized (BRAMBLES) {
			return BRAMBLES.size();
		}
	}

	public static void spawnSporeCloud(ServerLevel level, ServerPlayer owner, Vec3 center) {
		if (level == null || center == null) {
			return;
		}
		MageArenaConfig.Tools cfg = ConfigManager.get().items.tools;
		int budget = Math.max(8, Math.min(120, cfg.sporeFrogParticleBudget));
		if (ConfigManager.get().accessibility.reduceMotion) {
			budget = Math.max(6, budget / 2);
		}
		double radius = ToolRules.clampRange(cfg.sporeFrogRadius, 1.5, 10.0);
		int duration = Math.max(20, ToolRules.secondsToTicks(cfg.sporeFrogDurationSeconds));
		int blindTicks = Math.max(0, ToolRules.secondsToTicks(cfg.sporeFrogBlindSeconds));
		int nauseaTicks = Math.max(0, ToolRules.secondsToTicks(cfg.sporeFrogNauseaSeconds));
		synchronized (SPORE_CLOUDS) {
			if (SPORE_CLOUDS.size() >= 16) {
				SPORE_CLOUDS.remove(0);
			}
			SPORE_CLOUDS.add(new SporeCloud(level.dimension(), owner == null ? null : owner.getUUID(),
					center, radius, blindTicks, nauseaTicks, budget, duration));
		}
		level.sendParticles(ParticleTypes.SMOKE, center.x, center.y + 0.6, center.z,
				budget, radius * 0.45, 0.5, radius * 0.45, 0.02);
		level.playSound(null, BlockPos.containing(center), unwrap(SoundEvents.FIRE_EXTINGUISH),
				SoundSource.PLAYERS, 0.9F, 0.7F);
	}

	public static int activeSporeCloudCount() {
		synchronized (SPORE_CLOUDS) {
			return SPORE_CLOUDS.size();
		}
	}

	/** Utility raycast for Ray of Shrink and Levitator. */
	public static LivingEntity findTargetAlongRay(ServerLevel level, ServerPlayer caster, double range) {
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		Vec3 end = eye.add(look.scale(Math.max(1.0, range)));
		AABB box = new AABB(eye, end).inflate(1.25);
		LivingEntity best = null;
		double bestDistSq = Double.MAX_VALUE;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box)) {
			if (e == caster || !e.isAlive() || e.isSpectator()) {
				continue;
			}
			if (e.getBoundingBox().inflate(0.55).clip(eye, end).isEmpty()) {
				continue;
			}
			double dSq = e.distanceToSqr(eye);
			if (dSq < bestDistSq) {
				bestDistSq = dSq;
				best = e;
			}
		}
		return best;
	}

	// =========================================================================
	// Tick & Lifecycle Cleanup
	// =========================================================================

	public static void tick(MinecraftServer server) {
		tickWalkingStickBonuses(server);
		tickShrinkEntries(server);
		tickThrowingStones(server);
		tickBrambles(server);
		tickSporeClouds(server);
	}

	private static void tickWalkingStickBonuses(MinecraftServer server) {
		MageArenaConfig.Tools cfg = ConfigManager.get().items.tools;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed == null) {
				continue;
			}
			double desired = 0.0;
			ItemStack main = player.getMainHandItem();
			ItemStack off = player.getOffhandItem();
			if (main.is(S11Items.FUNGAL_WALKING_STICK) || off.is(S11Items.FUNGAL_WALKING_STICK)) {
				desired = Math.max(0.0, cfg.fungalStickSpeedBonus);
			} else if (main.is(S11Items.WALKING_STICK) || off.is(S11Items.WALKING_STICK)) {
				desired = Math.max(0.0, cfg.walkingStickSpeedBonus);
			}
			AttributeModifier existing = speed.getModifier(WALKING_STICK_MODIFIER_ID);
			if (desired <= 0.0) {
				if (existing != null) {
					speed.removeModifier(WALKING_STICK_MODIFIER_ID);
				}
			} else if (existing == null || Math.abs(existing.amount() - desired) > 1e-6) {
				speed.removeModifier(WALKING_STICK_MODIFIER_ID);
				speed.addTransientModifier(new AttributeModifier(
						WALKING_STICK_MODIFIER_ID, desired, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
		}
	}

	private static void tickShrinkEntries(MinecraftServer server) {
		var it = SHRUNK.entrySet().iterator();
		while (it.hasNext()) {
			var e = it.next();
			ShrinkEntry entry = e.getValue();
			entry.remainingTicks--;
			ServerLevel level = server.getLevel(entry.dimension);
			if (level == null) {
				it.remove();
				continue;
			}
			Entity entity = level.getEntity(entry.entityId);
			if (!(entity instanceof LivingEntity living) || !living.isAlive() || entry.remainingTicks <= 0) {
				if (entity instanceof LivingEntity living) {
					AttributeInstance attr = living.getAttribute(Attributes.SCALE);
					if (attr != null) {
						attr.removeModifier(SHRINK_MODIFIER_ID);
					}
				}
				it.remove();
			}
		}
	}

	private static void tickThrowingStones(MinecraftServer server) {
		synchronized (STONES) {
			Iterator<StoneProjectile> it = STONES.iterator();
			while (it.hasNext()) {
				StoneProjectile s = it.next();
				s.remainingTicks--;
				if (s.remainingTicks <= 0 || s.travelled >= s.maxRange) {
					it.remove();
					continue;
				}
				ServerLevel level = server.getLevel(s.dimension);
				if (level == null) {
					it.remove();
					continue;
				}
				s.pos = s.pos.add(s.velocity);
				s.travelled += s.velocity.length();
				BlockPos bp = BlockPos.containing(s.pos);
				if (!level.isLoaded(bp) || !level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) {
					it.remove();
					continue;
				}
				level.sendParticles(ParticleTypes.CLOUD, s.pos.x, s.pos.y, s.pos.z, 1, 0.02, 0.02, 0.02, 0.0);
				if (s.damage > 0.0) {
					AABB hitBox = AABB.ofSize(s.pos, 0.8, 0.8, 0.8);
					boolean hit = false;
					for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, hitBox)) {
						if (!e.isAlive() || e.isSpectator() || e.getUUID().equals(s.ownerId)) {
							continue;
						}
						if (!SpellRules.mayDamage(level, e)) {
							continue;
						}
						Entity owner = s.ownerId == null ? null : level.getEntity(s.ownerId);
						e.hurtServer(level, owner instanceof LivingEntity lo
								? level.damageSources().mobAttack(lo)
								: level.damageSources().generic(), (float) s.damage);
						hit = true;
						break;
					}
					if (hit) {
						it.remove();
					}
				}
			}
		}
	}

	private static void tickBrambles(MinecraftServer server) {
		synchronized (BRAMBLES) {
			Iterator<BrambleHazard> it = BRAMBLES.iterator();
			while (it.hasNext()) {
				BrambleHazard b = it.next();
				b.remainingTicks--;
				if (b.remainingTicks <= 0) {
					it.remove();
					continue;
				}
				ServerLevel level = server.getLevel(b.dimension);
				if (level == null || !level.isLoaded(BlockPos.containing(b.center))) {
					continue;
				}
				b.tickCounter++;
				if (b.tickCounter % 15 == 0) {
					level.sendParticles(ParticleTypes.CRIT, b.center.x, b.center.y + 0.15, b.center.z,
							3, b.radius * 0.45, 0.05, b.radius * 0.45, 0.0);
				}
				if (b.tickCounter % b.intervalTicks != 0) {
					continue;
				}
				AABB area = AABB.ofSize(b.center, b.radius * 2.0, 1.5, b.radius * 2.0);
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area)) {
					if (!e.isAlive() || e.isSpectator() || e.getUUID().equals(b.ownerId)) {
						continue;
					}
					if (!SpellRules.mayDamage(level, e)) {
						continue;
					}
					if (!ToolRules.withinRadius(e.getX(), e.getY(), e.getZ(), b.center.x, b.center.y, b.center.z, b.radius)) {
						continue;
					}
					e.hurtServer(level, level.damageSources().generic(), (float) b.damage);
					if (b.slowTicks > 0) {
						e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, b.slowTicks, 0));
					}
				}
			}
		}
	}

	private static void tickSporeClouds(MinecraftServer server) {
		synchronized (SPORE_CLOUDS) {
			Iterator<SporeCloud> it = SPORE_CLOUDS.iterator();
			while (it.hasNext()) {
				SporeCloud c = it.next();
				c.remainingTicks--;
				if (c.remainingTicks <= 0) {
					it.remove();
					continue;
				}
				ServerLevel level = server.getLevel(c.dimension);
				if (level == null || !level.isLoaded(BlockPos.containing(c.center))) {
					continue;
				}
				if (c.remainingTicks % 10 == 0) {
					int pCount = Math.max(2, c.particleBudget / 6);
					level.sendParticles(ParticleTypes.SMOKE, c.center.x, c.center.y + 0.5, c.center.z,
							pCount, c.radius * 0.45, 0.45, c.radius * 0.45, 0.01);
					AABB area = AABB.ofSize(c.center, c.radius * 2.0, 2.5, c.radius * 2.0);
					for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area)) {
						if (!e.isAlive() || e.isSpectator() || e.getUUID().equals(c.ownerId)) {
							continue;
						}
						if (!SpellRules.mayDamage(level, e)) {
							continue;
						}
						if (c.blindTicks > 0) {
							e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, c.blindTicks, 0));
						}
						if (c.nauseaTicks > 0) {
							e.addEffect(new MobEffectInstance(MobEffects.NAUSEA, c.nauseaTicks, 0));
						}
					}
				}
			}
		}
	}

	public static void clearPlayerState(ServerPlayer player) {
		if (player != null) {
			restoreShrink(player);
			AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed != null) {
				speed.removeModifier(WALKING_STICK_MODIFIER_ID);
			}
		}
	}

	public static void clearAll(MinecraftServer server) {
		if (server != null) {
			for (ShrinkEntry entry : List.copyOf(SHRUNK.values())) {
				ServerLevel level = server.getLevel(entry.dimension);
				if (level != null && level.getEntity(entry.entityId) instanceof LivingEntity living) {
					AttributeInstance attr = living.getAttribute(Attributes.SCALE);
					if (attr != null) {
						attr.removeModifier(SHRINK_MODIFIER_ID);
					}
				}
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
				if (speed != null) {
					speed.removeModifier(WALKING_STICK_MODIFIER_ID);
				}
			}
		}
		SHRUNK.clear();
		synchronized (STONES) {
			STONES.clear();
		}
		synchronized (BRAMBLES) {
			BRAMBLES.clear();
		}
		synchronized (SPORE_CLOUDS) {
			SPORE_CLOUDS.clear();
		}
	}

	public static void notifyBossImmune(ServerPlayer player, LivingEntity target) {
		if (player != null && target != null) {
			player.sendSystemMessage(Component.translatable("mage_arena.tool.boss_immune", target.getDisplayName()));
		}
	}

	/**
	 * Resolves a vanilla sound by registry id ("block.stone.hit").
	 * <p>
	 * MC 26.4 removed {@code SoundType} and the generated {@code SoundEvents}
	 * block-sound constants derived from it (so {@code SoundEvents.STONE_HIT}
	 * no longer exists); block sounds are now data-driven block sound sets
	 * ({@code data/minecraft/block_sound_set/stone.json} references
	 * {@code minecraft:block.stone.hit}). Look the id up in the registry
	 * instead of naming a constant — same pattern as
	 * {@code ClientFxEngine.optionalSound}. The fallback plays if the id is
	 * ever absent.
	 */
	private static SoundEvent vanillaSound(String vanillaPath, SoundEvent fallback) {
		return BuiltInRegistries.SOUND_EVENT
				.getOptional(Identifier.fromNamespaceAndPath("minecraft", vanillaPath))
				.orElse(fallback);
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
