package com.magearena.world.dungeon;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import com.magearena.world.MageArenaWorldData;
import com.magearena.world.build.PlacementJobState;
import com.magearena.world.build.PlacementScheduler;
import com.magearena.world.flag.FlagDefinition;
import com.magearena.world.flag.FlagSite;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongConsumer;

/**
 * Automatic, deterministic, idempotent, crash-safe world generator for the 5 Flag Dungeon sites.
 *
 * <p>Strategy (recorded in CONTEXT.md):
 * Vanilla {@code StructurePlacement} runs inside {@code ChunkGenerator.createStructures} before a
 * {@code ServerLevel}, spawn position, or {@code SavedData} exists, so it cannot consume the persisted
 * cross-dimension 5-flag chain computed via {@code findClosestBiome3d}. Instead, S05 triggers
 * placement lazily via {@code ServerChunkEvents.CHUNK_LOAD} when chunks near a {@link FlagSite}
 * first load, splits writes across ticks via {@link PlacementScheduler} (zero hitches), and persists
 * {@code UNPLACED -> PLACING -> PLACED} inside {@link MageArenaWorldData} so reloads or crashes
 * mid-placement resume cleanly without ever placing twice or overwriting a cleared dungeon.
 *
 * <p>Hook: each flag maps to a {@code structureId} + {@link StructureProvider} in {@link #PROVIDERS}.
 * Sessions S16–S21 replace each placeholder by calling {@link #register(int, String, StructureProvider)}.
 */
public final class FlagSiteGenerator {
	/** Swappable per-flag dungeon generator hook (real dungeons replace the S05 test layouts in S16–S21). */
	public interface StructureProvider {
		int schedule(String jobName, ServerLevel level, BlockPos origin, int flagIndex, long seed,
				LongConsumer onCompleteTotalMs);

		long buildImmediate(ServerLevel level, BlockPos origin, int flagIndex, long seed);

		default boolean isPendingNatural(String jobName) {
			return TestDungeonBuilder.isPendingNatural(jobName);
		}

		default void cancelNatural(String jobName) {
			TestDungeonBuilder.cancelNatural(jobName);
		}

		default BlockPos footprintMin(BlockPos origin) {
			return TestDungeonBuilder.footprintMin(origin);
		}

		default BlockPos footprintMax(BlockPos origin) {
			return TestDungeonBuilder.footprintMax(origin);
		}

		default BlockPos entranceLanding(BlockPos origin) {
			return TestDungeonBuilder.entranceLanding(origin);
		}

		default void clearTransient() {
		}
	}

	private record RegisteredStructure(String structureId, StructureProvider provider) {
	}

	public enum TeleportRequestStatus {
		TELEPORTED_EXISTING,
		STARTED_GENERATION,
		ALREADY_IN_PROGRESS,
		INVALID_STATE
	}

	public record TeleportRequestResult(TeleportRequestStatus status, BlockPos landing, int flagIndex,
			boolean awaitingArrival) {
	}

	private record TicketKey(String dimensionId, ChunkPos chunk) {
	}

	private static final int TELEPORT_TICKET_RADIUS = 2;
	private static final int TELEPORT_TIMEOUT_TICKS = 300;

	private static final class PendingTeleport {
		final UUID playerId;
		final int flagIndex;
		final String dimensionId;
		final ServerLevel targetLevel;
		final ChunkPos originChunk;
		final int requestedTick;
		final int timeoutTicks;
		final boolean notifyAsExisting;
		BlockPos approxOrigin;
		BlockPos landing;
		boolean scheduleAttempted;
		boolean ticketAcquired;

		PendingTeleport(UUID playerId, int flagIndex, String dimensionId, ServerLevel targetLevel,
				ChunkPos originChunk, BlockPos approxOrigin, BlockPos landing, int requestedTick,
				int timeoutTicks, boolean notifyAsExisting) {
			this.playerId = playerId;
			this.flagIndex = flagIndex;
			this.dimensionId = dimensionId;
			this.targetLevel = targetLevel;
			this.originChunk = originChunk;
			this.approxOrigin = approxOrigin.immutable();
			this.landing = landing.immutable();
			this.requestedTick = requestedTick;
			this.timeoutTicks = timeoutTicks;
			this.notifyAsExisting = notifyAsExisting;
		}
	}

	private static final Map<Integer, RegisteredStructure> PROVIDERS = new HashMap<>();
	private static final Set<Integer> ACTIVE_JOBS = ConcurrentHashMap.newKeySet();
	private static final Map<UUID, PendingTeleport> PENDING_TELEPORTS = new ConcurrentHashMap<>();
	private static final Map<TicketKey, Integer> TELEPORT_TICKET_REFS = new HashMap<>();
	private static final AtomicInteger SUPPRESS_CHUNK_LOAD = new AtomicInteger();

