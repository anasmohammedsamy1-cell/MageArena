package com.magearena.world;

import com.magearena.MageArena;
import com.magearena.world.build.BlockOp;
import com.magearena.world.build.PlacementJobState;
import com.magearena.world.dungeon.DungeonState;
import com.magearena.world.flag.FlagSite;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Single overworld {@link SavedData} storing Mage Arena's deterministic flag chain,
 * all active/cleared dungeon instances, and per-player vault-like chest claims.
 * Mirrors the verified {@code TempBlocks} / {@code TempBlockData} pattern in MC 26.4.1.
 */
public final class MageArenaWorldData extends SavedData {
	public static final Codec<MageArenaWorldData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("initialized", false).forGetter(d -> d.initialized),
			Codec.LONG.optionalFieldOf("world_seed", 0L).forGetter(d -> d.worldSeed),
			FlagSite.CODEC.listOf().optionalFieldOf("flag_sites", List.of()).forGetter(d -> List.copyOf(d.flagSites)),
			DungeonState.CODEC.listOf().optionalFieldOf("dungeons", List.of()).forGetter(d -> List.copyOf(d.dungeons)),
			PlacementJobState.CODEC.listOf().optionalFieldOf("placement_jobs", List.of())
					.forGetter(d -> List.copyOf(d.placementJobs)),
			Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf())
					.optionalFieldOf("claimed_chests", Map.of())
					.forGetter(MageArenaWorldData::exportClaims)
	).apply(i, MageArenaWorldData::new));

	// Must be declared AFTER CODEC so Java static initialization does not capture a null codec.
	private static final SavedDataType<MageArenaWorldData> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "world_data"),
			MageArenaWorldData::new,
			CODEC,
			DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private boolean initialized;
	private long worldSeed;
	private final List<FlagSite> flagSites;
	private final List<DungeonState> dungeons;
	private final List<PlacementJobState> placementJobs;
	private final Map<String, Set<String>> claimedChests;

	public MageArenaWorldData() {
		this(false, 0L, List.of(), List.of(), List.of(), Map.of());
	}

	private MageArenaWorldData(boolean initialized, long worldSeed, List<FlagSite> flagSites,
			List<DungeonState> dungeons, Map<String, List<String>> claimedChests) {
		this(initialized, worldSeed, flagSites, dungeons, List.of(), claimedChests);
	}

	private MageArenaWorldData(boolean initialized, long worldSeed, List<FlagSite> flagSites,
			List<DungeonState> dungeons, List<PlacementJobState> placementJobs,
			Map<String, List<String>> claimedChests) {
		this.initialized = initialized;
		this.worldSeed = worldSeed;
		this.flagSites = new ArrayList<>(flagSites);
		this.dungeons = new ArrayList<>(dungeons);
		this.placementJobs = new ArrayList<>(placementJobs);
		this.claimedChests = new HashMap<>();
		for (var e : claimedChests.entrySet()) {
			this.claimedChests.put(e.getKey(), new HashSet<>(e.getValue()));
		}
	}

	private Map<String, List<String>> exportClaims() {
		Map<String, List<String>> out = new HashMap<>();
		for (var e : claimedChests.entrySet()) {
			out.put(e.getKey(), List.copyOf(e.getValue()));
		}
		return out;
	}

	public static SavedDataType<MageArenaWorldData> type() {
		return TYPE;
	}

	public static MageArenaWorldData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	public boolean isInitialized() {
		return initialized;
	}

	public long worldSeed() {
		return worldSeed;
	}

	public List<FlagSite> flagSites() {
		return List.copyOf(flagSites);
	}

	public void setFlagChain(long seed, List<FlagSite> sites) {
		this.initialized = true;
		this.worldSeed = seed;
		this.flagSites.clear();
		this.flagSites.addAll(sites);
		setDirty();
	}

	public Optional<FlagSite> findFlagSite(int flagIndex) {
		for (FlagSite s : flagSites) {
			if (s.index() == flagIndex) {
				return Optional.of(s);
			}
		}
		return Optional.empty();
	}

	public void updateFlagSite(FlagSite updated) {
		for (int i = 0; i < flagSites.size(); i++) {
			if (flagSites.get(i).index() == updated.index()) {
				flagSites.set(i, updated);
				setDirty();
				return;
			}
		}
		flagSites.add(updated);
		setDirty();
	}

	public List<DungeonState> dungeons() {
		return List.copyOf(dungeons);
	}

	/** Durable placement queues are keyed by their stable scheduler job name. */
	public List<PlacementJobState> placementJobs() {
		return List.copyOf(placementJobs);
	}

	public Optional<PlacementJobState> findPlacementJob(String jobName) {
		for (PlacementJobState job : placementJobs) {
			if (job.jobName().equals(jobName)) {
				return Optional.of(job);
			}
		}
		return Optional.empty();
	}

	public void putPlacementJob(PlacementJobState job) {
		for (int i = 0; i < placementJobs.size(); i++) {
			if (placementJobs.get(i).jobName().equals(job.jobName())) {
				placementJobs.set(i, job);
				setDirty();
				return;
			}
		}
		placementJobs.add(job);
		setDirty();
	}

	/** Updates progress without resurrecting a queue cancelled by an immediate teleport build. */
	public boolean updatePlacementJob(String jobName, List<BlockOp> remainingOps) {
		for (int i = 0; i < placementJobs.size(); i++) {
			PlacementJobState job = placementJobs.get(i);
			if (job.jobName().equals(jobName)) {
				placementJobs.set(i, job.withRemainingOps(remainingOps));
				setDirty();
				return true;
			}
		}
		return false;
	}

	public boolean removePlacementJob(String jobName) {
		boolean removed = placementJobs.removeIf(job -> job.jobName().equals(jobName));
		if (removed) {
			setDirty();
		}
		return removed;
	}

	public Optional<DungeonState> findDungeonByFlag(int flagIndex) {
		for (DungeonState d : dungeons) {
			if (d.flagIndex() == flagIndex) {
				return Optional.of(d);
			}
		}
		return Optional.empty();
	}

	public Optional<DungeonState> findDungeonByChestPos(String dimId, net.minecraft.core.BlockPos pos) {
		for (DungeonState d : dungeons) {
			if (d.dimensionId().equals(dimId) && d.positions().chestPos().equals(pos)) {
				return Optional.of(d);
			}
		}
		return Optional.empty();
	}

	public Optional<DungeonState> findDungeonByAltarPos(String dimId, net.minecraft.core.BlockPos pos) {
		for (DungeonState d : dungeons) {
			if (d.dimensionId().equals(dimId) && d.positions().altarPos().equals(pos)) {
				return Optional.of(d);
			}
		}
		return Optional.empty();
	}

	public Optional<DungeonState> findDungeonByMirrorPos(String dimId, net.minecraft.core.BlockPos pos) {
		for (DungeonState d : dungeons) {
			if (d.dimensionId().equals(dimId) && d.positions().mirrorPos().equals(pos)) {
				return Optional.of(d);
			}
		}
		return Optional.empty();
	}

	public void putDungeon(DungeonState state) {
		for (int i = 0; i < dungeons.size(); i++) {
			if (dungeons.get(i).flagIndex() == state.flagIndex()
					&& dungeons.get(i).origin().equals(state.origin())) {
				dungeons.set(i, state);
				setDirty();
				return;
			}
		}
		dungeons.add(state);
		setDirty();
	}

	public boolean removeDungeon(int flagIndex, net.minecraft.core.BlockPos origin) {
		boolean removed = dungeons.removeIf(d -> d.flagIndex() == flagIndex && d.origin().equals(origin));
		if (removed) {
			setDirty();
		}
		return removed;
	}

	public Optional<DungeonState> findDungeonByFlagAndOrigin(int flagIndex, net.minecraft.core.BlockPos origin) {
		for (DungeonState d : dungeons) {
			if (d.flagIndex() == flagIndex && d.origin().equals(origin)) {
				return Optional.of(d);
			}
		}
		return Optional.empty();
	}

	/** Registers a natural flag-site dungeon without overwriting an already-cleared instance at the same origin. */
	public void putNaturalDungeon(DungeonState state) {
		for (int i = 0; i < dungeons.size(); i++) {
			DungeonState existing = dungeons.get(i);
			if (existing.flagIndex() == state.flagIndex() && existing.origin().equals(state.origin())) {
				if (existing.cleared()) {
					return;
				}
				dungeons.set(i, state);
				setDirty();
				return;
			}
		}
		dungeons.add(state);
		setDirty();
	}

	/** Registers a natural dungeon without replacing any existing instance, including partial progress. */
	public void putNaturalDungeonIfAbsent(DungeonState state) {
		for (DungeonState existing : dungeons) {
			if (existing.flagIndex() == state.flagIndex() && existing.origin().equals(state.origin())) {
				return;
			}
		}
		dungeons.add(state);
		setDirty();
	}

	/** Replaces any existing dungeon with the same flag index (used by dev {@code /mage place test_dungeon}). */
	public void replaceDungeonForFlag(DungeonState state) {
		dungeons.removeIf(d -> d.flagIndex() == state.flagIndex());
		dungeons.add(state);
		claimedChests.remove(state.chestId());
		setDirty();
	}

	/** Vault-like per-player chest claim check. */
	public boolean hasClaimedChest(String chestId, UUID playerUuid) {
		Set<String> claimed = claimedChests.get(chestId);
		return claimed != null && claimed.contains(playerUuid.toString());
	}

	/** Attempts to claim a chest for {@code playerUuid}. Returns true only on the first claim. */
	public boolean tryClaimChest(String chestId, UUID playerUuid) {
		Set<String> claimed = claimedChests.computeIfAbsent(chestId, k -> new HashSet<>());
		boolean added = claimed.add(playerUuid.toString());
		if (added) {
			setDirty();
		}
		return added;
	}

	public int claimedCount(String chestId) {
		Set<String> claimed = claimedChests.get(chestId);
		return claimed == null ? 0 : claimed.size();
	}
}
