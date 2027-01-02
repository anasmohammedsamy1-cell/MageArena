package com.magearena.world.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * Persistent state for one dungeon instance (chambers, seals, waves, boss, flag rise, chest unlock, reset timer).
 * Stored inside {@code MageArenaWorldData} so it works across chunk unloads, world reloads, and multiplayer restarts.
 */
public record DungeonState(
		int flagIndex,
		String dimensionId,
		BlockPos origin,
		int detectRadius,
		boolean active,
		boolean cleared,
		boolean gateOpen,
		boolean bossSpawned,
		boolean bossDefeated,
		boolean chestUnlocked,
		int flagRiseProgress,
		long lastPlayerSeenGameTime,
		String activeBossUuid,
		List<ChamberState> chambers,
		LayoutPositions positions,
		String structureId,
		boolean unlockPending,
		List<BlockPos> nestSpawners) {

	/** Legacy 15-argument constructor retained for S05 TestDungeonBuilder and existing tests. */
	public DungeonState(
			int flagIndex,
			String dimensionId,
			BlockPos origin,
			int detectRadius,
			boolean active,
			boolean cleared,
			boolean gateOpen,
			boolean bossSpawned,
			boolean bossDefeated,
			boolean chestUnlocked,
			int flagRiseProgress,
			long lastPlayerSeenGameTime,
			String activeBossUuid,
			List<ChamberState> chambers,
			LayoutPositions positions) {
		this(flagIndex, dimensionId, origin, detectRadius, active, cleared, gateOpen, bossSpawned,
				bossDefeated, chestUnlocked, flagRiseProgress, lastPlayerSeenGameTime, activeBossUuid,
				chambers, positions, "", false, List.of());
	}

	/** One combat/seal chamber inside a dungeon. */
	public record ChamberState(
			int index,
			BlockPos center,
			int currentWave,
			int totalWaves,
			boolean sealed,
			boolean cleared,
			List<String> aliveMobUuids) {

		public static final Codec<ChamberState> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("index").forGetter(ChamberState::index),
				BlockPos.CODEC.fieldOf("center").forGetter(ChamberState::center),
				Codec.INT.optionalFieldOf("current_wave", 0).forGetter(ChamberState::currentWave),
				Codec.INT.optionalFieldOf("total_waves", 2).forGetter(ChamberState::totalWaves),
				Codec.BOOL.optionalFieldOf("sealed", true).forGetter(ChamberState::sealed),
				Codec.BOOL.optionalFieldOf("cleared", false).forGetter(ChamberState::cleared),
				Codec.STRING.listOf().optionalFieldOf("alive_mob_uuids", List.of()).forGetter(ChamberState::aliveMobUuids)
		).apply(i, ChamberState::new));

		public ChamberState {
			aliveMobUuids = List.copyOf(aliveMobUuids);
		}

		public ChamberState withWave(int wave, List<String> uuids) {
			return new ChamberState(index, center, wave, totalWaves, sealed, cleared, uuids);
		}

		public ChamberState withCleared() {
			return new ChamberState(index, center, totalWaves, totalWaves, false, true, List.of());
		}

		public ChamberState reset() {
			return new ChamberState(index, center, 0, totalWaves, true, false, List.of());
		}
	}

	/** Key structure positions inside the dungeon instance. */
	public record LayoutPositions(
			BlockPos gateCenter,
			BlockPos mirrorPos,
			BlockPos bossSpawnPos,
			BlockPos altarPos,
			BlockPos chestPos,
			BlockPos exitGateCenter) {

		public static final Codec<LayoutPositions> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockPos.CODEC.fieldOf("gate_center").forGetter(LayoutPositions::gateCenter),
				BlockPos.CODEC.fieldOf("mirror_pos").forGetter(LayoutPositions::mirrorPos),
				BlockPos.CODEC.fieldOf("boss_spawn_pos").forGetter(LayoutPositions::bossSpawnPos),
				BlockPos.CODEC.fieldOf("altar_pos").forGetter(LayoutPositions::altarPos),
				BlockPos.CODEC.fieldOf("chest_pos").forGetter(LayoutPositions::chestPos),
				BlockPos.CODEC.fieldOf("exit_gate_center").forGetter(LayoutPositions::exitGateCenter)
		).apply(i, LayoutPositions::new));
	}

	/**
	 * Optional S17+ dungeon metadata grouped into one nested Codec field so {@link DungeonState#CODEC}
	 * stays within DFU's 16-field {@code RecordCodecBuilder.group()} limit while preserving all 15
	 * original top-level JSON fields from S05/S13/S16 saves.
	 */
	public record DungeonMetadata(
			String structureId,
			boolean unlockPending,
			List<BlockPos> nestSpawners) {

		public static final DungeonMetadata EMPTY = new DungeonMetadata("", false, List.of());

		public static final Codec<DungeonMetadata> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.optionalFieldOf("structure_id", "").forGetter(DungeonMetadata::structureId),
				Codec.BOOL.optionalFieldOf("unlock_pending", false).forGetter(DungeonMetadata::unlockPending),
				BlockPos.CODEC.listOf().optionalFieldOf("nest_spawners", List.of()).forGetter(DungeonMetadata::nestSpawners)
		).apply(i, DungeonMetadata::new));

		public DungeonMetadata {
			structureId = structureId == null ? "" : structureId;
			nestSpawners = nestSpawners == null ? List.of() : List.copyOf(nestSpawners);
		}
	}

	public static final Codec<DungeonState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("flag_index").forGetter(DungeonState::flagIndex),
			Codec.STRING.fieldOf("dimension_id").forGetter(DungeonState::dimensionId),
			BlockPos.CODEC.fieldOf("origin").forGetter(DungeonState::origin),
			Codec.INT.optionalFieldOf("detect_radius", 48).forGetter(DungeonState::detectRadius),
			Codec.BOOL.optionalFieldOf("active", false).forGetter(DungeonState::active),
			Codec.BOOL.optionalFieldOf("cleared", false).forGetter(DungeonState::cleared),
			Codec.BOOL.optionalFieldOf("gate_open", false).forGetter(DungeonState::gateOpen),
			Codec.BOOL.optionalFieldOf("boss_spawned", false).forGetter(DungeonState::bossSpawned),
			Codec.BOOL.optionalFieldOf("boss_defeated", false).forGetter(DungeonState::bossDefeated),
			Codec.BOOL.optionalFieldOf("chest_unlocked", false).forGetter(DungeonState::chestUnlocked),
			Codec.INT.optionalFieldOf("flag_rise_progress", 0).forGetter(DungeonState::flagRiseProgress),
			Codec.LONG.optionalFieldOf("last_player_seen", 0L).forGetter(DungeonState::lastPlayerSeenGameTime),
			Codec.STRING.optionalFieldOf("active_boss_uuid", "").forGetter(DungeonState::activeBossUuid),
			ChamberState.CODEC.listOf().optionalFieldOf("chambers", List.of()).forGetter(DungeonState::chambers),
			LayoutPositions.CODEC.fieldOf("positions").forGetter(DungeonState::positions),
			DungeonMetadata.CODEC.optionalFieldOf("metadata", DungeonMetadata.EMPTY).forGetter(DungeonState::metadata)
	).apply(i, DungeonState::fromCodec));

	public DungeonState {
		chambers = chambers == null ? List.of() : List.copyOf(chambers);
		activeBossUuid = activeBossUuid == null ? "" : activeBossUuid;
		structureId = structureId == null ? "" : structureId;
		nestSpawners = nestSpawners == null ? List.of() : List.copyOf(nestSpawners);
	}

	/** View of the optional S17+ metadata stored under the nested {@code metadata} Codec field. */
	public DungeonMetadata metadata() {
		return new DungeonMetadata(structureId, unlockPending, nestSpawners);
	}

	private static DungeonState fromCodec(
			int flagIndex,
			String dimensionId,
			BlockPos origin,
			int detectRadius,
			boolean active,
			boolean cleared,
			boolean gateOpen,
			boolean bossSpawned,
			boolean bossDefeated,
			boolean chestUnlocked,
			int flagRiseProgress,
			long lastPlayerSeenGameTime,
			String activeBossUuid,
			List<ChamberState> chambers,
			LayoutPositions positions,
			DungeonMetadata metadata) {
		DungeonMetadata meta = metadata == null ? DungeonMetadata.EMPTY : metadata;
		return new DungeonState(
				flagIndex, dimensionId, origin, detectRadius, active, cleared,
				gateOpen, bossSpawned, bossDefeated, chestUnlocked, flagRiseProgress,
				lastPlayerSeenGameTime, activeBossUuid, chambers, positions,
				meta.structureId(), meta.unlockPending(), meta.nestSpawners());
	}

	public boolean isHollowTitanOak() {
		return "mage_arena:hollow_titan_oak".equals(structureId);
	}

	/** Stable identifier for this dungeon's reward chest (per-player claim tracking). */
	public String chestId() {
		return "dungeon_" + flagIndex + "_" + origin.getX() + "_" + origin.getY() + "_" + origin.getZ();
	}

	public int clearedSealCount() {
		int c = 0;
		for (ChamberState ch : chambers) {
			if (ch.cleared()) {
				c++;
			}
		}
		return c;
	}

	public int totalSealCount() {
		return chambers.size();
	}

	public DungeonState withChamber(ChamberState updated) {
		List<ChamberState> next = new ArrayList<>(chambers);
		for (int i = 0; i < next.size(); i++) {
			if (next.get(i).index() == updated.index()) {
				next.set(i, updated);
				break;
			}
		}
		return new DungeonState(flagIndex, dimensionId, origin, detectRadius, active, cleared,
				gateOpen, bossSpawned, bossDefeated, chestUnlocked, flagRiseProgress,
				lastPlayerSeenGameTime, activeBossUuid, next, positions, structureId, unlockPending, nestSpawners);
	}

	public DungeonState withActive(boolean nextActive, long gameTime) {
		return new DungeonState(flagIndex, dimensionId, origin, detectRadius, nextActive, cleared,
				gateOpen, bossSpawned, bossDefeated, chestUnlocked, flagRiseProgress,
				gameTime, activeBossUuid, chambers, positions, structureId, unlockPending, nestSpawners);
	}

	public DungeonState withLastPlayerSeen(long gameTime) {
		return new DungeonState(flagIndex, dimensionId, origin, detectRadius, active, cleared,
				gateOpen, bossSpawned, bossDefeated, chestUnlocked, flagRiseProgress,
				gameTime, activeBossUuid, chambers, positions, structureId, unlockPending, nestSpawners);
	}

	public DungeonState withGateOpen(boolean open) {
		return new DungeonState(flagIndex, dimensionId, origin, detectRadius, active, cleared,
				open, bossSpawned, bossDefeated, chestUnlocked, flagRiseProgress,
				lastPlayerSeenGameTime, activeBossUuid, chambers, positions, structureId, unlockPending, nestSpawners);
	}

	public DungeonState withBossSpawned(String uuid) {
		return new DungeonState(flagIndex, dimensionId, origin, detectRadius, active, cleared,
				gateOpen, true, bossDefeated, chestUnlocked, flagRiseProgress,
				lastPlayerSeenGameTime, uuid == null ? "" : uuid, chambers, positions, structureId, unlockPending, nestSpawners);
	}

	/** Legacy immediate unlock helper retained for S05 TestDungeonBuilder dungeons. */
	public DungeonState withBossDefeated() {
		return new DungeonState(flagIndex, dimensionId, origin, detectRadius, false, true,
				true, true, true, true, 1,
				lastPlayerSeenGameTime, "", chambers, positions, structureId, false, nestSpawners);
	}

	/** S17: boss defeated, flag-rise animation in progress, chest intentionally remains locked until rise finishes. */
	public DungeonState withBossDefeatedPendingRise() {
		return new DungeonState(flagIndex, dimensionId, origin, detectRadius, false, false,
				true, true, true, false, 1,
				lastPlayerSeenGameTime, "", chambers, positions, structureId, true, nestSpawners);
	}

	/** S17: flag-rise animation finished — dungeon cleared, chest unlocked, exit opened. */
	public DungeonState withFlagRiseCompleted() {
		return new DungeonState(flagIndex, dimensionId, origin, detectRadius, false, true,
				true, true, true, true, 3,
				lastPlayerSeenGameTime, "", chambers, positions, structureId, false, nestSpawners);
	}

	public DungeonState withFlagRiseProgress(int progress) {
		return new DungeonState(flagIndex, dimensionId, origin, detectRadius, active, cleared,
				gateOpen, bossSpawned, bossDefeated, chestUnlocked, progress,
				lastPlayerSeenGameTime, activeBossUuid, chambers, positions, structureId, unlockPending, nestSpawners);
	}

	/** Resets an incomplete dungeon back to its initial sealed combat state (spec 11.2). */
	public DungeonState resetIncomplete(long gameTime) {
		if (cleared || unlockPending) {
			return this;
		}
		List<ChamberState> resetChambers = new ArrayList<>(chambers.size());
		for (ChamberState ch : chambers) {
			resetChambers.add(ch.reset());
		}
		boolean keepGateOpen = isHollowTitanOak();
		return new DungeonState(flagIndex, dimensionId, origin, detectRadius, false, false,
				keepGateOpen, false, false, false, 0,
				gameTime, "", resetChambers, positions, structureId, false, nestSpawners);
	}
}