	static {
		StructureProvider defaultTestProvider = new StructureProvider() {
			@Override
			public int schedule(String jobName, ServerLevel level, BlockPos origin, int flagIndex, long seed,
					LongConsumer onCompleteTotalMs) {
				return TestDungeonBuilder.scheduleNatural(jobName, level, origin, flagIndex, seed, onCompleteTotalMs);
			}

			@Override
			public long buildImmediate(ServerLevel level, BlockPos origin, int flagIndex, long seed) {
				return TestDungeonBuilder.buildImmediateNatural(level, origin, flagIndex, seed);
			}
		};
		for (FlagDefinition def : FlagDefinition.ALL) {
			PROVIDERS.put(def.index(), new RegisteredStructure(def.placeholderStructureId(), defaultTestProvider));
		}
	}

	private FlagSiteGenerator() {
	}

	/** Swaps the structure generator for a flag index (hook for S16–S21 bespoke Flag Dungeons). */
	public static void register(int flagIndex, String structureId, StructureProvider provider) {
		PROVIDERS.put(flagIndex, new RegisteredStructure(structureId, provider));
	}

	/** Returns the registered structure identifier for {@code flagIndex}. */
	public static String structureIdFor(int flagIndex) {
		RegisteredStructure reg = PROVIDERS.get(flagIndex);
		return reg != null ? reg.structureId() : FlagDefinition.byIndex(flagIndex).placeholderStructureId();
	}

	/** Clears transient in-flight job tracking and releases pending teleport tickets on server stop. */
	public static void clearTransient() {
		releaseAllTeleportTickets();
		PENDING_TELEPORTS.clear();
		ACTIVE_JOBS.clear();
		PENDING_FLAGS.clear();
		PENDING_CHUNKS.clear();
		DEFERRED_REQUESTS.clear();
		com.magearena.world.dungeon.TestDungeonBuilder.clearTransient();
		for (RegisteredStructure reg : PROVIDERS.values()) {
			reg.provider().clearTransient();
		}
	}

	/** Cleans up any pending async teleport request when a player disconnects. */
	public static void onPlayerDisconnect(UUID playerId) {
		if (playerId == null) {
			return;
		}
		PendingTeleport removed = PENDING_TELEPORTS.remove(playerId);
		if (removed != null) {
			releaseTeleportTicket(removed);
		}
	}

	public static int pendingTeleportCount() {
		return PENDING_TELEPORTS.size();
	}

	public static boolean hasPendingTeleport(UUID playerId) {
		return playerId != null && PENDING_TELEPORTS.containsKey(playerId);
	}

	public static boolean isJobActive(int flagIndex) {
		return ACTIVE_JOBS.contains(flagIndex);
	}

	public static String jobNameFor(int flagIndex) {
		return "flag_site_" + flagIndex;
	}

	/** Deterministic per-flag seed derived from world seed and flag index. */
	public static long siteSeed(long worldSeed, int flagIndex) {
		return worldSeed ^ (0x9E37_79B9_7F4A_7C15L * flagIndex);
	}

	/** Coordinate-only request queued by {@code ServerChunkEvents.CHUNK_LOAD}. */
	private record DeferredRequest(String dimensionId, int chunkX, int chunkZ, long readyTick) {
	}

	private record ChunkRequestKey(String dimensionId, int chunkX, int chunkZ) {
	}

	private static final java.util.Queue<DeferredRequest> DEFERRED_REQUESTS = new java.util.concurrent.ConcurrentLinkedQueue<>();
	private static final Set<ChunkRequestKey> PENDING_CHUNKS = ConcurrentHashMap.newKeySet();
	private static final Set<Integer> PENDING_FLAGS = ConcurrentHashMap.newKeySet();

	/**
	 * Called from {@code ServerChunkEvents.CHUNK_LOAD}. This method never schedules work with
	 * {@code server.execute()}: that executor may run inline from the chunk-source main-thread task.
	 * It also never reads saved data or terrain, even when the callback happens on the server thread.
	 * The later server-tick drain performs the persisted-site lookup and all generation work.
	 */
	public static boolean onChunkLoad(ServerLevel level, int chunkX, int chunkZ) {
		if (SUPPRESS_CHUNK_LOAD.get() > 0) {
			return false;
		}
		var server = level.getServer();
		String dimId = level.dimension().identifier().toString();
		long readyTick = (long) server.getTickCount() + 1L;
		return enqueueChunkRequest(dimId, chunkX, chunkZ, readyTick);
	}

	private static boolean enqueueChunkRequest(String dimId, int chunkX, int chunkZ, long readyTick) {
		ChunkRequestKey key = new ChunkRequestKey(dimId, chunkX, chunkZ);
		if (!PENDING_CHUNKS.add(key)) {
			return false;
		}
		DEFERRED_REQUESTS.add(new DeferredRequest(dimId, chunkX, chunkZ, readyTick));
		return true;
	}

