package com.magearena.spell.pixie;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.net.FxSync;
import com.magearena.spell.SpellLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.TamableAnimal;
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
 * and controlled hover (III) with guaranteed gravity/movement restoration on exit (S07, spec 05 / 06).
 */
public final class PixieDustManager {
	private static final int HOVER_FX_INTERVAL = 4;

	private static final Map<UUID, HoverState> HOVERS = new HashMap<>();
	private static final Map<UUID, TrailState> TRAILS = new HashMap<>();

	private PixieDustManager() {
	}

	public static int activeHoverCount() {
		return HOVERS.size();
	}

	public static int activeTrailCount() {
		return TRAILS.size();
	}

	public static boolean isHovering(UUID playerId) {
		return playerId != null && HOVERS.containsKey(playerId);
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

		// Level III: controlled hover (gravity off safely, hard-capped duration).
		if (PixieDustMath.grantsHover(level)) {
			HoverState existing = HOVERS.get(caster.getUUID());
			boolean originalNoGravity = PixieDustMath.effectiveOriginalNoGravity(
					caster.isNoGravity(), existing != null ? existing.originalNoGravity : null);
			int hoverTicks = PixieDustMath.hoverDurationTicks(cfg);
			caster.setNoGravity(true);
			caster.resetFallDistance();
			HOVERS.put(caster.getUUID(), new HoverState(
					world.dimension(),
					hoverTicks,
					originalNoGravity,
					0
			));
		}

		FxSync.sendPixieBurst(world, level.number(), caster.position().add(0.0, 1.0, 0.0));
	}

	public static void tick(MinecraftServer server) {
		if (HOVERS.isEmpty() && TRAILS.isEmpty()) {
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

		Iterator<Map.Entry<UUID, HoverState>> hit = HOVERS.entrySet().iterator();
		while (hit.hasNext()) {
			Map.Entry<UUID, HoverState> entry = hit.next();
			UUID playerId = entry.getKey();
			HoverState hover = entry.getValue();
			ServerPlayer caster = server.getPlayerList().getPlayer(playerId);
			if (caster == null) {
				hit.remove();
				continue;
			}
			if (!caster.isAlive() || caster.isRemoved() || caster.level().dimension() != hover.dimension) {
				restoreHover(caster, hover, cfg, false);
				hit.remove();
				continue;
			}
			hover.remainingTicks--;
			hover.elapsedTicks++;
			caster.setNoGravity(true);
			caster.resetFallDistance();

			Vec3 vel = caster.getDeltaMovement();
			double targetVy = caster.getXRot() < -20.0F ? cfg.hoverUpwardSpeed : Math.max(-0.02, vel.y * 0.5);
			double[] clamped = PixieDustMath.clampHoverVelocity(
					vel.x, targetVy, vel.z, cfg.hoverMaxHorizontalSpeed, cfg.hoverUpwardSpeed);
			caster.setDeltaMovement(clamped[0], clamped[1], clamped[2]);
			caster.syncVelocity = true;

			if (hover.elapsedTicks % HOVER_FX_INTERVAL == 0) {
				FxSync.sendPixieHover((ServerLevel) caster.level(), 3, caster.position().add(0.0, 0.25, 0.0));
			}
			if (hover.remainingTicks <= 0) {
				restoreHover(caster, hover, cfg, true);
				hit.remove();
			}
		}
	}

	/** Restores gravity/trail state for a single player (logout, death, respawn, dimension change). */
	public static void endForPlayer(ServerPlayer player, boolean grantSafeFall) {
		if (player == null) {
			return;
		}
		UUID id = player.getUUID();
		TRAILS.remove(id);
		HoverState hover = HOVERS.remove(id);
		if (hover != null) {
			restoreHover(player, hover, ConfigManager.get().spells.pixieDust, grantSafeFall);
		}
	}

	/** Clears all active hovers and trails and restores every online player's gravity flag. */
	public static void clear(MinecraftServer server) {
		if (server != null) {
			MageArenaConfig.PixieDust cfg = ConfigManager.get().spells.pixieDust;
			for (Map.Entry<UUID, HoverState> entry : HOVERS.entrySet()) {
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				if (player != null) {
					restoreHover(player, entry.getValue(), cfg, true);
				}
			}
		}
		HOVERS.clear();
		TRAILS.clear();
	}

	private static void restoreHover(ServerPlayer player, HoverState hover,
			MageArenaConfig.PixieDust cfg, boolean grantSafeFall) {
		player.setNoGravity(hover.originalNoGravity);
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

	private static final class HoverState {
		final ResourceKey<Level> dimension;
		int remainingTicks;
		final boolean originalNoGravity;
		int elapsedTicks;

		HoverState(ResourceKey<Level> dimension, int remainingTicks, boolean originalNoGravity, int elapsedTicks) {
			this.dimension = dimension;
			this.remainingTicks = remainingTicks;
			this.originalNoGravity = originalNoGravity;
			this.elapsedTicks = elapsedTicks;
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
