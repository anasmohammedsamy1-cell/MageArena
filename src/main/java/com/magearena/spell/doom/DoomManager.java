package com.magearena.spell.doom;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.net.FxSync;
import com.magearena.spell.SpellDamage;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.SpellRules;
import com.magearena.spell.bubble.BubbleManager;
import com.magearena.spell.rock.RockManager;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative DOOM black-hole hazard manager (S09, spec 05.2 / 06).
 *
 * <p>Pulls and damages every eligible living entity inside the vortex radius (friendly fire is
 * intentional, respecting PvP rules for players). Bubble completely resists DOOM; active Rock
 * pillars strongly resist both pull and damage. Per-pulse entity count and overlapping pull speed
 * are strictly bounded.
 */
public final class DoomManager {
	private static final double ROCK_RESIST_MARGIN = 2.2;
	private static final List<DoomZone> ACTIVE = new ArrayList<>();
	private static int fxActivationCount;
	private static int fxPulseCount;
	private static int fxEndCount;
	private static int fxPullTrailCount;

	private static final class DoomZone {
		final ResourceKey<Level> dimension;
		final UUID casterId;
		final Vec3 center;
		final int spellLevel;
		final double radius;
		final double pullStrength;
		final float damagePerPulse;
		int remainingTicks;
		int ticksUntilPulse;

		DoomZone(ResourceKey<Level> dimension, UUID casterId, Vec3 center, int spellLevel,
				double radius, double pullStrength, float damagePerPulse, int durationTicks) {
			this.dimension = dimension;
			this.casterId = casterId;
			this.center = center;
			this.spellLevel = spellLevel;
			this.radius = radius;
			this.pullStrength = pullStrength;
			this.damagePerPulse = damagePerPulse;
			this.remainingTicks = durationTicks;
			this.ticksUntilPulse = 1;
		}
	}

	private DoomManager() {
	}