	/** Drains deferred chunk-load requests and advances pending async teleport arrivals within tick budgets. */
	public static void onServerTickStart(MinecraftServer server) {
		if (DEFERRED_REQUESTS.isEmpty() && PENDING_TELEPORTS.isEmpty()) {
			return;
		}
		long startNs = System.nanoTime();
		var config = ConfigManager.get().world;
		long deadlineNs = startNs + java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(
				Math.max(1, config.naturalPlanTimeBudgetMillis));
		int maxOperations = Math.max(1, config.naturalPlanMaxOperationsPerTick);
		int inspected = 0;

		if (!DEFERRED_REQUESTS.isEmpty()) {
			int requests = DEFERRED_REQUESTS.size();
			for (int i = 0; i < requests; i++) {
				if (inspected > 0 && (inspected >= maxOperations || System.nanoTime() >= deadlineNs)) {
					break;
				}
				DeferredRequest request = DEFERRED_REQUESTS.poll();
				if (request == null) {
					break;
				}
				inspected++;
				if (request.readyTick() > server.getTickCount()) {
					DEFERRED_REQUESTS.add(request);
					continue;
				}
				if (!MageArenaWorldData.get(server).isInitialized()) {
					DEFERRED_REQUESTS.add(request);
					continue;
				}
				ServerLevel level = findLevel(server, request.dimensionId());
				if (level == null) {
					DEFERRED_REQUESTS.add(request);
					continue;
				}
				PENDING_CHUNKS.remove(new ChunkRequestKey(request.dimensionId(), request.chunkX(), request.chunkZ()));
				processChunkRequest(level, request.chunkX(), request.chunkZ());
			}
		}

		if (!PENDING_TELEPORTS.isEmpty() && inspected < maxOperations
				&& (inspected == 0 || System.nanoTime() < deadlineNs)) {
			tickPendingTeleports(server, deadlineNs, maxOperations - inspected);
		}
	}

	private static ServerLevel findLevel(MinecraftServer server, String dimensionId) {
		for (ServerLevel level : server.getAllLevels()) {
			if (dimensionId.equals(level.dimension().identifier().toString())) {
				return level;
			}
		}
		return null;
	}

	private static void processChunkRequest(ServerLevel level, int chunkX, int chunkZ) {
		MageArenaWorldData data = MageArenaWorldData.get(level.getServer());
		if (!data.isInitialized()) {
			return;
		}
		String dimId = level.dimension().identifier().toString();
		for (FlagSite site : data.flagSites()) {
			if (!dimId.equals(site.dimensionId()) || chunkX != (site.x() >> 4) || chunkZ != (site.z() >> 4)) {
				continue;
			}
			String jobName = jobNameFor(site.index());
			if (site.isPlaced() || site.clearedOnce()) {
				if (!ACTIVE_JOBS.contains(site.index())) {
					data.removePlacementJob(jobName);
				}
				continue;
			}
			if (ACTIVE_JOBS.contains(site.index()) || !PENDING_FLAGS.add(site.index())) {
				continue;
			}
			ACTIVE_JOBS.add(site.index());
			if (!resumeOrScheduleSite(level, data, site)) {
				ACTIVE_JOBS.remove(site.index());
				PENDING_FLAGS.remove(site.index());
			}
		}
	}

	/** Resumes a matching saved queue, or starts one new plan for this site. */
	private static boolean resumeOrScheduleSite(ServerLevel level, MageArenaWorldData data, FlagSite site) {
		int flagIndex = site.index();
		RegisteredStructure reg = PROVIDERS.get(flagIndex);
		if (reg == null) {
			return false;
		}
		String jobName = jobNameFor(flagIndex);
		var saved = data.findPlacementJob(jobName);
		if (site.isPlacing() && saved.isPresent() && savedMatchesSite(saved.get(), site)) {
			PlacementJobState job = saved.get();
			BlockPos savedOrigin = job.origin();
			var cleared = clearedDungeonAtSite(data, site);
			if (cleared.isPresent()) {
				data.updateFlagSite(site.withPlacement(FlagSite.STATE_PLACED, reg.structureId(),
						cleared.get().origin().getY()));
				data.removePlacementJob(jobName);
				return false;
			}
			FlagSite placing = site.withPlacement(FlagSite.STATE_PLACING, reg.structureId(), savedOrigin.getY());
			data.updateFlagSite(placing);
			if (!PlacementScheduler.hasJob(jobName) && !reg.provider().isPendingNatural(jobName)) {
				PlacementScheduler.resumeNatural(jobName, level, job,
						naturalCompletion(level, flagIndex, reg, savedOrigin));
			}
			PENDING_FLAGS.remove(flagIndex);
			return true;
		}
		if (saved.isPresent()) {
			// Only PLACING sites may adopt a queue. Never apply a stale or different-origin queue here.
			data.removePlacementJob(jobName);
		}
		return scheduleSite(level, data, site);
	}

	private static boolean savedMatchesSite(PlacementJobState job, FlagSite site) {
		return job.flagIndex() == site.index()
				&& job.dimensionId().equals(site.dimensionId())
				&& job.origin().getX() == site.x() && job.origin().getZ() == site.z()
				&& (!site.isPlacing() || job.origin().getY() == site.y());
	}

