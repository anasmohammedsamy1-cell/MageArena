package com.magearena.spell.pixie;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.net.FxSync;
import com.magearena.spell.SpellLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative manager for Pixie Dust buffs, hostile blinding, ally healing trails (II+),
 * and Level III 10-second dual-mode mobility (directional 0.5x airborne flight / Speed-I-compensated
 * 3.0x grounded speed) with guaranteed restoration on every exit path (S07, spec 05 / 06).
 */
public final class PixieDustManager {
	private static final int MOBILITY_FX_INTERVAL = 4;
	private static final double DEFAULT_BASE_MOVEMENT_SPEED = 0.1;

	/** Transient modifier applied ONLY while grounded during Level III mobility; never saved to NBT. */
	public static final Identifier GROUND_SPEED_MODIFIER_ID =
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "pixie_dust_ground_speed");

	private static final Map<UUID, MobilityState> MOBILITY = new HashMap<>();
	private static final Map<UUID, TrailState> TRAILS = new HashMap<>();

	private PixieDustManager() {
	}

	public static int activeMobilityCount() {
		return MOBILITY.size();
	}

	/** @deprecated Use {@link #activeMobilityCount()}. */
	@Deprecated
	public static int activeHoverCount() {
		return activeMobilityCount();
	}

	public static int activeTrailCount() {
		return TRAILS.size();
	}

	public static boolean isMobilityActive(UUID playerId) {
		return playerId != null && MOBILITY.containsKey(playerId);
	}

	/** @deprecated Use {@link #isMobilityActive(UUID)}. */
	@Deprecated
	public static boolean isHovering(UUID playerId) {
		return isMobilityActive(playerId);
	}

	public static boolean isFlying(UUID playerId) {
		if (playerId == null) {
			return false;
		}
		MobilityState state = MOBILITY.get(playerId);
		return state != null && state.airborneMode;
	}

	public static int remainingMobilityTicks(UUID playerId) {
		if (playerId == null) {
			return 0;
		}
		MobilityState state = MOBILITY.get(playerId);
		return state != null ? state.remainingTicks : 0;
	}

	/** Casts Pixie Dust on the server thread. */
	public static void cast(ServerPlayer caster, SpellLevel level) {
		ServerLevel world = (ServerLevel) caster.level();
		MageArenaConfig.PixieDust cfg = ConfigManager.get().spells.pixieDust;

		int buffTicks = PixieDustMath.buffDurationTicks(level, cfg);
		caster.addEffect(new MobEffectInstance(MobEffects.SPEED, buffTicks, 0));
		caster.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, buffTicks, 0));

		// Blind nearby hostile mobs for 2 s.
		int blindTicks = PixieDustMath.blindDurationTicks(cfg);
		if (blindTicks > 0 && cfg.blindRadius > 0.0) {
			AABB box = caster.getBoundingBox().inflate(cfg.blindRadius);
			List<LivingEntity> hostiles = world.getEntitiesOfClass(LivingEntity.class, box,
					e -> e != caster && e.isAlive() && !e.isRemoved()
							&& e.getType().getCategory() == MobCategory.MONSTER);
			for (LivingEntity mob : hostiles) {
				mob.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blindTicks, 0));
			}
		}

		// Level II+: healing ally trail.
		if (PixieDustMath.hasHealingTrail(level)) {
			int trailTicks = PixieDustMath.trailDurationTicks(cfg);
			TRAILS.put(caster.getUUID(), new TrailState(
					world.dimension(),
					level,
					trailTicks,
					Math.max(1, cfg.trailIntervalTicks),
					0
			));
		}

		// Level III: 10-second dual-mode mobility (0.5x directional flight airborne, 3.0x speed grounded).
		if (PixieDustMath.grantsMobility(level)) {
			MobilityState existing = MOBILITY.get(caster.getUUID());
			boolean originalNoGravity = PixieDustMath.effectiveOriginalNoGravity(
					caster.isNoGravity(), existing != null ? existing.originalNoGravity : null);
			int durationTicks = PixieDustMath.mobilityDurationTicks(cfg);
			MobilityState state = new MobilityState(
					world.dimension(),
					durationTicks,
					originalNoGravity,
					0,
					!caster.onGround()
			);
			MOBILITY.put(caster.getUUID(), state);
			applyMobilityMode(caster, state, cfg);
		}

		FxSync.sendPixieBurst(world, level.number(), caster.position().add(0.0, 1.0, 0.0));
	}

	public static void tick(MinecraftServer server) {
		if (MOBILITY.isEmpty() && TRAILS.isEmpty()) {
			return;
		}
		MageArenaConfig.PixieDust cfg = ConfigManager.get().spells.pixieDust;

		Iterator<Map.Entry<UUID, TrailState>> tit = TRAILS.entrySet().iterator();
		while (tit.hasNext()) {
			Map.Entry<UUID, TrailState> entry = tit.next();
			UUID playerId = entry.getKey();
			TrailState trail = entry.getValue();
			ServerPlayer caster = server.getPlayerList().getPlayer(playerId);
			if (caster == null || !caster.isAlive() || caster.isRemoved()
					|| caster.level().dimension() != trail.dimension) {
				tit.remove();
				continue;
			}
			ServerLevel world = (ServerLevel) caster.level();
			trail.remainingTicks--;
			trail.elapsedTicks++;
			if (trail.elapsedTicks % trail.intervalTicks == 0) {
				FxSync.sendPixieTrail(world, trail.level.number(), caster.position().add(0.0, 0.35, 0.0));
				healNearbyAllies(world, caster, cfg.trailHealRadius, (float) cfg.trailHealAmount);
			}
			if (trail.remainingTicks <= 0) {
				tit.remove();
			}
		}

		Iterator<Map.Entry<UUID, MobilityState>> mit = MOBILITY.entrySet().iterator();
		while (mit.hasNext()) {
			Map.Entry<UUID, MobilityState> entry = mit.next();
			UUID playerId = entry.getKey();
			MobilityState state = entry.getValue();
			ServerPlayer caster = server.getPlayerList().getPlayer(playerId);
			if (caster == null) {
				mit.remove();
				continue;
			}
			if (!caster.isAlive() || caster.isRemoved() || caster.level().dimension() != state.dimension) {
				restoreMobility(caster, state, cfg, false);
				mit.remove();
				continue;
			}
			state.remainingTicks--;
			state.elapsedTicks++;
			if (state.remainingTicks <= 0) {
				restoreMobility(caster, state, cfg, true);
				mit.remove();
				continue;
			}
			applyMobilityMode(caster, state, cfg);
			if (state.airborneMode && state.elapsedTicks % MOBILITY_FX_INTERVAL == 0) {
				FxSync.sendPixieHover((ServerLevel) caster.level(), 3, caster.position().add(0.0, 0.25, 0.0));
			}
		}
	}

	/** Restores gravity, ground speed modifier, and trail state for a single player. */
	public static void endForPlayer(ServerPlayer player, boolean grantSafeFall) {
		if (player == null) {
			return;
		}
		UUID id = player.getUUID();
		TRAILS.remove(id);
		MobilityState state = MOBILITY.remove(id);
		if (state != null) {
			restoreMobility(player, state, ConfigManager.get().spells.pixieDust, grantSafeFall);
		} else {
			removeGroundSpeedModifier(player);
		}
	}

	/** Clears all active mobility/trail states and restores every online player's gravity & speed modifier. */
	public static void clear(MinecraftServer server) {
		if (server != null) {
			MageArenaConfig.PixieDust cfg = ConfigManager.get().spells.pixieDust;
			for (Map.Entry<UUID, MobilityState> entry : MOBILITY.entrySet()) {
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				if (player != null) {
					restoreMobility(player, entry.getValue(), cfg, true);
				}
			}
		}
		MOBILITY.clear();
		TRAILS.clear();
	}

	private static void applyMobilityMode(ServerPlayer player, MobilityState state, MageArenaConfig.PixieDust cfg) {
		boolean airborne = !player.onGround();
		state.airborneMode = airborne;
		if (airborne) {
			// Airborne: directional 3D flight at flightSpeedMultiplier * vanilla walk baseline.
			removeGroundSpeedModifier(player);
			player.setNoGravity(true);
			player.resetFallDistance();
			double baseAttr = baseMovementSpeed(player);
			Vec3 look = player.getLookAngle();
			double[] vel = PixieDustMath.flightVelocity(
					look.x, look.y, look.z, baseAttr, cfg.flightSpeedMultiplier);
			player.setDeltaMovement(vel[0], vel[1], vel[2]);
			player.syncVelocity = true;
		} else {
			// Grounded: normal gravity/jump/WASD input, Speed-I-compensated 3.0x movement speed modifier.
			player.setNoGravity(state.originalNoGravity);
			player.resetFallDistance();
			applyGroundSpeedModifier(player, cfg);
		}
	}

	private static void applyGroundSpeedModifier(ServerPlayer player, MageArenaConfig.PixieDust cfg) {
		AttributeInstance attr = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (attr == null) {
			return;
		}
		// Remove our own modifier FIRST so we never compound across ticks and always measure Speed I cleanly.
		attr.removeModifier(GROUND_SPEED_MODIFIER_ID);
		double base = attr.getBaseValue();
		double currentWithoutOurs = attr.getValue();
		double amount = PixieDustMath.groundSpeedModifierAmount(base, currentWithoutOurs, cfg.groundSpeedMultiplier);
		if (Math.abs(amount) > 1e-6) {
			attr.addTransientModifier(new AttributeModifier(
					GROUND_SPEED_MODIFIER_ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static void removeGroundSpeedModifier(ServerPlayer player) {
		AttributeInstance attr = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (attr != null) {
			attr.removeModifier(GROUND_SPEED_MODIFIER_ID);
		}
	}

	private static double baseMovementSpeed(ServerPlayer player) {
		AttributeInstance attr = player.getAttribute(Attributes.MOVEMENT_SPEED);
		return attr != null ? attr.getBaseValue() : DEFAULT_BASE_MOVEMENT_SPEED;
	}

	private static void restoreMobility(ServerPlayer player, MobilityState state,
			MageArenaConfig.PixieDust cfg, boolean grantSafeFall) {
		removeGroundSpeedModifier(player);
		player.setNoGravity(state.originalNoGravity);
		player.resetFallDistance();
		if (grantSafeFall && player.isAlive()) {
			player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, PixieDustMath.safeFallTicks(cfg), 0));
		}
	}

	private static void healNearbyAllies(ServerLevel world, ServerPlayer caster, double radius, float amount) {
		if (amount <= 0.0F || radius <= 0.0) {
			return;
		}
		boolean pvp = world.getGameRules().get(GameRules.PVP);
		AABB box = caster.getBoundingBox().inflate(radius);
		List<LivingEntity> nearby = world.getEntitiesOfClass(LivingEntity.class, box,
				e -> e != caster && e.isAlive() && !e.isRemoved() && !e.isSpectator()
						&& e.getHealth() < e.getMaxHealth());
		for (LivingEntity target : nearby) {
			if (isAlly(caster, target, pvp)) {
				target.heal(amount);
			}
		}
	}

	private static boolean isAlly(ServerPlayer caster, LivingEntity target, boolean pvpEnabled) {
		if (target instanceof ServerPlayer other) {
			if (caster.isAlliedTo(other)) {
				return true;
			}
			return !pvpEnabled;
		}
		if (target instanceof TamableAnimal tamable && tamable.isTame()) {
			return tamable.getOwner() == caster;
		}
		return false;
	}

	private static final class MobilityState {
		final ResourceKey<Level> dimension;
		int remainingTicks;
		final boolean originalNoGravity;
		int elapsedTicks;
		boolean airborneMode;

		MobilityState(ResourceKey<Level> dimension, int remainingTicks, boolean originalNoGravity,
				int elapsedTicks, boolean airborneMode) {
			this.dimension = dimension;
			this.remainingTicks = remainingTicks;
			this.originalNoGravity = originalNoGravity;
			this.elapsedTicks = elapsedTicks;
			this.airborneMode = airborneMode;
		}
	}

	private static final class TrailState {
		final ResourceKey<Level> dimension;
		final SpellLevel level;
		int remainingTicks;
		final int intervalTicks;
		int elapsedTicks;

		TrailState(ResourceKey<Level> dimension, SpellLevel level, int remainingTicks,
				int intervalTicks, int elapsedTicks) {
			this.dimension = dimension;
			this.level = level;
			this.remainingTicks = remainingTicks;
			this.intervalTicks = intervalTicks;
			this.elapsedTicks = elapsedTicks;
		}
	}
}
