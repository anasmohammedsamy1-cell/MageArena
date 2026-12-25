package com.magearena.spell.polymorph;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.LocalizedMessages;
import com.magearena.net.FxSync;
import com.magearena.spell.SpellLevel;
import com.magearena.spell.SpellRules;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative Polymorph manager (S07, spec 05 / 06).
 *
 * <ul>
 *   <li>Transforms eligible living mobs and players (including friends — non-damaging spell) into sheep visuals.</li>
 *   <li>Never modifies the target's bounding box/hitbox or persistent invisibility NBT flag.</li>
 *   <li>Never blocks Spell Book use or casting for transformed players.</li>
 *   <li>Bosses ({@code #mage_arena:bosses}) remain immune and notify the caster via translation key.</li>
 *   <li>Damage cancels sheep form immediately at I/II, or after a configurable 1 s delay at III.</li>
 *   <li>Cleanly restores and syncs on expiry, damage break, death, removal, logout, respawn,
 *       dimension change, and server stop.</li>
 * </ul>
 */
public final class PolymorphManager {
	private static final String BOSS_IMMUNE_KEY = "mage_arena.spell.polymorph.boss_immune";

	private static final Map<UUID, Entry> ACTIVE = new HashMap<>();

	private PolymorphManager() {
	}

	public static int activeCount() {
		return ACTIVE.size();
	}

	public static boolean isPolymorphed(Entity entity) {
		return entity != null && ACTIVE.containsKey(entity.getUUID());
	}

	public static boolean isPolymorphed(UUID entityId) {
		return entityId != null && ACTIVE.containsKey(entityId);
	}

	public static int remainingTicks(UUID entityId) {
		Entry entry = entityId == null ? null : ACTIVE.get(entityId);
		return entry == null ? 0 : entry.remainingTicks;
	}

	public static boolean isBreakPending(UUID entityId) {
		Entry entry = entityId == null ? null : ACTIVE.get(entityId);
		return entry != null && entry.breakArmed;
	}

	/** Casts Polymorph around the caster (excludes the caster themselves). */
	public static void cast(ServerPlayer caster, SpellLevel level) {
		ServerLevel world = (ServerLevel) caster.level();
		MageArenaConfig.Polymorph cfg = ConfigManager.get().spells.polymorph;
		double radius = PolymorphMath.radius(level, cfg);
		int durationTicks = PolymorphMath.durationTicks(level, cfg);
		double rSq = radius * radius;

		AABB search = caster.getBoundingBox().inflate(radius);
		List<LivingEntity> candidates = world.getEntitiesOfClass(LivingEntity.class, search,
				e -> e != caster && e.isAlive() && !e.isRemoved() && !e.isSpectator());

		boolean notifiedBoss = false;
		for (LivingEntity target : candidates) {
			if (target.distanceToSqr(caster) > rSq) {
				continue;
			}
			if (SpellRules.isBoss(target)) {
				if (!notifiedBoss) {
					LocalizedMessages.sendThrottled(caster, "spell:polymorph_boss", BOSS_IMMUNE_KEY);
					notifiedBoss = true;
				}
				continue;
			}
			if (target.getType() == EntityTypes.SHEEP) {
				continue;
			}
			applyPolymorph(world, target, level, durationTicks);
		}

		FxSync.sendPolymorphStart(world, level.number(), caster.position().add(0.0, 1.0, 0.0));
	}

	/** Applies or refreshes Polymorph on a single eligible living entity. */
	public static void applyPolymorph(ServerLevel world, LivingEntity target, SpellLevel level, int durationTicks) {
		if (world == null || target == null || !target.isAlive() || target.isRemoved() || SpellRules.isBoss(target)) {
			return;
		}
		UUID id = target.getUUID();
		Entry existing = ACTIVE.get(id);
		if (existing != null) {
			existing.level = PolymorphMath.mergeLevel(existing.level, level);
			existing.remainingTicks = PolymorphMath.mergeDurationTicks(existing.remainingTicks, durationTicks);
			existing.entityId = target.getId();
			existing.dimension = world.dimension();
			FxSync.sendPolymorphSync(world, target.getId(), true);
			return;
		}
		ACTIVE.put(id, new Entry(target.getId(), world.dimension(), level, durationTicks));
		FxSync.sendPolymorphSync(world, target.getId(), true);
		FxSync.sendPolymorphStart(world, level.number(), target.position().add(0.0, 0.6, 0.0));
	}

	/** Handles {@code ServerLivingEntityEvents.AFTER_DAMAGE} (instant cancel at I/II, 1 s delay at III). */
	public static void onDamaged(LivingEntity entity, float damageTaken, MinecraftServer server) {
		if (entity == null || damageTaken <= 0.0F || server == null) {
			return;
		}
		Entry entry = ACTIVE.get(entity.getUUID());
		if (entry == null) {
			return;
		}
		MageArenaConfig.Polymorph cfg = ConfigManager.get().spells.polymorph;
		int delay = PolymorphMath.breakDelayTicks(entry.level, cfg);
		int scheduled = PolymorphMath.scheduleBreak(entry.breakArmed ? entry.breakTicks : 0, delay);
		if (scheduled <= 0) {
			restoreNow(server, entity.getUUID(), entity, entry, true);
			ACTIVE.remove(entity.getUUID());
		} else {
			entry.breakArmed = true;
			entry.breakTicks = scheduled;
		}
	}

	/** Restores and removes an entity immediately (logout, death, respawn, dimension change). */
	public static void restoreEntity(MinecraftServer server, Entity entity) {
		if (entity == null) {
			return;
		}
		Entry entry = ACTIVE.remove(entity.getUUID());
		if (entry != null) {
			restoreNow(server, entity.getUUID(), entity, entry, true);
		}
	}

	/** Sends all active polymorph states in the player's current level to a newly joined/transferred player. */
	public static void syncAllToPlayer(ServerPlayer player) {
		if (player == null || ACTIVE.isEmpty()) {
			return;
		}
		ResourceKey<Level> dim = player.level().dimension();
		for (Entry entry : ACTIVE.values()) {
			if (entry.dimension.equals(dim)) {
				FxSync.sendPolymorphToPlayer(player, entry.entityId, true);
			}
		}
	}

	public static void tick(MinecraftServer server) {
		if (ACTIVE.isEmpty()) {
			return;
		}
		List<UUID> toRemove = new ArrayList<>();
		Iterator<Map.Entry<UUID, Entry>> it = ACTIVE.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, Entry> mapEntry = it.next();
			UUID uuid = mapEntry.getKey();
			Entry entry = mapEntry.getValue();
			ServerLevel world = server.getLevel(entry.dimension);
			if (world == null) {
				toRemove.add(uuid);
				continue;
			}
			Entity entity = world.getEntity(uuid);
			if (entity == null || !entity.isAlive() || entity.isRemoved()) {
				FxSync.sendPolymorphSync(world, entry.entityId, false);
				toRemove.add(uuid);
				continue;
			}
			entry.entityId = entity.getId();
			entry.remainingTicks--;
			if (entry.breakArmed) {
				entry.breakTicks--;
			}
			if (PolymorphMath.shouldExpireAfterTick(entry.remainingTicks, entry.breakTicks, entry.breakArmed)) {
				restoreNow(server, uuid, entity, entry, true);
				toRemove.add(uuid);
			}
		}
		for (UUID id : toRemove) {
			ACTIVE.remove(id);
		}
	}

	/** Clears all active polymorphs on server stop and broadcasts restoration packets to online clients. */
	public static void clear(MinecraftServer server) {
		if (server != null) {
			for (Map.Entry<UUID, Entry> mapEntry : ACTIVE.entrySet()) {
				Entry entry = mapEntry.getValue();
				ServerLevel world = server.getLevel(entry.dimension);
				if (world != null) {
					FxSync.sendPolymorphSync(world, entry.entityId, false);
				}
			}
		}
		ACTIVE.clear();
	}

	private static void restoreNow(MinecraftServer server, UUID uuid, Entity entity, Entry entry, boolean sendFx) {
		if (server == null) {
			return;
		}
		ServerLevel world = server.getLevel(entry.dimension);
		if (world == null && entity != null && entity.level() instanceof ServerLevel sl) {
			world = sl;
		}
		if (world != null) {
			FxSync.sendPolymorphSync(world, entry.entityId, false);
			if (sendFx && entity != null && entity.isAlive() && !entity.isRemoved()) {
				FxSync.sendPolymorphEnd(world, entry.level.number(), entity.position().add(0.0, 0.6, 0.0));
			}
		}
	}

	private static final class Entry {
		int entityId;
		ResourceKey<Level> dimension;
		SpellLevel level;
		int remainingTicks;
		boolean breakArmed;
		int breakTicks;

		Entry(int entityId, ResourceKey<Level> dimension, SpellLevel level, int remainingTicks) {
			this.entityId = entityId;
			this.dimension = dimension;
			this.level = level;
			this.remainingTicks = remainingTicks;
		}
	}
}