	private static Optional<DungeonState> clearedDungeonAtSite(MageArenaWorldData data, FlagSite site) {
		for (DungeonState dungeon : data.dungeons()) {
			if (dungeon.flagIndex() == site.index() && dungeon.dimensionId().equals(site.dimensionId())
					&& dungeon.cleared() && dungeon.origin().getX() == site.x()
					&& dungeon.origin().getZ() == site.z()) {
				return Optional.of(dungeon);
			}
		}
		return Optional.empty();
	}

	private static boolean scheduleSite(ServerLevel level, MageArenaWorldData data, FlagSite site) {
		int flagIndex = site.index();
		RegisteredStructure reg = PROVIDERS.get(flagIndex);
		if (reg == null) {
			return false;
		}
		// Never clobber an already-cleared dungeon instance, even if its saved Y differs.
		var cleared = clearedDungeonAtSite(data, site);
		if (cleared.isPresent()) {
			data.updateFlagSite(site.withPlacement(FlagSite.STATE_PLACED, reg.structureId(),
					cleared.get().origin().getY()));
			return false;
		}

		// Terrain access is confined to the server-tick drain, never the CHUNK_LOAD callback.
		int resolvedY = site.isPlacing() ? site.y() : resolveSafeOriginY(level, site.x(), site.z(), site.y());
		BlockPos origin = new BlockPos(site.x(), resolvedY, site.z());
		FlagSite placing = site.withPlacement(FlagSite.STATE_PLACING, reg.structureId(), resolvedY);
		data.updateFlagSite(placing);

		String jobName = jobNameFor(flagIndex);
		ACTIVE_JOBS.add(flagIndex);
		long seed = siteSeed(data.worldSeed(), flagIndex);
		int ops = reg.provider().schedule(jobName, level, origin, flagIndex, seed,
				naturalCompletion(level, flagIndex, reg, origin));
		if (ops <= 0) {
			if (PlacementScheduler.hasJob(jobName) || reg.provider().isPendingNatural(jobName)) {
				PENDING_FLAGS.remove(flagIndex);
				return true;
			}
			FlagSite latest = data.findFlagSite(flagIndex).orElse(placing);
			if (latest.isPlaced()) {
				PENDING_FLAGS.remove(flagIndex);
				return true;
			}
			ACTIVE_JOBS.remove(flagIndex);
			PENDING_FLAGS.remove(flagIndex);
			data.removePlacementJob(jobName);
			data.updateFlagSite(placing.withPlacement(FlagSite.STATE_UNPLACED, reg.structureId(), resolvedY));
			return false;
		}
		// ACTIVE_JOBS now deduplicates callbacks while the asynchronous plan/placement is in flight.
		PENDING_FLAGS.remove(flagIndex);
		MageArena.LOGGER.info("Started natural flag site #{} ({}) at ({}, {}, {})",
				flagIndex, reg.structureId(), origin.getX(), origin.getY(), origin.getZ());
		return true;
	}

	private static LongConsumer naturalCompletion(ServerLevel level, int flagIndex,
			RegisteredStructure reg, BlockPos origin) {
		return totalMs -> {
			ACTIVE_JOBS.remove(flagIndex);
			PENDING_FLAGS.remove(flagIndex);
			MageArenaWorldData latest = MageArenaWorldData.get(level.getServer());
			if (totalMs < 0L) {
				latest.findFlagSite(flagIndex).ifPresent(cur -> {
					if (isCurrentPlacingSite(cur, origin)) {
						latest.updateFlagSite(cur.withPlacement(FlagSite.STATE_UNPLACED,
								reg.structureId(), origin.getY()));
					}
				});
				MageArena.LOGGER.warn("Natural flag site #{} returned to UNPLACED after a planning failure", flagIndex);
				failPendingTeleportsForFlag(level.getServer(), flagIndex, "planning failed");
				return;
			}
			latest.findFlagSite(flagIndex).ifPresent(cur -> {
				if (isCurrentPlacingSite(cur, origin) && !cur.clearedOnce()) {
					latest.updateFlagSite(cur.withPlacement(FlagSite.STATE_PLACED, reg.structureId(), origin.getY()));
				}
			});
			MageArena.LOGGER.info("Generated flag site #{} ({}) in {} ms",
					flagIndex, reg.structureId(), totalMs);
		};
	}

	private static boolean isCurrentPlacingSite(FlagSite site, BlockPos origin) {
		return site.isPlacing() && site.x() == origin.getX() && site.y() == origin.getY()
				&& site.z() == origin.getZ();
	}

