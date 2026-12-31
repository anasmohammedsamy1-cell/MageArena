package com.magearena.mobs;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Narrow swamp-only hazard behavior for vanilla {@code minecraft:frog} (spec 10).
 *
 * <p>Only activates for vanilla frogs inside {@code minecraft:swamp} or {@code minecraft:mangrove_swamp}.
 * Distinct from the custom {@link FrogWarriorEntity}. Uses a bounded tracked map with zero world scans
 * and never adds duplicate Toad drops (S11's {@code minecraft:entities/frog} loot pool remains intact).
 */
public final class SwampFrogHazardService {
	private static final Identifier VANILLA_FROG_ID = Identifier.fromNamespaceAndPath("minecraft", "frog");

	private record TrackedFrog(UUID frogId, UUID targetPlayerId, ResourceKey<Level> dimension, long nextAttackTick) {
	}

	private static final Map<UUID, TrackedFrog> TRACKED = new LinkedHashMap<>();

	private SwampFrogHazardService() {
	}

	public static synchronized int trackedCount() {
		return TRACKED.size();
	}

	public static synchronized void clear() {
		TRACKED.clear();
	}

	public static boolean isVanillaFrog(Entity entity) {
		if (entity == null) {
			return false;
		}
		Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
		return VANILLA_FROG_ID.equals(key);
	}

	public static boolean isSwampBiome(ServerLevel level, Entity entity) {
		Holder<Biome> biome = level.getBiome(entity.blockPosition());
		return biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP);
	}

	/** Called from ServerLivingEntityEvents.AFTER_DAMAGE to register retaliation only for swamp vanilla frogs. */
	public static void onAfterDamage(LivingEntity entity, DamageSource source, float damageTaken, boolean blocked) {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		if (!cfg.swampFrogHazardEnabled || blocked || damageTaken <= 0.0F) {
			return;
		}
		if (!(entity.level() instanceof ServerLevel sl) || !(entity instanceof Mob frog) || !isVanillaFrog(frog)) {
			return;
		}
		if (!(source.getEntity() instanceof ServerPlayer attacker) || attacker.isCreative() || attacker.isSpectator()) {
			return;
		}
		if (!isSwampBiome(sl, frog)) {
			return;
		}
		synchronized (SwampFrogHazardService.class) {
			if (!TRACKED.containsKey(frog.getUUID()) && TRACKED.size() >= Math.max(1, cfg.swampFrogMaxTracked)) {
				return;
			}
			TRACKED.put(frog.getUUID(), new TrackedFrog(
					frog.getUUID(), attacker.getUUID(), sl.dimension(), sl.getGameTime() + 10L));
		}
	}

	/** Ticks only the bounded tracked frog retaliation map (zero world/chunk scans). */
	public static void tick(MinecraftServer server) {
		MageArenaConfig.Mobs cfg = ConfigManager.get().mobs;
		if (!cfg.swampFrogHazardEnabled) {
			clear();
			return;
		}
		if (server.getTickCount() % 5 != 0) {
			return;
		}
		synchronized (SwampFrogHazardService.class) {
			if (TRACKED.isEmpty()) {
				return;
			}
			Iterator<Map.Entry<UUID, TrackedFrog>> it = TRACKED.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<UUID, TrackedFrog> mapEntry = it.next();
				TrackedFrog tf = mapEntry.getValue();
				ServerLevel sl = server.getLevel(tf.dimension());
				if (sl == null) {
					it.remove();
					continue;
				}
				Entity e = sl.getEntity(tf.frogId());
				ServerPlayer player = server.getPlayerList().getPlayer(tf.targetPlayerId());
				if (!(e instanceof Mob frog) || !frog.isAlive() || player == null || !player.isAlive()
						|| player.isCreative() || player.isSpectator()
						|| !player.level().dimension().equals(tf.dimension())
						|| !isSwampBiome(sl, frog)) {
					it.remove();
					continue;
				}
				double dist = frog.distanceTo(player);
				if (dist > 16.0) {
					it.remove();
					continue;
				}
				if (dist <= cfg.swampFrogAggroRange && sl.getGameTime() >= tf.nextAttackTick()) {
					player.hurtServer(sl, sl.damageSources().mobAttack(frog), (float) cfg.swampFrogDamage);
					sl.playSound(null, frog.getX(), frog.getY(), frog.getZ(),
							SoundEvents.FROG_TONGUE, SoundSource.NEUTRAL, 0.55F, 1.25F);
					mapEntry.setValue(new TrackedFrog(tf.frogId(), tf.targetPlayerId(), tf.dimension(),
							sl.getGameTime() + Math.max(10, cfg.swampFrogCooldownTicks)));
				}
			}
		}
	}
}
