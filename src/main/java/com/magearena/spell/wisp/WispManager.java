package com.magearena.spell.wisp;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.fx.BookMath;
import com.magearena.net.FxSync;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.SpellRules;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Server-authoritative Wisp manager (S08, spec 05.2 / 06).
 *
 * <ul>
 *   <li>Launches slow magical light flames that seek valid living targets inside a large radius.</li>
 *   <li>Prefers distinct targets when casting multiple Wisps at Levels II and III.</li>
 *   <li>Applies {@code MobEffects.GLOWING} for 30 s (600 ticks) on contact (zero damage).</li>
 *   <li>Uses bounded retarget intervals instead of scanning the world every tick.</li>
 * </ul>
 */
public final class WispManager {
	private static final class ActiveWisp {
		final ResourceKey<Level> dimension;
		final UUID casterId;
		final int spellLevel;
		Vec3 pos;
		UUID targetId;
		int age;
		int maxAge;

		ActiveWisp(ResourceKey<Level> dimension, UUID casterId, int spellLevel, Vec3 pos, UUID targetId, int maxAge) {
			this.dimension = dimension;
			this.casterId = casterId;
			this.spellLevel = spellLevel;
			this.pos = pos;
			this.targetId = targetId;
			this.maxAge = maxAge;
		}
	}

	private static final List<ActiveWisp> ACTIVE = new ArrayList<>();

	private WispManager() {
	}

	public static synchronized int activeCount() {
		return ACTIVE.size();
	}

	public static synchronized int activeCountFor(UUID casterId) {
		int n = 0;
		for (ActiveWisp w : ACTIVE) {
			if (w.casterId.equals(casterId)) {
				n++;
			}
		}
		return n;
	}

	public static synchronized boolean hasTarget(UUID casterId, UUID targetId) {
		for (ActiveWisp w : ACTIVE) {
			if (w.casterId.equals(casterId) && targetId.equals(w.targetId)) {
				return true;
			}
		}
		return false;
	}

	public static synchronized void clear() {
		ACTIVE.clear();
	}

	/** Launches 1/2/3 seeking Wisps from {@code caster}'s book. */
	public static int cast(ServerPlayer caster, SpellLevel level) {
		ServerLevel world = (ServerLevel) caster.level();
		MageArenaConfig cfg = ConfigManager.get();
		MageArenaConfig.Wisp ws = cfg.spells.wisp;
		MageArenaConfig.Book book = cfg.fx.book;

		Vec3 eye = caster.getEyePosition();
		double[] bookOff = BookMath.bookWorldOffset(caster.getYRot(),
				book.forward, book.right, book.down, book.hoverHeight);
		Vec3 origin = eye.add(bookOff[0], bookOff[1], bookOff[2]);

		double searchRadius = (level == SpellLevel.III) ? ws.level3Radius : ws.searchRadius;
		List<LivingEntity> candidates = findSortedTargets(world, caster, origin, searchRadius);
		int desired = (level == SpellLevel.III)
				? WispMath.level3Targets(candidates.size(), ws.level3MaxTargets)
				: WispMath.wispCount(level, ws);
		Set<UUID> reserved = new HashSet<>();
		int spawned = 0;

		synchronized (WispManager.class) {
			for (int i = 0; i < desired; i++) {
				if (ACTIVE.size() >= ws.maxActive) {
					break;
				}
				UUID targetId = null;
				for (LivingEntity cand : candidates) {
					if (!reserved.contains(cand.getUUID())) {
						targetId = cand.getUUID();
						reserved.add(targetId);
						break;
					}
				}
				// If fewer distinct targets than Wisps exist, fall back cleanly to nearest valid target.
				if (targetId == null && !candidates.isEmpty()) {
					targetId = candidates.get(0).getUUID();
				}
				double angle = (desired <= 1) ? 0.0 : (2.0 * Math.PI * i / desired);
				double spread = (desired > 6) ? 0.75 : 0.45;
				Vec3 spawnPos = origin.add(Math.cos(angle) * spread, 0.25, Math.sin(angle) * spread);
				ACTIVE.add(new ActiveWisp(world.dimension(), caster.getUUID(), level.number(), spawnPos, targetId, ws.lifetimeTicks));
				spawned++;
			}
		}
		return spawned;
	}

