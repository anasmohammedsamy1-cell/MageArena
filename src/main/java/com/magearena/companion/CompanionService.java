package com.magearena.companion;

import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.MageAttachments;
import com.magearena.npc.GnomePeddler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Server-authoritative lifecycle manager for S16 player-owned companions.
 *
 * <p>Authoritative ownership, deployment flag, active entity UUID, XP, and level live in
 * {@link MageAttachments#COMPANION_DATA}. Runtime maps only deduplicate kill XP and track active
 * Mushroom Man distraction marks, and are cleared cleanly on server stop.
 */
public final class CompanionService {
	private static final int MAX_TRACKED_KILLS = 512;
	private static final int MAX_DISTRACTION_MARKS = 512;
	private static final long DISTRACTION_TTL_MS = 20_000L;

	private static final Map<UUID, Long> CREDITED_KILLS = new LinkedHashMap<>();
	private static final Map<UUID, DistractionMark> DISTRACTION_MARKS = new LinkedHashMap<>();

	private record DistractionMark(UUID ownerUuid, long expiresAtMs) {
	}

	private CompanionService() {
	}

	/** Clears transient runtime dedup/distraction maps on server stop or test teardown. */
	public static void clear() {
		CREDITED_KILLS.clear();
		DISTRACTION_MARKS.clear();
	}

	public static CompanionPlayerData data(ServerPlayer player) {
		return player.getAttachedOrCreate(MageAttachments.COMPANION_DATA);
	}

	public static void setData(ServerPlayer player, CompanionPlayerData data) {
		player.setAttached(MageAttachments.COMPANION_DATA, data);
	}

	public static ServerPlayer onlineOwner(MinecraftServer server, AbstractCompanionEntity entity) {
		UUID ownerId = entity.ownerUuid();
		if (server == null || ownerId == null) {
			return null;
		}
		return server.getPlayerList().getPlayer(ownerId);
	}

	/** Resolves {@code minecraft:block.stone.hit} without referencing removed MC 26.4 constants. */
	public static SoundEvent stoneHitSound() {
		Identifier id = Identifier.fromNamespaceAndPath("minecraft", "block.stone.hit");
		return BuiltInRegistries.SOUND_EVENT.getOptional(id)
				.orElseGet(() -> unwrapSound(SoundEvents.AMETHYST_BLOCK_CHIME));
	}

	private static SoundEvent unwrapSound(SoundEvent sound) {
		return sound;
	}

	private static SoundEvent unwrapSound(Holder<SoundEvent> holder) {
		return holder.value();
	}

	/**
	 * Strict target-safety filter used by both Golem combat and Mushroom Man distraction:
	 * never targets players, villagers, wandering traders, Gnome Peddlers, Iron Golems, or companions.
	 */
	public static boolean isValidHostileTarget(AbstractCompanionEntity source, LivingEntity candidate) {
		if (source == null || candidate == null || candidate == source) {
			return false;
		}
		boolean alive = candidate.isAlive() && candidate.getHealth() > 0.01F && !candidate.isSpectator();
		boolean isPlayer = candidate instanceof Player;
		boolean isFriendlyNpc = candidate instanceof Villager
				|| candidate instanceof WanderingTrader
				|| candidate instanceof GnomePeddler;
		boolean isCompanion = candidate instanceof AbstractCompanionEntity;
		boolean isIronGolem = candidate instanceof IronGolem;
		boolean isHostile = candidate instanceof Monster || candidate instanceof Enemy;
		return CompanionRules.isValidCombatTarget(
				alive, isHostile, isPlayer, isFriendlyNpc, isCompanion, isIronGolem);
	}

	/** Records that a hostile mob was distracted by {@code ownerUuid}'s Mushroom Man. */
	public static void markDistracted(UUID hostileMobUuid, UUID ownerUuid) {
		if (hostileMobUuid == null || ownerUuid == null) {
			return;
		}
		pruneDistractionMarks();
		DISTRACTION_MARKS.put(hostileMobUuid,
				new DistractionMark(ownerUuid, System.currentTimeMillis() + DISTRACTION_TTL_MS));
	}

	/** Returns the owner UUID if {@code hostileMobUuid} currently has an active distraction mark. */
	public static UUID distractedByOwner(UUID hostileMobUuid) {
		if (hostileMobUuid == null) {
			return null;
		}
		DistractionMark mark = DISTRACTION_MARKS.get(hostileMobUuid);
		if (mark == null) {
			return null;
		}
		if (System.currentTimeMillis() > mark.expiresAtMs()) {
			DISTRACTION_MARKS.remove(hostileMobUuid);
			return null;
		}
		return mark.ownerUuid();
	}

	/** Finds an already-loaded live companion entity by UUID across all server dimensions. */
	public static AbstractCompanionEntity findLoadedByUuid(MinecraftServer server, String uuidStr) {
		if (server == null || uuidStr == null || uuidStr.isBlank()) {
			return null;
		}
		UUID uuid;
		try {
			uuid = UUID.fromString(uuidStr);
		} catch (IllegalArgumentException ignored) {
			return null;
		}
		for (ServerLevel level : server.getAllLevels()) {
			Entity found = level.getEntity(uuid);
			if (found instanceof AbstractCompanionEntity companion && companion.isAlive() && companion.getHealth() > 0.01F) {
				return companion;
			}
		}
		return null;
	}

	/** Discards any loaded entity matching {@code uuidStr} across all server dimensions. */
	private static void discardLoadedByUuid(MinecraftServer server, String uuidStr) {
		if (server == null || uuidStr == null || uuidStr.isBlank()) {
			return;
		}
		UUID uuid;
		try {
			uuid = UUID.fromString(uuidStr);
		} catch (IllegalArgumentException ignored) {
			return;
		}
		for (ServerLevel level : server.getAllLevels()) {
			Entity found = level.getEntity(uuid);
			if (found instanceof AbstractCompanionEntity companion) {
				companion.discard();
			}
		}
	}

	/**
	 * Summons/deploys the companion, teleports an existing one to the owner, or recalls/stores it.
	 * Strictly enforces at most 1 Golem and 1 Mushroom Man per player.
	 */
	public static AbstractCompanionEntity interactCharm(ServerLevel level, ServerPlayer player,
			CompanionType type, boolean forceRecall) {
		if (forceRecall) {
			recallForPlayer(level.getServer(), player, type, true);
			return null;
		}
		CompanionPlayerData current = data(player);
		CompanionPlayerData.CompanionSlot slot = current.slotFor(type);
		if (slot.deployed()) {
			AbstractCompanionEntity existing = findLoadedByUuid(level.getServer(), slot.activeEntityUuid());
			if (existing != null && existing.level() == level) {
				double[] pos = findSafePosNearOwner(level, player, type);
				existing.setPos(pos[0], pos[1], pos[2]);
				existing.setDeltaMovement(0.0, 0.0, 0.0);
				existing.syncVelocity = true;
				player.sendSystemMessage(Component.translatable(
						"mage_arena.companion.teleported", Component.translatable(type.nameKey())));
				return existing;
			}
		}
		return summonForPlayer(level, player, type);
	}

	/**
	 * Summons (or safely replaces a stale unloaded pointer for) a player's companion.
	 * Preserves all stored XP and level.
	 */
	public static AbstractCompanionEntity summonForPlayer(ServerLevel level, ServerPlayer player, CompanionType type) {
		return summonWithInserter(level, player, type, level::addFreshEntity);
	}

	/**
	 * Core summon sequence shared by production and regression tests: persists the authoritative
	 * deployed slot <b>before</b> entity insertion so synchronous {@code ServerEntityEvents.ENTITY_LOAD}
	 * accepts the new entity, and rolls back cleanly if insertion fails or discards the entity.
	 */
	public static AbstractCompanionEntity summonWithInserter(ServerLevel level, ServerPlayer player,
			CompanionType type, Predicate<AbstractCompanionEntity> inserter) {
		CompanionPlayerData previousData = data(player);
		CompanionPlayerData.CompanionSlot slot = previousData.slotFor(type);
		// Discard any existing loaded copy so repeated use or stale pointers never duplicate.
		discardLoadedByUuid(level.getServer(), slot.activeEntityUuid());

		double[] pos = findSafePosNearOwner(level, player, type);
		AbstractCompanionEntity entity = createEntity(level, type);
		entity.setPos(pos[0], pos[1], pos[2]);
		entity.setOwnerUuid(player.getUUID());
		entity.setProgression(slot.xp(), slot.level(), true);
		entity.setPersistenceRequired();

		// Register the authoritative deployed slot BEFORE inserting the entity so synchronous
		// ServerEntityEvents.ENTITY_LOAD -> validateLoadedEntity() accepts this entity.
		String dimId = level.dimension().identifier().toString();
		CompanionPlayerData.CompanionSlot nextSlot =
				slot.withDeployed(entity.getStringUUID(), dimId, pos[0], pos[1], pos[2]);
		setData(player, data(player).withSlot(type, nextSlot));

		boolean added;
		try {
			added = inserter.test(entity);
		} catch (RuntimeException ex) {
			setData(player, data(player).withSlot(type, slot.withStored()));
			if (!entity.isRemoved()) {
				entity.discard();
			}
			throw ex;
		}
		if (!added || entity.isRemoved()) {
			// Roll back so no ghost deployed UUID remains, and do NOT emit summon FX or success chat.
			setData(player, data(player).withSlot(type, slot.withStored()));
			if (!entity.isRemoved()) {
				entity.discard();
			}
			return null;
		}

		if (!ConfigManager.get().accessibility.reduceMotion) {
			level.sendParticles(ParticleTypes.ENCHANT, pos[0], pos[1] + 0.9, pos[2], 14, 0.4, 0.5, 0.4, 0.05);
		}
		level.playSound(null, pos[0], pos[1], pos[2],
				SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.85F, 1.15F);
		player.sendSystemMessage(Component.translatable(
				"mage_arena.companion.summoned",
				Component.translatable(type.nameKey()),
				Component.translatable(CompanionRules.rankKey(nextSlot.level())),
				CompanionRules.romanLevel(nextSlot.level())));
		return entity;
	}

	/** Recalls/stores a player's companion, discarding the live entity while preserving XP & level. */
	public static boolean recallForPlayer(MinecraftServer server, ServerPlayer player,
			CompanionType type, boolean notify) {
		CompanionPlayerData current = data(player);
		CompanionPlayerData.CompanionSlot slot = current.slotFor(type);
		boolean wasDeployed = slot.deployed() || !slot.activeEntityUuid().isBlank();
		discardLoadedByUuid(server, slot.activeEntityUuid());
		setData(player, current.withSlot(type, slot.withStored()));
		if (notify) {
			if (wasDeployed) {
				player.sendSystemMessage(Component.translatable(
						"mage_arena.companion.recalled", Component.translatable(type.nameKey())));
			} else {
				player.sendSystemMessage(Component.translatable(
						"mage_arena.companion.not_deployed", Component.translatable(type.nameKey())));
			}
		}
		return wasDeployed;
	}

	/** Handles companion death once: clears deployed state/UUID while preserving XP and level for resummon. */
	public static void onCompanionDied(ServerLevel level, AbstractCompanionEntity companion) {
		ServerPlayer owner = onlineOwner(level.getServer(), companion);
		if (owner == null) {
			return;
		}
		CompanionType type = companion.companionType();
		CompanionPlayerData current = data(owner);
		CompanionPlayerData.CompanionSlot slot = current.slotFor(type);
		// Only clear if this dying entity is actually the authoritative copy.
		if (!CompanionRules.isAuthoritativeEntity(slot.deployed(), slot.activeEntityUuid(), companion.getStringUUID())) {
			return;
		}
		setData(owner, current.withSlot(type, slot.withStored()));
		owner.sendSystemMessage(Component.translatable(
				"mage_arena.companion.died",
				Component.translatable(type.nameKey()),
				Component.translatable(CompanionRules.rankKey(slot.level()))));
	}

	/**
	 * Anti-duplication validator run on {@code ServerEntityEvents.ENTITY_LOAD} and periodically
	 * inside {@link AbstractCompanionEntity#aiStep()}. Discards any duplicate or stale entity.
	 */
	public static boolean validateLoadedEntity(ServerLevel level, AbstractCompanionEntity entity) {
		ServerPlayer owner = onlineOwner(level.getServer(), entity);
		if (owner == null) {
			// Owner is offline: leave dormant so no data is mutated; login reconciliation cleans up.
			return true;
		}
		CompanionPlayerData.CompanionSlot slot = data(owner).slotFor(entity.companionType());
		if (!CompanionRules.isAuthoritativeEntity(slot.deployed(), slot.activeEntityUuid(), entity.getStringUUID())) {
			entity.discard();
			return false;
		}
		// Keep entity synced with authoritative persisted progression.
		if (entity.companionXp() != slot.xp() || entity.companionLevel() != slot.level()) {
			entity.setProgression(slot.xp(), slot.level(), false);
		}
		return true;
	}

	/** Hooked into {@code ServerEntityEvents.ENTITY_LOAD}. */
	public static void onEntityLoad(Entity entity, ServerLevel level) {
		if (entity instanceof AbstractCompanionEntity companion) {
			validateLoadedEntity(level, companion);
		}
	}

	/** Right-clicking your own companion while sneaking recalls/stores it cleanly. */
	public static InteractionResult onUseEntity(Player player, Level level, InteractionHand hand,
			Entity entity, EntityHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || !(entity instanceof AbstractCompanionEntity companion)) {
			return InteractionResult.PASS;
		}
		if (!player.isShiftKeyDown()) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		if (!companion.isOwnedBy(sp.getUUID())) {
			sp.sendSystemMessage(Component.translatable("mage_arena.companion.not_owner"));
			return InteractionResult.FAIL;
		}
		recallForPlayer(sl.getServer(), sp, companion.companionType(), true);
		return InteractionResult.SUCCESS;
	}

	/** Re-deploys any {@code deployed=true} companion on player join without duplicating. */
	public static void onPlayerJoin(ServerPlayer player) {
		ServerLevel level = (ServerLevel) player.level();
		CompanionPlayerData current = data(player);
		for (CompanionType type : CompanionType.values()) {
			CompanionPlayerData.CompanionSlot slot = current.slotFor(type);
			if (slot.deployed()) {
				AbstractCompanionEntity existing = findLoadedByUuid(level.getServer(), slot.activeEntityUuid());
				if (existing == null) {
					summonForPlayer(level, player, type);
					current = data(player);
				}
			}
		}
	}

	/** Despawns live loaded copies on disconnect while keeping {@code deployed=true} for next login. */
	public static void onPlayerDisconnect(MinecraftServer server, ServerPlayer player) {
		CompanionPlayerData current = data(player);
		CompanionPlayerData updated = current;
		for (CompanionType type : CompanionType.values()) {
			CompanionPlayerData.CompanionSlot slot = current.slotFor(type);
			discardLoadedByUuid(server, slot.activeEntityUuid());
			if (!slot.activeEntityUuid().isBlank()) {
				updated = updated.withSlot(type, slot.withClearedEntityPointer());
			}
		}
		if (updated != current) {
			setData(player, updated);
		}
	}

	/** Moves deployed companions cleanly to the owner's new dimension without duplicating. */
	public static void onPlayerChangeLevel(ServerPlayer player, ServerLevel destination) {
		CompanionPlayerData current = data(player);
		for (CompanionType type : CompanionType.values()) {
			if (current.slotFor(type).deployed()) {
				summonForPlayer(destination, player, type);
				current = data(player);
			}
		}
	}

	/** Consumes and returns the active distraction owner UUID for {@code hostileMobUuid}, if unexpired. */
	private static UUID consumeDistractionMark(UUID hostileMobUuid) {
		if (hostileMobUuid == null) {
			return null;
		}
		DistractionMark mark = DISTRACTION_MARKS.remove(hostileMobUuid);
		if (mark == null || System.currentTimeMillis() > mark.expiresAtMs()) {
			return null;
		}
		return mark.ownerUuid();
	}

	/**
	 * Hooked into {@code ServerLivingEntityEvents.AFTER_DEATH} (note: Fabric API 26.4
	 * {@code AFTER_DAMAGE} is guarded by {@code !isDeadOrDying()} and never fires on lethal hits).
	 * Handles companion death safety net and credits Golem / Mushroom Man kill XP once per victim.
	 */
	public static void onAfterDeath(LivingEntity victim, DamageSource source) {
		if (victim == null || !(victim.level() instanceof ServerLevel sl)) {
			return;
		}
		if (victim instanceof AbstractCompanionEntity companion) {
			onCompanionDied(sl, companion);
			return;
		}
		Entity attacker = source != null ? source.getEntity() : null;
		if (attacker instanceof GolemCompanionEntity golem) {
			creditKillXp(sl, golem, victim);
		}
		// If a hostile mob distracted by a player's Mushroom Man dies to the owner or their Golem, credit it once.
		UUID distractionOwnerId = consumeDistractionMark(victim.getUUID());
		if (distractionOwnerId != null) {
			boolean killedByOwnerOrGolem = (attacker instanceof ServerPlayer sp && sp.getUUID().equals(distractionOwnerId))
					|| (attacker instanceof GolemCompanionEntity g && g.isOwnedBy(distractionOwnerId));
			if (killedByOwnerOrGolem) {
				ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(distractionOwnerId);
				if (owner != null) {
					CompanionPlayerData.CompanionSlot slot = data(owner).slotFor(CompanionType.MUSHROOM_MAN);
					AbstractCompanionEntity mush = findLoadedByUuid(sl.getServer(), slot.activeEntityUuid());
					if (mush instanceof MushroomManCompanionEntity mushroomMan) {
						creditKillXp(sl, mushroomMan, victim);
					}
				}
			}
		}
	}

	/**
	 * Awards XP exactly once per eligible hostile kill to the given companion's owner attachment
	 * and live entity.
	 */
	public static boolean creditKillXp(ServerLevel level, AbstractCompanionEntity companion, LivingEntity victim) {
		if (companion == null || victim == null) {
			return false;
		}
		ServerPlayer owner = onlineOwner(level.getServer(), companion);
		boolean hasOwner = owner != null;
		boolean isHostile = victim instanceof Monster || victim instanceof Enemy;
		boolean isPlayer = victim instanceof Player;
		boolean isFriendlyNpc = victim instanceof Villager
				|| victim instanceof WanderingTrader
				|| victim instanceof GnomePeddler;
		boolean isCompanion = victim instanceof AbstractCompanionEntity;

		// Use composite key (companionType + victimUuid) so a Golem killing a Mushroom-distracted mob
		// credits the Golem once and the Mushroom Man once, while never double-crediting either.
		String dedupKey = companion.companionType().id() + ":" + victim.getStringUUID();
		UUID dedupUuid = UUID.nameUUIDFromBytes(dedupKey.getBytes(java.nio.charset.StandardCharsets.UTF_8));
		boolean alreadyCredited = CREDITED_KILLS.containsKey(dedupUuid);

		if (!CompanionRules.isEligibleKillForXp(hasOwner, isHostile, isPlayer, isFriendlyNpc, isCompanion, alreadyCredited)) {
			return false;
		}
		pruneCreditedKills();
		CREDITED_KILLS.put(dedupUuid, System.currentTimeMillis());

		int xpGain = ConfigManager.get().companions.xpPerHostileKill;
		return awardXp(level, owner, companion.companionType(), xpGain, companion).gainedXp() > 0;
	}

	/** Grants XP to a player's companion, persists immediately, scales stats, and triggers level-up FX. */
	public static CompanionRules.XpAwardResult awardXp(ServerLevel level, ServerPlayer owner,
			CompanionType type, int amount, AbstractCompanionEntity liveEntity) {
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		CompanionPlayerData current = data(owner);
		CompanionPlayerData.CompanionSlot slot = current.slotFor(type);
		CompanionRules.XpAwardResult result = CompanionRules.awardXp(
				slot.xp(), amount, cfg.maxXp, cfg.adeptXpThreshold, cfg.masterXpThreshold);
		setData(owner, current.withSlot(type, slot.withProgress(result.newXp(), result.newLevel())));

		AbstractCompanionEntity targetEntity = liveEntity != null
				? liveEntity
				: findLoadedByUuid(level.getServer(), slot.activeEntityUuid());
		if (targetEntity != null) {
			targetEntity.setProgression(result.newXp(), result.newLevel(), result.leveledUp());
			if (result.leveledUp()) {
				playLevelUpEffects(level, owner, targetEntity, result.newLevel());
			}
		} else if (result.leveledUp()) {
			owner.sendSystemMessage(Component.translatable(
					"mage_arena.companion.level_up",
					Component.translatable(type.nameKey()),
					Component.translatable(CompanionRules.rankKey(result.newLevel())),
					CompanionRules.romanLevel(result.newLevel())));
		}
		return result;
	}

	private static void playLevelUpEffects(ServerLevel level, ServerPlayer owner,
			AbstractCompanionEntity companion, int newLevel) {
		companion.triggerLevelUpFlash();
		MageArenaConfig.Companions cfg = ConfigManager.get().companions;
		boolean reduceMotion = ConfigManager.get().accessibility.reduceMotion;
		if (!reduceMotion && cfg.levelUpParticleCount > 0) {
			int count = Math.min(32, cfg.levelUpParticleCount);
			level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
					companion.getX(), companion.getY() + 1.0, companion.getZ(),
					count, 0.45, 0.55, 0.45, 0.15);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
					companion.getX(), companion.getY() + 0.8, companion.getZ(),
					Math.max(4, count / 2), 0.5, 0.4, 0.5, 0.04);
		}
		level.playSound(null, companion.getX(), companion.getY(), companion.getZ(),
				unwrapSound(SoundEvents.PLAYER_LEVELUP), SoundSource.NEUTRAL, 0.8F, 1.15F);
		level.playSound(null, companion.getX(), companion.getY(), companion.getZ(),
				SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.7F, 1.35F);
		owner.sendSystemMessage(Component.translatable(
				"mage_arena.companion.level_up",
				Component.translatable(companion.companionType().nameKey()),
				Component.translatable(CompanionRules.rankKey(newLevel)),
				CompanionRules.romanLevel(newLevel)));
	}

	/** Picks a safe nearby spot beside the owner (offset left/right by type so both stand cleanly together). */
	public static double[] findSafePosNearOwner(ServerLevel level, ServerPlayer owner, CompanionType type) {
		double yawRad = Math.toRadians(owner.getYRot());
		double side = type == CompanionType.GOLEM ? -1.4 : 1.4;
		double x = owner.getX() + Math.cos(yawRad) * side - Math.sin(yawRad) * 1.2;
		double z = owner.getZ() + Math.sin(yawRad) * side + Math.cos(yawRad) * 1.2;
		double y = owner.getY();
		BlockPos base = BlockPos.containing(x, y, z);
		if (!level.getBlockState(base).isAir() && level.getBlockState(base.above()).isAir()) {
			y = base.above().getY();
		}
		return new double[] { x, y, z };
	}

	private static AbstractCompanionEntity createEntity(ServerLevel level, CompanionType type) {
		return type == CompanionType.GOLEM
				? new GolemCompanionEntity(S16Companions.GOLEM_COMPANION, level)
				: new MushroomManCompanionEntity(S16Companions.MUSHROOM_MAN_COMPANION, level);
	}

	private static void pruneCreditedKills() {
		if (CREDITED_KILLS.size() < MAX_TRACKED_KILLS) {
			return;
		}
		Iterator<Map.Entry<UUID, Long>> it = CREDITED_KILLS.entrySet().iterator();
		while (it.hasNext() && CREDITED_KILLS.size() >= MAX_TRACKED_KILLS / 2) {
			it.next();
			it.remove();
		}
	}

	private static void pruneDistractionMarks() {
		long now = System.currentTimeMillis();
		DISTRACTION_MARKS.entrySet().removeIf(e -> now > e.getValue().expiresAtMs());
		if (DISTRACTION_MARKS.size() >= MAX_DISTRACTION_MARKS) {
			Iterator<Map.Entry<UUID, DistractionMark>> it = DISTRACTION_MARKS.entrySet().iterator();
			while (it.hasNext() && DISTRACTION_MARKS.size() >= MAX_DISTRACTION_MARKS / 2) {
				it.next();
				it.remove();
			}
		}
	}
}