	/** Resumes durable natural jobs after restart without planning or touching unloaded chunks. */
	public static void resumePersisted(MinecraftServer server) {
		MageArenaWorldData data = MageArenaWorldData.get(server);
		for (FlagSite site : data.flagSites()) {
			int flagIndex = site.index();
			String jobName = jobNameFor(flagIndex);
			if (site.isPlaced() || site.clearedOnce()) {
				data.removePlacementJob(jobName);
				ACTIVE_JOBS.remove(flagIndex);
				PENDING_FLAGS.remove(flagIndex);
				continue;
			}
			var saved = data.findPlacementJob(jobName);
			if (!site.isPlacing()) {
				// PLACING is the durable resume marker. An UNPLACED site must not adopt a stale queue.
				if (saved.isPresent()) {
					data.removePlacementJob(jobName);
				}
				continue;
			}
			ServerLevel level = findLevel(server, site.dimensionId());
			if (level == null || PROVIDERS.get(flagIndex) == null) {
				continue;
			}
			ACTIVE_JOBS.add(flagIndex);
			PENDING_FLAGS.add(flagIndex);
			if (!resumeOrScheduleSite(level, data, site)) {
				ACTIVE_JOBS.remove(flagIndex);
				PENDING_FLAGS.remove(flagIndex);
			}
		}
	}

	/**
	 * Non-blocking command entry point for {@code /mage tp_flag <n>}.
	 * Never calls {@code level.getChunk()}, {@code buildImmediate()}, or {@code BuildBuffer.stampImmediate()},
	 * and never cancels a valid in-flight natural generation job.
	 */
	public static TeleportRequestResult requestTeleportToFlag(ServerPlayer player, ServerLevel targetLevel,
			int flagIndex) {
		if (player == null || targetLevel == null) {
			return new TeleportRequestResult(TeleportRequestStatus.INVALID_STATE, BlockPos.ZERO, flagIndex, false);
		}
		var server = targetLevel.getServer();
		MageArenaWorldData data = MageArenaWorldData.get(server);
		Optional<FlagSite> optSite = data.findFlagSite(flagIndex);
		RegisteredStructure reg = PROVIDERS.get(flagIndex);
		if (optSite.isEmpty() || reg == null) {
			return new TeleportRequestResult(TeleportRequestStatus.INVALID_STATE, BlockPos.ZERO, flagIndex, false);
		}
		FlagSite site = optSite.get();
		UUID playerId = player.getUUID();
		String dimId = targetLevel.dimension().identifier().toString();
		String jobName = jobNameFor(flagIndex);

		// Deduplicate repeated /mage tp_flag requests for the same flag while already pending.
		PendingTeleport existing = PENDING_TELEPORTS.get(playerId);
		if (existing != null) {
			if (existing.flagIndex == flagIndex && existing.dimensionId.equals(dimId)) {
				return new TeleportRequestResult(
						existing.notifyAsExisting ? TeleportRequestStatus.TELEPORTED_EXISTING : TeleportRequestStatus.ALREADY_IN_PROGRESS,
						existing.landing, flagIndex, true);
			}
			// Player switched to a different flag; release the old teleport ticket without killing generation.
			PENDING_TELEPORTS.remove(playerId, existing);
			releaseTeleportTicket(existing);
		}

		var cleared = clearedDungeonAtSite(data, site);
		if (site.clearedOnce() || cleared.isPresent() || site.isPlaced()) {
			BlockPos origin = cleared.isPresent() ? cleared.get().origin()
					: new BlockPos(site.x(), site.y(), site.z());
			if ((site.clearedOnce() || cleared.isPresent()) && !site.isPlaced()) {
				data.updateFlagSite(site.withPlacement(FlagSite.STATE_PLACED, reg.structureId(), origin.getY()));
			}
			BlockPos landing = reg.provider().entranceLanding(origin);
			if (targetLevel.isLoaded(landing)) {
				prepareSafeLandingPad(targetLevel, landing);
				teleportPlayerSafely(player, targetLevel, landing);
				return new TeleportRequestResult(TeleportRequestStatus.TELEPORTED_EXISTING, landing, flagIndex, false);
			}
			ChunkPos originChunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
			PendingTeleport pending = new PendingTeleport(playerId, flagIndex, dimId, targetLevel,
					originChunk, origin, landing, server.getTickCount(), TELEPORT_TIMEOUT_TICKS, true);
			pending.scheduleAttempted = true;
			PENDING_TELEPORTS.put(playerId, pending);
			acquireTeleportTicket(pending);
			return new TeleportRequestResult(TeleportRequestStatus.TELEPORTED_EXISTING, landing, flagIndex, true);
		}

		boolean alreadyRunning = ACTIVE_JOBS.contains(flagIndex)
				|| PlacementScheduler.hasJob(jobName)
				|| reg.provider().isPendingNatural(jobName);
		BlockPos approxOrigin = new BlockPos(site.x(), site.y(), site.z());
		BlockPos landing = reg.provider().entranceLanding(approxOrigin);

		if (targetLevel.isLoaded(approxOrigin)) {
			// Safe to inspect loaded surface height and start (or resume) the non-blocking async pipeline.
			if (!alreadyRunning) {
				ACTIVE_JOBS.add(flagIndex);
				if (!resumeOrScheduleSite(targetLevel, data, site)) {
					ACTIVE_JOBS.remove(flagIndex);
					PENDING_FLAGS.remove(flagIndex);
				}
			}
			FlagSite latest = data.findFlagSite(flagIndex).orElse(site);
			BlockPos resolvedOrigin = new BlockPos(latest.x(), latest.y(), latest.z());
			landing = reg.provider().entranceLanding(resolvedOrigin);
			TeleportRequestStatus status = alreadyRunning
					? TeleportRequestStatus.ALREADY_IN_PROGRESS
					: TeleportRequestStatus.STARTED_GENERATION;
			if (targetLevel.isLoaded(landing)) {
				prepareSafeLandingPad(targetLevel, landing);
				teleportPlayerSafely(player, targetLevel, landing);
				return new TeleportRequestResult(status, landing, flagIndex, false);
			}
			ChunkPos originChunk = new ChunkPos(resolvedOrigin.getX() >> 4, resolvedOrigin.getZ() >> 4);
			PendingTeleport pending = new PendingTeleport(playerId, flagIndex, dimId, targetLevel,
					originChunk, resolvedOrigin, landing, server.getTickCount(), TELEPORT_TIMEOUT_TICKS, false);
			pending.scheduleAttempted = true;
			PENDING_TELEPORTS.put(playerId, pending);
			acquireTeleportTicket(pending);
			return new TeleportRequestResult(status, landing, flagIndex, true);
		}

		// Target origin chunk is unloaded: request only a small async arrival ticket (never full 130x130 footprint).
		ChunkPos originChunk = new ChunkPos(approxOrigin.getX() >> 4, approxOrigin.getZ() >> 4);
		PendingTeleport pending = new PendingTeleport(playerId, flagIndex, dimId, targetLevel,
				originChunk, approxOrigin, landing, server.getTickCount(), TELEPORT_TIMEOUT_TICKS, false);
		pending.scheduleAttempted = alreadyRunning;
		PENDING_TELEPORTS.put(playerId, pending);
		acquireTeleportTicket(pending);
		return new TeleportRequestResult(
				alreadyRunning ? TeleportRequestStatus.ALREADY_IN_PROGRESS : TeleportRequestStatus.STARTED_GENERATION,
				landing, flagIndex, true);
	}