	/** Advances every active Wisp one server tick. */
	public static void tick(MinecraftServer server) {
		MageArenaConfig.Wisp ws = ConfigManager.get().spells.wisp;
		int glowingTicks = WispMath.glowingTicks(ws);

		synchronized (WispManager.class) {
			if (ACTIVE.isEmpty()) {
				return;
			}
			// Track targets already claimed by active Wisps so retargeting prefers distinct mobs.
			Set<UUID> claimedTargets = new HashSet<>();
			for (ActiveWisp w : ACTIVE) {
				if (w.targetId != null) {
					claimedTargets.add(w.targetId);
				}
			}

			Iterator<ActiveWisp> it = ACTIVE.iterator();
			while (it.hasNext()) {
				ActiveWisp w = it.next();
				w.age++;
				if (w.age > w.maxAge) {
					it.remove();
					continue;
				}
				ServerLevel level = server.getLevel(w.dimension);
				if (level == null || !level.isLoaded(BlockPos.containing(w.pos))) {
					it.remove();
					continue;
				}
				ServerPlayer caster = server.getPlayerList().getPlayer(w.casterId);
				LivingEntity target = resolveValidTarget(level, caster, w.targetId);

				if (WispMath.shouldRetarget(w.age, ws.retargetIntervalTicks, target != null)) {
					if (target == null && w.targetId != null) {
						claimedTargets.remove(w.targetId);
						w.targetId = null;
					}
					if (target == null) {
						LivingEntity next = pickBestTarget(level, caster, w.pos, ws.searchRadius, claimedTargets);
						if (next != null) {
							w.targetId = next.getUUID();
							claimedTargets.add(w.targetId);
							target = next;
						}
					}
				}

				if (target == null) {
					// Gently hover upward while awaiting a valid target.
					Vec3 drift = new Vec3(0.0, 0.02, 0.0);
					w.pos = w.pos.add(drift);
					if (w.age % 3 == 0) {
						FxSync.sendWispTrail(level, w.spellLevel, w.pos, drift);
					}
					continue;
				}

				Vec3 aim = target.position().add(0.0, target.getBbHeight() * 0.65, 0.0);
				double[] step = WispMath.stepVector(w.pos.x, w.pos.y, w.pos.z, aim.x, aim.y, aim.z, ws.speedBlocksPerTick);
				w.pos = w.pos.add(step[0], step[1], step[2]);

				if (w.age % 2 == 0) {
					FxSync.sendWispTrail(level, w.spellLevel, w.pos, new Vec3(step[0], step[1], step[2]));
				}

				double hitDist = Math.max(ws.hitMargin, target.getBbWidth() * 0.6 + 0.35);
				if (w.pos.distanceToSqr(aim) <= hitDist * hitDist) {
					// Apply exact Glowing mark (spec 05.2: 30 s, zero damage).
					target.addEffect(new MobEffectInstance(MobEffects.GLOWING, glowingTicks, 0, false, true, true));
					FxSync.sendWispImpact(level, w.spellLevel, aim);
					claimedTargets.remove(w.targetId);
					it.remove();
				}
			}
		}
	}

	private static LivingEntity resolveValidTarget(ServerLevel level, ServerPlayer caster, UUID targetId) {
		if (targetId == null) {
			return null;
		}
		Entity e = level.getEntity(targetId);
		if (!(e instanceof LivingEntity living)) {
			return null;
		}
		return isValidTarget(level, caster, living) ? living : null;
	}

	private static LivingEntity pickBestTarget(ServerLevel level, ServerPlayer caster, Vec3 from,
			double radius, Set<UUID> claimed) {
		List<LivingEntity> candidates = findSortedTargets(level, caster, from, radius);
		for (LivingEntity c : candidates) {
			if (!claimed.contains(c.getUUID())) {
				return c;
			}
		}
		return candidates.isEmpty() ? null : candidates.get(0);
	}

	private static List<LivingEntity> findSortedTargets(ServerLevel level, ServerPlayer caster, Vec3 origin, double radius) {
		double r = Math.max(4.0, radius);
		AABB box = AABB.ofSize(origin, r * 2.0, r * 2.0, r * 2.0);
		List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class, box,
				e -> isValidTarget(level, caster, e) && e.position().distanceToSqr(origin) <= r * r);
		list.sort(Comparator.comparingDouble(e -> e.position().distanceToSqr(origin)));
		return list;
	}

	private static boolean isValidTarget(ServerLevel level, ServerPlayer caster, LivingEntity entity) {
		if (entity == null || !entity.isAlive() || entity.isRemoved() || entity.isSpectator()) {
			return false;
		}
		if (caster != null && entity.getUUID().equals(caster.getUUID())) {
			return false;
		}
		if (entity instanceof ServerPlayer && !SpellRules.mayDamage(level, entity)) {
			return false;
		}
		return level.isLoaded(entity.blockPosition());
	}
}