	public static Vec3 resolveCenter(ServerPlayer caster, MageArenaConfig.Doom cfg) {
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		double range = Math.max(2.0, cfg.targetRange);
		Vec3 end = eye.add(look.scale(range));
		BlockHitResult hit = ((ServerLevel) caster.level()).clip(
				new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, caster));
		if (hit.getType() == HitResult.Type.BLOCK) {
			return hit.getLocation().add(0.0, 1.25, 0.0);
		}
		return eye.add(look.scale(Math.min(range * 0.65, 10.0)));
	}

	public static void cast(ServerPlayer caster, SpellLevel level) {
		castFused(caster, level.number(), 1.0);
	}

	/** Casts a fused or orbiting DOOM vortex (S10). Preserves pull caps, Bubble/Rock counters, and tick-0 pull fix. */
	public static void castFused(ServerPlayer caster, int effectiveLevel, double orbitAreaMultiplier) {
		MageArenaConfig.Doom cfg = ConfigManager.get().spells.doom;
		Vec3 center = resolveCenter(caster, cfg);
		spawnFused((ServerLevel) caster.level(), caster.getUUID(), center, effectiveLevel, orbitAreaMultiplier);
	}

	public static void spawn(ServerLevel world, UUID casterId, Vec3 center, SpellLevel level) {
		spawnFused(world, casterId, center, level.number(), 1.0);
	}

	public static void spawnFused(ServerLevel world, UUID casterId, Vec3 center,
			int effectiveLevel, double orbitAreaMultiplier) {
		MageArenaConfig config = ConfigManager.get();
		MageArenaConfig.Doom cfg = config.spells.doom;
		int eff = Math.max(1, Math.min(6, effectiveLevel));
		SpellLevel baseLevel = com.magearena.spell.fusion.FusionMath.clampedBaseLevel(eff);
		ServerPlayer caster = casterId != null && world.getServer() != null
				? world.getServer().getPlayerList().getPlayer(casterId) : null;
		double radius = Math.min(24.0, com.magearena.armor.ArcaneRankService.applyAreaMultiplier(caster,
				com.magearena.spell.fusion.FusionMath.scaledAreaFromLevel3(
						DoomMath.radius(baseLevel, cfg),
						Math.max(cfg.radiusLevel2, cfg.radiusLevel3),
						eff, Math.max(1.0, orbitAreaMultiplier), config.fusion, config.spells.levels)));
		double pull = DoomMath.pullStrength(baseLevel, cfg);
		double mult = com.magearena.spell.SpellBalance.effectiveDamageMultiplier(DoomSpell.ID, eff, config);
		mult = com.magearena.armor.ArcaneRankService.applyDamageMultiplier(caster, mult);
		int interval = Math.max(1, cfg.pulseIntervalTicks);
		double pulsesPerSecond = 20.0 / interval;
		float dmg = (float) Math.max(0.0, (cfg.damagePerSecond * mult) / pulsesPerSecond);
		int duration = DoomMath.durationTicks(cfg);

		synchronized (DoomManager.class) {
			ACTIVE.add(new DoomZone(world.dimension(), casterId, center, baseLevel.number(),
					radius, pull, dmg, duration));
			fxActivationCount++;
		}
		FxSync.sendDoomVortex(world, baseLevel.number(), center, radius, true);
	}

	public static int activeCount() {
		synchronized (DoomManager.class) {
			return ACTIVE.size();
		}
	}

	/** Lightweight FX lifecycle counters for GameTests (no logging overhead). */
	public static synchronized int fxActivationCount() {
		return fxActivationCount;
	}

	public static synchronized int fxPulseCount() {
		return fxPulseCount;
	}

	public static synchronized int fxEndCount() {
		return fxEndCount;
	}

	public static synchronized int fxPullTrailCount() {
		return fxPullTrailCount;
	}

	public static void tick(MinecraftServer server) {
		List<DoomZone> snapshot;
		List<DoomZone> expired = new ArrayList<>();
		synchronized (DoomManager.class) {
			if (ACTIVE.isEmpty()) {
				return;
			}
			snapshot = new ArrayList<>();
			Iterator<DoomZone> it = ACTIVE.iterator();
			while (it.hasNext()) {
				DoomZone zone = it.next();
				zone.remainingTicks--;
				zone.ticksUntilPulse--;
				if (zone.remainingTicks < 0) {
					it.remove();
					expired.add(zone);
					continue;
				}
				if (zone.ticksUntilPulse <= 0) {
					zone.ticksUntilPulse = Math.max(1, ConfigManager.get().spells.doom.pulseIntervalTicks);
					snapshot.add(zone);
				}
			}
		}

		for (DoomZone ended : expired) {
			ServerLevel world = server.getLevel(ended.dimension);
			if (world == null || !world.hasChunkAt(net.minecraft.core.BlockPos.containing(ended.center))) {
				continue;
			}
			synchronized (DoomManager.class) {
				fxEndCount++;
			}
			FxSync.sendDoomEnd(world, ended.spellLevel, ended.center, ended.radius);
		}

		if (snapshot.isEmpty()) {
			return;
		}

		MageArenaConfig.Doom cfg = ConfigManager.get().spells.doom;
		Map<UUID, Double> appliedPullThisTick = new HashMap<>();

		for (DoomZone zone : snapshot) {
			ServerLevel world = server.getLevel(zone.dimension);
			if (world == null) {
				continue;
			}
			if (!world.hasChunkAt(net.minecraft.core.BlockPos.containing(zone.center))) {
				continue;
			}

			ServerPlayer caster = zone.casterId != null ? server.getPlayerList().getPlayer(zone.casterId) : null;
			DamageSource darkSource = SpellDamage.source(world, SpellDamage.MAGIC_DARK, caster);
			double r = zone.radius;
			double rSq = r * r;

			AABB box = new AABB(
					zone.center.x - r, zone.center.y - r, zone.center.z - r,
					zone.center.x + r, zone.center.y + r, zone.center.z + r);
			List<LivingEntity> candidates = world.getEntitiesOfClass(LivingEntity.class, box,
					e -> e.isAlive() && !e.isSpectator()
							&& e.position().distanceToSqr(zone.center) <= rSq);

			// Deterministic cap: process closest entities first up to maxEntitiesPerPulse.
			if (candidates.size() > cfg.maxEntitiesPerPulse) {
				candidates.sort(Comparator.comparingDouble(e -> e.position().distanceToSqr(zone.center)));
			}
			int limit = DoomMath.cappedEntityCount(candidates.size(), cfg.maxEntitiesPerPulse);
			int trailsSent = 0;
			int maxTrails = Math.max(0, cfg.maxPullTrailsPerPulse);

			for (int i = 0; i < limit; i++) {
				LivingEntity entity = candidates.get(i);
				// Bubble completely resists DOOM pull and damage (checked directly to avoid cycles).
				if (BubbleManager.isProtected(entity.getUUID())) {
					continue;
				}
				boolean rockProtected = RockManager.isNearActivePillar(world, entity.position(), ROCK_RESIST_MARGIN);

				// Snapshot velocity before hurtServer so vanilla damage knockback (away from caster or random)
				// never cancels or reverses DOOM's inward black-hole pull.
				Vec3 preDamageVel = entity.getDeltaMovement();

				// Friendly fire is intentional (players still respect the PvP game rule).
				boolean tookDamage = false;
				if (SpellRules.mayDamage(world, entity)) {
					float dmg = (float) DoomMath.effectiveAmount(zone.damagePerPulse, rockProtected, cfg.rockResistance);
					if (dmg > 0.0F) {
						tookDamage = entity.hurtServer(world, darkSource, dmg);
					}
				}
				if (!entity.isAlive()) {
					continue;
				}

				// Pull toward vortex center, clamped across overlapping DOOM zones this tick.
				Vec3 entityMid = entity.position().add(0.0, entity.getBbHeight() * 0.4, 0.0);
				Vec3 toCenter = zone.center.subtract(entityMid);
				double dist = toCenter.length();
				if (dist > 0.25) {
					double rawPull = DoomMath.effectiveAmount(zone.pullStrength, rockProtected, cfg.rockResistance);
					double used = appliedPullThisTick.getOrDefault(entity.getUUID(), 0.0);
					double clamped = DoomMath.clampPullBudget(rawPull, used, cfg.maxPullSpeedPerPulse);
					if (clamped > 1.0e-4) {
						Vec3 push = toCenter.scale(clamped / dist);
						Vec3 baseVel = tookDamage ? preDamageVel : entity.getDeltaMovement();
						entity.setDeltaMovement(baseVel.add(push));
						entity.syncVelocity = true;
						appliedPullThisTick.put(entity.getUUID(), used + clamped);
						if (trailsSent < maxTrails) {
							trailsSent++;
							synchronized (DoomManager.class) {
								fxPullTrailCount++;
							}
							FxSync.sendDoomPullTrail(world, zone.spellLevel, entityMid, zone.center);
						}
					}
				} else if (tookDamage) {
					// Keep entities already at the vortex core from being knocked outward by damage knockback.
					entity.setDeltaMovement(preDamageVel);
					entity.syncVelocity = true;
				}
			}

			synchronized (DoomManager.class) {
				fxPulseCount++;
			}
			FxSync.sendDoomVortex(world, zone.spellLevel, zone.center, zone.radius, false);
		}
	}

	public static void clear() {
		synchronized (DoomManager.class) {
			ACTIVE.clear();
			fxActivationCount = 0;
			fxPulseCount = 0;
			fxEndCount = 0;
			fxPullTrailCount = 0;
		}
	}
}