	private static void tickPendingTeleports(MinecraftServer server, long deadlineNs, int maxOperations) {
		int processed = 0;
		MageArenaWorldData data = MageArenaWorldData.get(server);
		Iterator<Map.Entry<UUID, PendingTeleport>> it = PENDING_TELEPORTS.entrySet().iterator();
		while (it.hasNext() && processed < maxOperations) {
			if (processed > 0 && System.nanoTime() >= deadlineNs) {
				break;
			}
			PendingTeleport req = it.next().getValue();
			if (req.targetLevel.getServer() != server) {
				continue;
			}
			processed++;
			ServerPlayer player = server.getPlayerList().getPlayer(req.playerId);
			if (player == null || !player.isAlive() || player.isRemoved()) {
				it.remove();
				releaseTeleportTicket(req);
				continue;
			}
			if (server.getTickCount() - req.requestedTick > req.timeoutTicks) {
				it.remove();
				releaseTeleportTicket(req);
				player.sendSystemMessage(Component.translatable("mage_arena.command.tp_flag.timeout",
						req.flagIndex, req.flagIndex));
				continue;
			}
			RegisteredStructure reg = PROVIDERS.get(req.flagIndex);
			FlagSite site = data.findFlagSite(req.flagIndex).orElse(null);
			if (reg == null || site == null) {
				it.remove();
				releaseTeleportTicket(req);
				player.sendSystemMessage(Component.translatable("mage_arena.command.tp_flag.failed",
						req.flagIndex, "missing site or provider"));
				continue;
			}
			if (!req.scheduleAttempted && req.targetLevel.isLoaded(req.approxOrigin)) {
				req.scheduleAttempted = true;
				var cleared = clearedDungeonAtSite(data, site);
				if (site.clearedOnce() || cleared.isPresent() || site.isPlaced()) {
					BlockPos origin = cleared.isPresent() ? cleared.get().origin()
							: new BlockPos(site.x(), site.y(), site.z());
					req.approxOrigin = origin;
					req.landing = reg.provider().entranceLanding(origin);
				} else {
					String jobName = jobNameFor(req.flagIndex);
					boolean alreadyRunning = ACTIVE_JOBS.contains(req.flagIndex)
							|| PlacementScheduler.hasJob(jobName)
							|| reg.provider().isPendingNatural(jobName);
					if (!alreadyRunning) {
						ACTIVE_JOBS.add(req.flagIndex);
						if (!resumeOrScheduleSite(req.targetLevel, data, site)) {
							ACTIVE_JOBS.remove(req.flagIndex);
							PENDING_FLAGS.remove(req.flagIndex);
						}
					}
					FlagSite latest = data.findFlagSite(req.flagIndex).orElse(site);
					req.approxOrigin = new BlockPos(latest.x(), latest.y(), latest.z());
					req.landing = reg.provider().entranceLanding(req.approxOrigin);
				}
			}
			if (req.scheduleAttempted && req.targetLevel.isLoaded(req.landing)) {
				prepareSafeLandingPad(req.targetLevel, req.landing);
				teleportPlayerSafely(player, req.targetLevel, req.landing);
				it.remove();
				releaseTeleportTicket(req);
				Component flagName = Component.translatable(FlagDefinition.byIndex(req.flagIndex).nameKey());
				String msgKey = req.notifyAsExisting
						? "mage_arena.command.tp_flag.done"
						: "mage_arena.command.tp_flag.arrived_generating";
				player.sendSystemMessage(Component.translatable(msgKey,
						req.flagIndex, flagName, req.dimensionId,
						req.landing.getX(), req.landing.getY(), req.landing.getZ()));
			}
		}
	}

