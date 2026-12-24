package com.magearena.world.dungeon;

import com.magearena.MageArena;
import com.magearena.world.MageArenaWorldData;
import com.magearena.world.build.PlacementScheduler;
import com.magearena.world.flag.FlagDefinition;
import com.magearena.world.flag.FlagSite;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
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
	}

	private record RegisteredStructure(String structureId, StructureProvider provider) {
	}

	private static final Map<Integer, RegisteredStructure> PROVIDERS = new HashMap<>();
	private static final Set<Integer> ACTIVE_JOBS = ConcurrentHashMap.newKeySet();
	private static final ThreadLocal<Boolean> SUPPRESS_CHUNK_LOAD = ThreadLocal.withInitial(() -> Boolean.FALSE);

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

	/** Clears transient in-flight job tracking on server stop so restarts can resume interrupted PLACING sites. */
	public static void clearTransient() {
		ACTIVE_JOBS.clear();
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

	/**
	 * Called from {@code ServerChunkEvents.CHUNK_LOAD}. Fast O(5) check over persisted {@link FlagSite}s
	 * with zero world scanning and zero chunk force-loading.
	 */
	public static boolean onChunkLoad(ServerLevel level, int chunkX, int chunkZ) {
		if (Boolean.TRUE.equals(SUPPRESS_CHUNK_LOAD.get())) {
			return false;
		}
		var server = level.getServer();
		MageArenaWorldData data = MageArenaWorldData.get(server);
		if (!data.isInitialized()) {
			return false;
		}
		String dimId = level.dimension().identifier().toString();
		boolean queuedAny = false;
		for (FlagSite site : data.flagSites()) {
			if (!dimId.equals(site.dimensionId())) {
				continue;
			}
			if (site.isPlaced() || site.clearedOnce()) {
				continue;
			}
			int originChunkX = site.x() >> 4;
			int originChunkZ = site.z() >> 4;
			// Only trigger on the exact origin chunk so heightmap probing never force-loads an adjacent chunk mid-CHUNK_LOAD.
			if (chunkX != originChunkX || chunkZ != originChunkZ) {
				continue;
			}
			if (ACTIVE_JOBS.contains(site.index())) {
				continue;
			}
			int flagIndex = site.index();
			ACTIVE_JOBS.add(flagIndex);
			queuedAny = true;
			// Defer terrain probe & scheduling to the server tick loop (never mutate world/storage inside CHUNK_LOAD).
			server.execute(() -> {
				try {
					MageArenaWorldData latest = MageArenaWorldData.get(server);
					FlagSite cur = latest.findFlagSite(flagIndex).orElse(null);
					if (cur == null || cur.isPlaced() || cur.clearedOnce()) {
						ACTIVE_JOBS.remove(flagIndex);
						return;
					}
					if (!scheduleSite(level, latest, cur)) {
						ACTIVE_JOBS.remove(flagIndex);
					}
				} catch (RuntimeException ex) {
					ACTIVE_JOBS.remove(flagIndex);
					MageArena.LOGGER.error("Failed deferred generation for flag site #{}", flagIndex, ex);
				}
			});
		}
		return queuedAny;
	}

	private static boolean scheduleSite(ServerLevel level, MageArenaWorldData data, FlagSite site) {
		int flagIndex = site.index();
		RegisteredStructure reg = PROVIDERS.get(flagIndex);
		if (reg == null) {
			return false;
		}
		// Never clobber an already-cleared dungeon instance.
		BlockPos candidateOrigin = new BlockPos(site.x(), site.y(), site.z());
		if (data.findDungeonByFlagAndOrigin(flagIndex, candidateOrigin).map(DungeonState::cleared).orElse(false)) {
			data.updateFlagSite(site.withPlacement(FlagSite.STATE_PLACED, reg.structureId(), site.y()));
			return false;
		}

		// Resolve safe terrain Y on first UNPLACED trigger; reuse saved Y when resuming after a crash (PLACING).
		int resolvedY = site.isPlacing() ? site.y() : resolveSafeOriginY(level, site.x(), site.z(), site.y());
		BlockPos origin = new BlockPos(site.x(), resolvedY, site.z());
		FlagSite placing = site.withPlacement(FlagSite.STATE_PLACING, reg.structureId(), resolvedY);
		data.updateFlagSite(placing);

		String jobName = jobNameFor(flagIndex);
		ACTIVE_JOBS.add(flagIndex);
		long seed = siteSeed(data.worldSeed(), flagIndex);
		int ops = reg.provider().schedule(jobName, level, origin, flagIndex, seed, totalMs -> {
			ACTIVE_JOBS.remove(flagIndex);
			MageArenaWorldData latest = MageArenaWorldData.get(level.getServer());
			latest.findFlagSite(flagIndex).ifPresent(cur ->
					latest.updateFlagSite(cur.withPlacement(FlagSite.STATE_PLACED, reg.structureId(), resolvedY)));
			MageArena.LOGGER.info("Generated flag site #{} ({}) in {} at ({}, {}, {}) in {} ms",
					flagIndex, reg.structureId(), level.dimension().identifier(),
					origin.getX(), origin.getY(), origin.getZ(), totalMs);
		});
		if (ops <= 0) {
			ACTIVE_JOBS.remove(flagIndex);
			return false;
		}
		MageArena.LOGGER.info("Scheduled flag site #{} ({}) at ({}, {}, {}) — {} ops",
				flagIndex, reg.structureId(), origin.getX(), origin.getY(), origin.getZ(), ops);
		return true;
	}

	/**
	 * Used by dev-only OP {@code /mage tp_flag <n>}: loads the small footprint chunk rectangle,
	 * guarantees the site's dungeon is completely built before arrival, and returns a safe landing spot.
	 */
	public static BlockPos ensureGeneratedForTeleport(ServerLevel level, int flagIndex) {
		MageArenaWorldData data = MageArenaWorldData.get(level.getServer());
		FlagSite site = data.findFlagSite(flagIndex).orElseThrow(() ->
				new IllegalStateException("Missing flag site #" + flagIndex));
		RegisteredStructure reg = PROVIDERS.get(flagIndex);
		if (reg == null) {
			throw new IllegalStateException("No structure provider for flag #" + flagIndex);
		}

		// Load only the compact dungeon footprint (~2x4 chunks) while suppressing recursive CHUNK_LOAD callbacks.
		BlockPos approxMin = TestDungeonBuilder.footprintMin(new BlockPos(site.x(), site.y(), site.z()));
		BlockPos approxMax = TestDungeonBuilder.footprintMax(new BlockPos(site.x(), site.y(), site.z()));
		int minCx = approxMin.getX() >> 4;
		int maxCx = approxMax.getX() >> 4;
		int minCz = approxMin.getZ() >> 4;
		int maxCz = approxMax.getZ() >> 4;
		SUPPRESS_CHUNK_LOAD.set(Boolean.TRUE);
		try {
			for (int cx = minCx; cx <= maxCx; cx++) {
				for (int cz = minCz; cz <= maxCz; cz++) {
					level.getChunk(cx, cz);
				}
			}

			site = data.findFlagSite(flagIndex).orElse(site);
			int resolvedY = site.isPlaced() || site.isPlacing()
					? site.y()
					: resolveSafeOriginY(level, site.x(), site.z(), site.y());
			BlockPos origin = new BlockPos(site.x(), resolvedY, site.z());

			if (!site.isPlaced()) {
				String jobName = jobNameFor(flagIndex);
				PlacementScheduler.cancelJob(jobName);
				ACTIVE_JOBS.remove(flagIndex);
				data.updateFlagSite(site.withPlacement(FlagSite.STATE_PLACING, reg.structureId(), resolvedY));
				long seed = siteSeed(data.worldSeed(), flagIndex);
				long elapsedMs = reg.provider().buildImmediate(level, origin, flagIndex, seed);
				data.updateFlagSite(site.withPlacement(FlagSite.STATE_PLACED, reg.structureId(), resolvedY));
				MageArena.LOGGER.info("Generated flag site #{} ({}) for teleport at ({}, {}, {}) in {} ms",
						flagIndex, reg.structureId(), origin.getX(), origin.getY(), origin.getZ(), elapsedMs);
			}

			BlockPos landing = TestDungeonBuilder.entranceLanding(origin);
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
			SUPPRESS_CHUNK_LOAD.set(Boolean.FALSE);
		}
	}

	/**
	 * Resolves a sane, non-buried, non-lava origin Y from already-loaded terrain.
	 * Overworld uses {@code MOTION_BLOCKING_NO_LEAVES}; Nether searches between y=34..96 for solid ground + headroom.
	 */
	public static int resolveSafeOriginY(ServerLevel level, int x, int z, int fallbackY) {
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