	private static void failPendingTeleportsForFlag(MinecraftServer server, int flagIndex, String reason) {
		Iterator<Map.Entry<UUID, PendingTeleport>> it = PENDING_TELEPORTS.entrySet().iterator();
		while (it.hasNext()) {
			PendingTeleport req = it.next().getValue();
			if (req.flagIndex != flagIndex || req.targetLevel.getServer() != server) {
				continue;
			}
			it.remove();
			releaseTeleportTicket(req);
			ServerPlayer player = server.getPlayerList().getPlayer(req.playerId);
			if (player != null) {
				player.sendSystemMessage(Component.translatable("mage_arena.command.tp_flag.failed",
						flagIndex, reason));
			}
		}
	}

	private static void acquireTeleportTicket(PendingTeleport req) {
		if (req.ticketAcquired) {
			return;
		}
		TicketKey key = new TicketKey(req.dimensionId, req.originChunk);
		synchronized (TELEPORT_TICKET_REFS) {
			int refs = TELEPORT_TICKET_REFS.getOrDefault(key, 0);
			TELEPORT_TICKET_REFS.put(key, refs + 1);
			if (refs == 0) {
				req.targetLevel.getChunkSource().addTicketWithRadius(
						TicketType.PORTAL, req.originChunk, TELEPORT_TICKET_RADIUS);
			}
		}
		req.ticketAcquired = true;
	}

	private static void releaseTeleportTicket(PendingTeleport req) {
		if (!req.ticketAcquired) {
			return;
		}
		req.ticketAcquired = false;
		TicketKey key = new TicketKey(req.dimensionId, req.originChunk);
		boolean shouldRemove = false;
		synchronized (TELEPORT_TICKET_REFS) {
			int refs = TELEPORT_TICKET_REFS.getOrDefault(key, 0);
			if (refs <= 1) {
				TELEPORT_TICKET_REFS.remove(key);
				shouldRemove = refs > 0;
			} else {
				TELEPORT_TICKET_REFS.put(key, refs - 1);
			}
		}
		if (shouldRemove) {
			req.targetLevel.getChunkSource().removeTicketWithRadius(
					TicketType.PORTAL, req.originChunk, TELEPORT_TICKET_RADIUS);
		}
	}

	private static void releaseAllTeleportTickets() {
		for (PendingTeleport req : PENDING_TELEPORTS.values()) {
			releaseTeleportTicket(req);
		}
		synchronized (TELEPORT_TICKET_REFS) {
			TELEPORT_TICKET_REFS.clear();
		}
	}

	private static void prepareSafeLandingPad(ServerLevel level, BlockPos landing) {
		if (!level.isLoaded(landing)) {
			return;
		}
		if (level.getBlockState(landing.below()).canBeReplaced()) {
			level.setBlock(landing.below(), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		level.setBlock(landing, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
		level.setBlock(landing.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
	}

	private static void teleportPlayerSafely(ServerPlayer player, ServerLevel targetLevel, BlockPos landing) {
		player.resetFallDistance();
		player.teleportTo(targetLevel,
				landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5,
				Set.<Relative>of(), 0.0F, 0.0F, true);
	}

	/**
	 * Legacy synchronous helper retained only for existing already-loaded small S05 GameTests.
	 * Commands MUST use {@link #requestTeleportToFlag(ServerPlayer, ServerLevel, int)} instead.
	 */
	@Deprecated
	public static BlockPos ensureGeneratedForTeleport(ServerLevel level, int flagIndex) {
		MageArenaWorldData data = MageArenaWorldData.get(level.getServer());
		FlagSite site = data.findFlagSite(flagIndex).orElseThrow(() ->
				new IllegalStateException("Missing flag site #" + flagIndex));
		RegisteredStructure reg = PROVIDERS.get(flagIndex);
		if (reg == null) {
			throw new IllegalStateException("No structure provider for flag #" + flagIndex);
		}

		// Load only the dungeon footprint chunk rectangle while suppressing recursive CHUNK_LOAD callbacks.
		BlockPos approxMin = reg.provider().footprintMin(new BlockPos(site.x(), site.y(), site.z()));
		BlockPos approxMax = reg.provider().footprintMax(new BlockPos(site.x(), site.y(), site.z()));
		int minCx = approxMin.getX() >> 4;
		int maxCx = approxMax.getX() >> 4;
		int minCz = approxMin.getZ() >> 4;
		int maxCz = approxMax.getZ() >> 4;
		SUPPRESS_CHUNK_LOAD.incrementAndGet();
		try {
			for (int cx = minCx; cx <= maxCx; cx++) {
				for (int cz = minCz; cz <= maxCz; cz++) {
					level.getChunk(cx, cz);
				}
			}

			site = data.findFlagSite(flagIndex).orElse(site);
			var cleared = clearedDungeonAtSite(data, site);
			BlockPos origin;
			if (site.clearedOnce() || cleared.isPresent()) {
				origin = cleared.isPresent() ? cleared.get().origin()
						: new BlockPos(site.x(), site.y(), site.z());
				if (!site.isPlaced()) {
					data.updateFlagSite(site.withPlacement(FlagSite.STATE_PLACED, reg.structureId(), origin.getY()));
				}
			} else {
				int resolvedY = site.isPlaced() || site.isPlacing()
						? site.y()
						: resolveSafeOriginY(level, site.x(), site.z(), site.y());
				origin = new BlockPos(site.x(), resolvedY, site.z());

				if (!site.isPlaced()) {
					String jobName = jobNameFor(flagIndex);
					reg.provider().cancelNatural(jobName);
					PlacementScheduler.cancelJob(jobName);
					PENDING_FLAGS.remove(flagIndex);
					ACTIVE_JOBS.remove(flagIndex);
					data.updateFlagSite(site.withPlacement(FlagSite.STATE_PLACING, reg.structureId(), resolvedY));
					long seed = siteSeed(data.worldSeed(), flagIndex);
					long elapsedMs = reg.provider().buildImmediate(level, origin, flagIndex, seed);
					data.updateFlagSite(site.withPlacement(FlagSite.STATE_PLACED, reg.structureId(), resolvedY));
					MageArena.LOGGER.info("Generated flag site #{} ({}) for teleport at ({}, {}, {}) in {} ms",
							flagIndex, reg.structureId(), origin.getX(), origin.getY(), origin.getZ(), elapsedMs);
				}
			}

			BlockPos landing = reg.provider().entranceLanding(origin);
			if (level.isLoaded(landing)) {
				if (level.getBlockState(landing.below()).canBeReplaced()) {
					level.setBlock(landing.below(), net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState(),
							net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
				}
				level.setBlock(landing, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
						net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
				level.setBlock(landing.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
						net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
			}
			return landing;
		} finally {
			SUPPRESS_CHUNK_LOAD.decrementAndGet();
		}
	}

	/**
	 * Resolves a sane, non-buried, non-lava origin Y from already-loaded terrain.
	 * Overworld uses {@code MOTION_BLOCKING_NO_LEAVES}; Nether searches between y=34..96 for solid ground + headroom.
	 */
	public static int resolveSafeOriginY(ServerLevel level, int x, int z, int fallbackY) {
		// Both heightmap and block-state probes are loaded-only; never request a FULL chunk here.
		if (!level.isLoaded(new BlockPos(x, fallbackY, z))) {
			return fallbackY;
		}
		boolean isNether = FlagDefinition.NETHER_ID.equals(level.dimension().identifier().toString());
		if (!isNether) {
			int minAllowed = level.getMinY() + 16;
			int maxAllowed = level.getMaxY() - 24;
			int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			if (surface <= level.getMinY()) {
				return Math.max(minAllowed, Math.min(maxAllowed, fallbackY));
			}
			// Floor sits flush with ground surface (-1).
			return Math.max(minAllowed, Math.min(maxAllowed, surface - 1));
		}

		// Nether: avoid lava sea (<=31) and bedrock roof (>=120); prefer solid floor with 6 blocks of air/replaceable headroom.
		int preferred = Math.max(36, Math.min(88, fallbackY));
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int dy = 0; dy <= 32; dy++) {
			for (int sign : new int[]{0, 1, -1}) {
				if (dy == 0 && sign != 0) {
					continue;
				}
				int y = preferred + dy * sign;
				if (y < 34 || y > 96) {
					continue;
				}
				cursor.set(x, y, z);
				if (level.getBlockState(cursor).canBeReplaced()) {
					continue;
				}
				boolean headroom = true;
				for (int h = 1; h <= 5; h++) {
					cursor.set(x, y + h, z);
					if (!level.getBlockState(cursor).canBeReplaced()) {
						headroom = false;
						break;
					}
				}
				if (headroom) {
					return y;
				}
			}
		}
		// Fallback ledge height (foundation pillars will support downward automatically).
		return 64;
	}
}
