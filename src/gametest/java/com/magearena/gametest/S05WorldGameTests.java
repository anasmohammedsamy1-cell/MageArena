package com.magearena.gametest;

import com.magearena.block.DungeonChestBlock;
import com.magearena.block.FlagAltarBlock;
import com.magearena.block.MageBlocks;
import com.magearena.config.ConfigManager;
import com.magearena.items.DungeonItems;
import com.magearena.world.MageArenaWorldData;
import com.magearena.world.build.BlockOp;
import com.magearena.world.build.BuildBuffer;
import com.magearena.world.build.PlacementJobState;
import com.magearena.world.build.PlacementScheduler;
import com.magearena.world.build.ProceduralBuilder;
import com.magearena.world.dungeon.DungeonEngine;
import com.magearena.world.dungeon.DungeonRules;
import com.magearena.world.dungeon.DungeonState;
import com.magearena.world.dungeon.FlagSiteGenerator;
import com.magearena.world.dungeon.TestDungeonBuilder;
import com.magearena.world.flag.CompassTargetService;
import com.magearena.world.flag.FlagChainMath;
import com.magearena.world.flag.FlagChainService;
import com.magearena.world.flag.FlagDefinition;
import com.magearena.world.flag.FlagProgress;
import com.magearena.world.flag.FlagSite;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * S05 vertical-slice GameTests: deterministic flag chain persistence, gating, compass target resolution,
 * test dungeon placement, seal waves -> boss -> flag rise -> chest unlock, vault-like per-player chests,
 * 20-minute empty reset rule, and cleared-state persistence.
 */
public class S05WorldGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";

	/** Mirrors S01SpellGameTests: makeMockPlayer returns plain Player, not ServerPlayer. */
	@SuppressWarnings("removal")
	private static ServerPlayer serverPlayer(GameTestHelper h) {
		return h.makeMockServerPlayerInLevel();
	}

	private static int deferredRequestCount() {
		try {
			var field = FlagSiteGenerator.class.getDeclaredField("DEFERRED_REQUESTS");
			field.setAccessible(true);
			return ((java.util.Queue<?>) field.get(null)).size();
		} catch (ReflectiveOperationException ex) {
			return -1;
		}
	}

	private static int pendingChunkCount() {
		try {
			var field = FlagSiteGenerator.class.getDeclaredField("PENDING_CHUNKS");
			field.setAccessible(true);
			return ((java.util.Set<?>) field.get(null)).size();
		} catch (ReflectiveOperationException ex) {
			return -1;
		}
	}

	private static FlagSiteGenerator.StructureProvider defaultNaturalProvider() {
		return new FlagSiteGenerator.StructureProvider() {
			@Override
			public int schedule(String jobName, ServerLevel level, BlockPos origin, int flagIndex, long seed,
					java.util.function.LongConsumer onCompleteTotalMs) {
				return TestDungeonBuilder.scheduleNatural(jobName, level, origin, flagIndex, seed, onCompleteTotalMs);
			}

			@Override
			public long buildImmediate(ServerLevel level, BlockPos origin, int flagIndex, long seed) {
				return TestDungeonBuilder.buildImmediateNatural(level, origin, flagIndex, seed);
			}
		};
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_flag_chain_persists_five_sites_with_nether_flag", maxTicks = 40)
	public void flagChainPersistsFiveSitesWithNetherFlag(GameTestHelper h) {
		var server = h.getLevel().getServer();
		List<FlagSite> first = FlagChainService.ensureInitialized(server);
		List<FlagSite> second = FlagChainService.ensureInitialized(server);
		h.assertTrue(first.size() == 5, "Expected 5 flag sites, got " + first.size());
		h.assertTrue(first.equals(second), "Flag chain must be deterministic and persisted across calls");
		h.assertTrue(FlagDefinition.NETHER_ID.equals(first.get(3).dimensionId()), "Flag 4 must be in the Nether by default");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_gating_and_compass_target_follow_player_progress", maxTicks = 40)
	public void gatingAndCompassTargetFollowPlayerProgress(GameTestHelper h) {
		var server = h.getLevel().getServer();
		FlagChainService.ensureInitialized(server);
		ServerPlayer player = serverPlayer(h);
		FlagProgress.resetAll(player);

		h.assertTrue(FlagProgress.canEnter(player, 1), "Flag 1 must always be open");
		h.assertFalse(FlagProgress.canEnter(player, 2), "Flag 2 must require Flag 1");
		h.assertTrue(CompassTargetService.resolveFlagCompass(player).flagIndex() == 1, "Compass should target Flag 1 initially");
		h.assertTrue(CompassTargetService.resolveNetherFlagCompass(player).status()
				== FlagChainMath.CompassResolution.Status.REQUIRES_NETHER, "Nether compass must require Nether dimension");

		FlagProgress.grantFlag(player, 1);
		h.assertTrue(FlagProgress.canEnter(player, 2), "Flag 2 must open after Flag 1 is granted");
		FlagProgress.grantFlag(player, 2);
		FlagProgress.grantFlag(player, 3);
		h.assertTrue(CompassTargetService.resolveFlagCompass(player).status()
				== FlagChainMath.CompassResolution.Status.BEYOND_PORTAL, "Compass in Overworld must point beyond portal for Flag 4");

		FlagProgress.resetAll(player);
		h.assertFalse(FlagProgress.canEnter(player, 2), "Flag 2 must lock again after reset");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_test_dungeon_places_altar_chest_mirror_and_gates", maxTicks = 60)
	public void testDungeonPlacesAltarChestMirrorAndGates(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos origin = h.absolutePos(new BlockPos(2, 2, 2));
		long ms = TestDungeonBuilder.buildImmediate(level, origin, 5, 1337L);
		h.assertTrue(ms >= 0L, "Build timing must be non-negative");

		DungeonState state = MageArenaWorldData.get(level.getServer()).findDungeonByFlag(5).orElseThrow();
		h.assertTrue(level.getBlockState(state.positions().altarPos()).is(MageBlocks.FLAG_ALTAR), "Flag Altar missing");
		h.assertTrue(level.getBlockState(state.positions().chestPos()).is(MageBlocks.DUNGEON_CHEST), "Dungeon Chest missing");
		h.assertTrue(level.getBlockState(state.positions().mirrorPos()).is(MageBlocks.TALKING_MIRROR), "Talking Mirror missing");
		h.assertTrue(level.getBlockState(state.positions().gateCenter()).is(Blocks.IRON_BARS), "Entrance gate should start closed");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_dungeon_completes_waves_boss_raises_flag_and_unlocks_chest", maxTicks = 120)
	public void dungeonCompletesWavesBossRaisesFlagAndUnlocksChest(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		BlockPos origin = h.absolutePos(new BlockPos(2, 2, 2));
		TestDungeonBuilder.buildImmediate(level, origin, 1, 2026L);
		ServerPlayer player = serverPlayer(h);
		FlagProgress.resetAll(player);
		player.setPos(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 2.5);

		// Drive waves for all 3 chambers (2 waves each).
		for (int step = 0; step < 20; step++) {
			DungeonEngine.tick(server);
			DungeonState st = MageArenaWorldData.get(server).findDungeonByFlag(1).orElseThrow();
			if (st.bossSpawned()) {
				break;
			}
			for (DungeonState.ChamberState ch : st.chambers()) {
				for (String id : ch.aliveMobUuids()) {
					Entity e = level.getEntity(UUID.fromString(id));
					if (e != null) {
						e.discard();
					}
				}
			}
		}

		DungeonState beforeBoss = MageArenaWorldData.get(server).findDungeonByFlag(1).orElseThrow();
		h.assertTrue(beforeBoss.bossSpawned(), "Boss must spawn once all 3 seals are cleared");

		Entity boss = level.getEntity(UUID.fromString(beforeBoss.activeBossUuid()));
		h.assertTrue(boss != null, "Spawned boss entity must exist");
		boss.discard();

		DungeonEngine.tick(server);
		DungeonState after = MageArenaWorldData.get(server).findDungeonByFlag(1).orElseThrow();
		h.assertTrue(after.cleared(), "Dungeon must transition to cleared after boss defeat");
		h.assertTrue(after.chestUnlocked(), "Dungeon chest must unlock after boss defeat");
		h.assertTrue(level.getBlockState(after.positions().chestPos()).getValue(DungeonChestBlock.UNLOCKED), "Chest block state must be UNLOCKED");
		h.assertTrue(level.getBlockState(after.positions().altarPos()).getValue(FlagAltarBlock.ACTIVE), "Altar block state must be ACTIVE");
		h.assertTrue(FlagProgress.hasFlag(player, 1), "Player inside must receive Flag 1 progress");

		// Verify vault-like chest works once per player independently.
		ServerPlayer playerB = serverPlayer(h);
		BlockPos chestPos = after.positions().chestPos();
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(chestPos), Direction.UP, chestPos, false);
		level.getBlockState(chestPos).useWithoutItem(level, player, hit);
		int countAfterFirst = player.getInventory().countItem(DungeonItems.DUNGEON_NOTE);
		h.assertTrue(countAfterFirst == 1, "Player A must receive 1 note on first claim, got " + countAfterFirst);

		level.getBlockState(chestPos).useWithoutItem(level, player, hit);
		h.assertTrue(player.getInventory().countItem(DungeonItems.DUNGEON_NOTE) == 1, "Player A must not claim chest twice");

		level.getBlockState(chestPos).useWithoutItem(level, playerB, hit);
		h.assertTrue(playerB.getInventory().countItem(DungeonItems.DUNGEON_NOTE) == 1, "Player B must claim chest independently");

		// Cleared dungeon must never reset or respawn its boss.
		String prevBoss = after.activeBossUuid();
		DungeonEngine.tick(server);
		DungeonState stillCleared = MageArenaWorldData.get(server).findDungeonByFlag(1).orElseThrow();
		h.assertTrue(stillCleared.cleared() && prevBoss.isEmpty(), "Cleared dungeon must stay cleared without respawning boss");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_empty_dungeon_reset_rule_preserves_cleared_state", maxTicks = 40)
	public void emptyDungeonResetRulePreservesClearedState(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos origin = h.absolutePos(new BlockPos(2, 2, 2));
		TestDungeonBuilder.buildImmediate(level, origin, 4, 404L);
		DungeonState st = MageArenaWorldData.get(level.getServer()).findDungeonByFlag(4).orElseThrow();
		DungeonState started = st.withGateOpen(true).withBossSpawned(UUID.randomUUID().toString());
		long after20Min = started.lastPlayerSeenGameTime() + 20L * DungeonRules.TICKS_PER_MINUTE;

		h.assertTrue(DungeonRules.shouldResetEmpty(false, true, false, after20Min, started.lastPlayerSeenGameTime(), 20),
				"Non-cleared empty dungeon must reset after 20 min");
		DungeonState reset = started.resetIncomplete(after20Min);
		h.assertFalse(reset.gateOpen(), "Reset dungeon gate must close");
		h.assertFalse(reset.bossSpawned(), "Reset dungeon boss flag must clear");

		DungeonState cleared = started.withBossDefeated();
		h.assertFalse(DungeonRules.shouldResetEmpty(cleared.cleared(), true, false, after20Min + 10000L, cleared.lastPlayerSeenGameTime(), 20),
				"Cleared dungeon must never reset");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_saved_data_and_attachment_codecs_are_non_null", maxTicks = 40)
	public void savedDataAndAttachmentCodecsAreNonNull(GameTestHelper h) {
		h.assertTrue(MageArenaWorldData.type() != null && MageArenaWorldData.type().codec() != null,
				"MageArenaWorldData SavedDataType codec must never be null (static init order check)");
		h.assertTrue(com.magearena.block.TempBlocks.type() != null && com.magearena.block.TempBlocks.type().codec() != null,
				"TempBlocks SavedDataType codec must never be null");
		h.assertTrue(com.magearena.core.MageAttachments.PLAYER_DATA.persistenceCodec() != null,
				"PLAYER_DATA attachment persistence codec must never be null");
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_world_data_round_trips_and_full_server_save_succeeds", maxTicks = 80)
	public void worldDataRoundTripsAndFullServerSaveSucceeds(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		FlagChainService.ensureInitialized(server);

		BlockPos origin = h.absolutePos(new BlockPos(2, 2, 2));
		TestDungeonBuilder.buildImmediate(level, origin, 2, 9876L);
		MageArenaWorldData data = MageArenaWorldData.get(server);
		DungeonState origDungeon = data.findDungeonByFlag(2).orElseThrow();

		// Mutate realistic progress: dungeon wave active, boss UUID, two independent chest claims, placed site.
		DungeonState mutated = origDungeon
				.withGateOpen(true)
				.withActive(true, level.getGameTime())
				.withChamber(origDungeon.chambers().get(0).withWave(2, List.of(UUID.randomUUID().toString())))
				.withBossSpawned(UUID.randomUUID().toString());
		data.putDungeon(mutated);
		UUID playerA = UUID.randomUUID();
		UUID playerB = UUID.randomUUID();
		data.tryClaimChest(mutated.chestId(), playerA);
		data.tryClaimChest(mutated.chestId(), playerB);
		String pendingJob = "test_codec_resume";
		BuildBuffer pendingBuffer = new BuildBuffer();
		BlockPos pendingPos = origin.offset(0, 0, 0);
		pendingBuffer.set(pendingPos, Blocks.STONE.defaultBlockState());
		data.putPlacementJob(new PlacementJobState(pendingJob, level.dimension().identifier().toString(),
				1, origin, pendingBuffer.sortedOps()));
		data.findFlagSite(2).ifPresent(s ->
				data.updateFlagSite(s.withPlacement(FlagSite.STATE_PLACED, FlagDefinition.byIndex(2).placeholderStructureId(), origin.getY())));

		// Round-trip the entire MageArenaWorldData through JsonOps AND NbtOps.
		var json = MageArenaWorldData.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, data).getOrThrow();
		MageArenaWorldData fromJson = MageArenaWorldData.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow();
		h.assertTrue(fromJson.isInitialized(), "Decoded world data must remain initialized");
		h.assertTrue(fromJson.flagSites().size() == 5, "Decoded world data must retain 5 flag sites");
		h.assertTrue(fromJson.findFlagSite(2).orElseThrow().isPlaced(), "Decoded flag site 2 must remain PLACED");
		DungeonState decodedDungeon = fromJson.findDungeonByFlag(2).orElseThrow();
		h.assertTrue(decodedDungeon.gateOpen() && decodedDungeon.bossSpawned(), "Decoded dungeon state mismatch");
		h.assertTrue(decodedDungeon.chambers().get(0).currentWave() == 2, "Decoded chamber wave mismatch");
		h.assertTrue(fromJson.hasClaimedChest(mutated.chestId(), playerA), "Decoded claim A missing");
		h.assertTrue(fromJson.hasClaimedChest(mutated.chestId(), playerB), "Decoded claim B missing");
		List<BlockOp> decodedOps = fromJson.findPlacementJob(pendingJob).orElseThrow().remainingOps();
		h.assertTrue(decodedOps.size() == 1 && decodedOps.get(0).pos().equals(pendingPos),
				"Durable placement operation must survive JSON codec round-trip");

		var nbt = MageArenaWorldData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, data).getOrThrow();
		MageArenaWorldData fromNbt = MageArenaWorldData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, nbt).getOrThrow();
		h.assertTrue(fromNbt.claimedCount(mutated.chestId()) == 2, "NBT round-trip must preserve 2 chest claims");
		h.assertTrue(fromNbt.findPlacementJob(pendingJob).orElseThrow().remainingOps().size() == 1,
				"Durable placement operation must survive NBT codec round-trip");

		// Round-trip per-player attachment data with real flag_1..flag_5 keys.
		ServerPlayer player = serverPlayer(h);
		FlagProgress.resetAll(player);
		FlagProgress.grantFlag(player, 1);
		FlagProgress.grantFlag(player, 2);
		com.magearena.core.PlayerMageData pData = player.getAttachedOrCreate(com.magearena.core.MageAttachments.PLAYER_DATA);
		var pNbt = com.magearena.core.PlayerMageData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, pData).getOrThrow();
		com.magearena.core.PlayerMageData pBack = com.magearena.core.PlayerMageData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, pNbt).getOrThrow();
		h.assertTrue(pBack.equals(pData), "PlayerMageData NBT round-trip mismatch");

		// Exact autosave crash path from Problem 1: force a full server save to disk.
		data.setDirty();
		boolean saved = server.saveEverything(true, true, true);
		h.assertTrue(saved, "Full server.saveEverything(true, true, true) must succeed without codec NPE");
		data.removePlacementJob(pendingJob);
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_flag_site_placement_is_idempotent_and_gated", maxTicks = 80)
	public void flagSitePlacementIsIdempotentAndGated(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		MageArenaWorldData data = MageArenaWorldData.get(server);
		BlockPos origin = h.absolutePos(new BlockPos(2, 2, 2));
		String dimId = level.dimension().identifier().toString();

		// Prepare a deterministic single site positioned inside the loaded GameTest structure.
		FlagSite testSite2 = new FlagSite(
				2, "sunken_toad_temple", dimId,
				origin.getX(), origin.getY(), origin.getZ(),
				"minecraft:swamp", false, false, false,
				FlagSite.STATE_UNPLACED, "");
		data.updateFlagSite(testSite2);
		com.magearena.world.dungeon.FlagSiteGenerator.clearTransient();

		// Guarantee generation via teleport helper (same path as /mage tp_flag 2).
		BlockPos landing = com.magearena.world.dungeon.FlagSiteGenerator.ensureGeneratedForTeleport(level, 2);
		h.assertTrue(landing.getZ() < origin.getZ(), "Entrance landing must sit in front of the gate");
		FlagSite afterFirst = data.findFlagSite(2).orElseThrow();
		h.assertTrue(afterFirst.isPlaced(), "Site must be marked PLACED after generation");

		// Simulate server restart / chunk reload: the callback may queue coordinates, but the
		// later drain must not start another placement for an already-PLACED site.
		com.magearena.world.dungeon.FlagSiteGenerator.clearTransient();
		com.magearena.world.dungeon.FlagSiteGenerator.onChunkLoad(level,
				origin.getX() >> 4, origin.getZ() >> 4);
		h.runAfterDelay(3, () -> {
			com.magearena.world.dungeon.FlagSiteGenerator.onServerTickStart(server);
			h.assertFalse(com.magearena.world.dungeon.FlagSiteGenerator.isJobActive(2),
					"Already-PLACED site must not activate a new job on the later tick");

			// Verify Talking Mirror & gate gating at the generated Flag 2 structure.
			DungeonState state = data.findDungeonByFlagAndOrigin(2, new BlockPos(afterFirst.x(), afterFirst.y(), afterFirst.z()))
					.orElseThrow();
			ServerPlayer player = serverPlayer(h);
			FlagProgress.resetAll(player);
			h.assertFalse(FlagProgress.canEnter(player, state.flagIndex()), "Generated Flag 2 must start locked without Flag 1");
			h.assertTrue(level.getBlockState(state.positions().mirrorPos()).is(MageBlocks.TALKING_MIRROR),
					"Talking Mirror must exist at generated site");

			FlagProgress.grantFlag(player, 1);
			h.assertTrue(FlagProgress.canEnter(player, state.flagIndex()), "Generated Flag 2 must open after Flag 1 progress");
			h.succeed();
		});
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_natural_chunk_load_defers_and_deduplicates", maxTicks = 40)
	public void naturalChunkLoadDefersAndDeduplicates(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		FlagChainService.ensureInitialized(server);
		MageArenaWorldData data = MageArenaWorldData.get(server);
		FlagSite original = data.findFlagSite(1).orElseThrow();
		List<DungeonState> originalDungeons = data.dungeons().stream().filter(d -> d.flagIndex() == 1).toList();
		String jobName = FlagSiteGenerator.jobNameFor(1);
		PlacementJobState originalPlacementJob = data.findPlacementJob(jobName).orElse(null);
		data.removePlacementJob(jobName);
		String structureId = FlagSiteGenerator.structureIdFor(1);
		BlockPos testOrigin = h.absolutePos(new BlockPos(30, 2, 30));
		data.removeDungeon(1, testOrigin);
		data.updateFlagSite(new FlagSite(1, "hollow_titan_oak", level.dimension().identifier().toString(),
				testOrigin.getX(), testOrigin.getY(), testOrigin.getZ(), "minecraft:forest", false, false, false,
				FlagSite.STATE_UNPLACED, ""));
		FlagSiteGenerator.clearTransient();
		PlacementScheduler.clear();
		AtomicInteger scheduleCalls = new AtomicInteger();
		FlagSiteGenerator.register(1, structureId, new FlagSiteGenerator.StructureProvider() {
			@Override
			public int schedule(String jobName, ServerLevel ignored, BlockPos origin, int flagIndex, long seed,
					java.util.function.LongConsumer onCompleteTotalMs) {
				scheduleCalls.incrementAndGet();
				return 1;
			}

			@Override
			public long buildImmediate(ServerLevel ignored, BlockPos origin, int flagIndex, long seed) {
				return 0L;
			}
		});
		boolean first = FlagSiteGenerator.onChunkLoad(level, testOrigin.getX() >> 4, testOrigin.getZ() >> 4);
		boolean second = FlagSiteGenerator.onChunkLoad(level, testOrigin.getX() >> 4, testOrigin.getZ() >> 4);
		int callsAfterCallbacks = scheduleCalls.get();
		int requestsAfterCallbacks = deferredRequestCount();
		int chunksAfterCallbacks = pendingChunkCount();
		long callbackServerTick = server.getTickCount();
		String stateAfterCallbacks = data.findFlagSite(1).orElseThrow().placementState();
		// Even an explicit drain in the callback tick must not pass the ready-tick guard.
		FlagSiteGenerator.onServerTickStart(server);
		int callsAfterSameTickDrain = scheduleCalls.get();
		int requestsAfterSameTickDrain = deferredRequestCount();
		int chunksAfterSameTickDrain = pendingChunkCount();
		h.runAfterDelay(4, () -> {
			int callsBeforeManualDrain = scheduleCalls.get();
			FlagSiteGenerator.onServerTickStart(server);
			int callsAfterManualDrain = scheduleCalls.get();
			try {
				h.assertTrue(first && !second, "The first origin-chunk callback queues once; the duplicate is suppressed");
				h.assertTrue(callsAfterCallbacks == 0 && callsAfterSameTickDrain == 0,
						"CHUNK_LOAD and its own tick must not plan synchronously");
				h.assertTrue(FlagSite.STATE_UNPLACED.equals(stateAfterCallbacks),
						"The callback must not change placement state");
				h.assertTrue(callsBeforeManualDrain == 1 && callsAfterManualDrain == 1,
						"The later server tick must schedule exactly once; beforeManual=" + callsBeforeManualDrain
						+ ", afterManual=" + callsAfterManualDrain + ", callbackServerTick=" + callbackServerTick
						+ ", currentServerTick=" + server.getTickCount()
						+ ", placement=" + data.findFlagSite(1).orElseThrow().placementState()
						+ ", active=" + FlagSiteGenerator.isJobActive(1)
						+ ", savedQueue=" + data.findPlacementJob(jobName).isPresent()
						+ ", requestsAfterCallbacks=" + requestsAfterCallbacks
						+ ", chunksAfterCallbacks=" + chunksAfterCallbacks
						+ ", requestsAfterSameTickDrain=" + requestsAfterSameTickDrain
						+ ", chunksAfterSameTickDrain=" + chunksAfterSameTickDrain
						+ ", deferredRequests=" + deferredRequestCount() + ", pendingChunks=" + pendingChunkCount()
						+ ", testOrigin=" + testOrigin
						+ ", currentSite=" + data.findFlagSite(1).orElseThrow());
				h.assertTrue(data.findFlagSite(1).orElseThrow().isPlacing(),
						"Scheduling starts the persisted PLACING state");
			} finally {
				FlagSiteGenerator.clearTransient();
				PlacementScheduler.clear();
				data.removePlacementJob(jobName);
				if (originalPlacementJob != null) {
					data.putPlacementJob(originalPlacementJob);
				}
				for (DungeonState d : data.dungeons()) {
					if (d.flagIndex() == 1) {
						data.removeDungeon(1, d.origin());
					}
				}
				for (DungeonState d : originalDungeons) {
					data.putDungeon(d);
				}
				data.updateFlagSite(original);
				FlagSiteGenerator.register(1, structureId, defaultNaturalProvider());
			}
			h.succeed();
		});
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_placement_budgets_are_deterministic", maxTicks = 40)
	public void placementBudgetsAreDeterministic(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		var config = ConfigManager.get().world;
		int oldOperations = config.maxBlocksPerPlacementTick;
		int oldMillis = config.placementTimeBudgetMillis;
		BlockPos base = h.absolutePos(new BlockPos(50, 2, 50));
		PlacementScheduler.clear();
		try {
			BuildBuffer operations = new BuildBuffer();
			List<BlockPos> positions = new java.util.ArrayList<>();
			for (int i = 0; i < 8; i++) {
				BlockPos pos = base.offset(i, 0, 0);
				positions.add(pos);
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				operations.set(pos, Blocks.STONE.defaultBlockState());
			}
			config.maxBlocksPerPlacementTick = 2;
			config.placementTimeBudgetMillis = 50;
			PlacementScheduler.enqueue("test_operation_budget", level, operations, null);
			PlacementScheduler.tick(server);
			h.assertTrue(level.getBlockState(positions.get(0)).is(Blocks.STONE)
					&& level.getBlockState(positions.get(1)).is(Blocks.STONE)
					&& level.getBlockState(positions.get(2)).is(Blocks.AIR),
					"The operation budget must write exactly two blocks on the first tick");
			PlacementScheduler.tick(server);
			h.assertTrue(level.getBlockState(positions.get(2)).is(Blocks.STONE)
					&& level.getBlockState(positions.get(3)).is(Blocks.STONE),
					"The next tick must continue with the next two operations");
			PlacementScheduler.clear();

			BuildBuffer timed = new BuildBuffer();
			List<BlockPos> timedPositions = new java.util.ArrayList<>();
			for (int i = 0; i < 16; i++) {
				BlockPos pos = base.offset(0, i + 1, 0);
				timedPositions.add(pos);
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				timed.set(pos, Blocks.STONE.defaultBlockState());
			}
			config.maxBlocksPerPlacementTick = 16;
			config.placementTimeBudgetMillis = 1;
			PlacementScheduler.enqueue("test_time_budget", level, timed, null);
			AtomicLong clock = new AtomicLong();
			PlacementScheduler.tick(server, () -> clock.getAndAdd(1_000_000L));
			int written = 0;
			for (BlockPos pos : timedPositions) {
				if (level.getBlockState(pos).is(Blocks.STONE)) {
					written++;
				}
			}
			h.assertTrue(written == 1, "A deterministic 1 ms clock must stop placement after the first operation");
		} finally {
			config.maxBlocksPerPlacementTick = oldOperations;
			config.placementTimeBudgetMillis = oldMillis;
			PlacementScheduler.clear();
		}
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_durable_placement_resumes_remaining_operations", maxTicks = 60)
	public void durablePlacementResumesRemainingOperations(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		var config = ConfigManager.get().world;
		int oldOperations = config.maxBlocksPerPlacementTick;
		int oldMillis = config.placementTimeBudgetMillis;
		BlockPos base = h.absolutePos(new BlockPos(70, 2, 70));
		String jobName = "test_durable_resume";
		AtomicInteger completions = new AtomicInteger();
		PlacementScheduler.clear();
		MageArenaWorldData data = MageArenaWorldData.get(server);
		data.removePlacementJob(jobName);
		try {
			BuildBuffer buffer = new BuildBuffer();
			List<BlockPos> positions = new java.util.ArrayList<>();
			for (int i = 0; i < 4; i++) {
				BlockPos pos = base.offset(i, 0, 0);
				positions.add(pos);
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				buffer.set(pos, Blocks.STONE.defaultBlockState());
			}
			config.maxBlocksPerPlacementTick = 1;
			config.placementTimeBudgetMillis = 50;
			PlacementScheduler.enqueueNatural(jobName, level, base, 1, buffer,
					ms -> completions.incrementAndGet());
			PlacementScheduler.tick(server);
			h.assertTrue(level.getBlockState(positions.get(0)).is(Blocks.STONE)
					&& level.getBlockState(positions.get(1)).is(Blocks.AIR),
					"The first durable tick must persist only one completed operation");
			h.assertTrue(data.findPlacementJob(jobName).orElseThrow().remainingOps().size() == 3,
				"The saved queue must contain exactly the three remaining operations");

			// Simulate a restart: transient jobs are gone, but the durable snapshot remains.
			PlacementScheduler.clear();
			var saved = data.findPlacementJob(jobName).orElseThrow();
			config.maxBlocksPerPlacementTick = 16;
			PlacementScheduler.resumeNatural(jobName, level, saved, ms -> completions.incrementAndGet());
			for (int i = 0; i < 4; i++) {
				PlacementScheduler.tick(server);
			}
			for (BlockPos pos : positions) {
				h.assertTrue(level.getBlockState(pos).is(Blocks.STONE),
						"Resume must write every remaining operation exactly once");
			}
			h.assertTrue(completions.get() == 1 && data.findPlacementJob(jobName).isEmpty(),
					"Resume must complete once and remove the durable queue");
		} finally {
			PlacementScheduler.clear();
			data.removePlacementJob(jobName);
			config.maxBlocksPerPlacementTick = oldOperations;
			config.placementTimeBudgetMillis = oldMillis;
		}
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_foundation_cursor_honors_operation_budget", maxTicks = 40)
	public void foundationCursorHonorsOperationBudget(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos base = h.absolutePos(new BlockPos(90, 2, 90));
		ProceduralBuilder builder = new ProceduralBuilder(new BuildBuffer(), 1L);
		ProceduralBuilder.FoundationCursor cursor = new ProceduralBuilder.FoundationCursor(
				base.getX() - 6, base.getZ() - 6, base.getX() + 6, base.getZ() + 20,
				base.getY(), 16, level.getMinY() + 1);
		int steps = builder.adaptTerrainFoundation(level, cursor,
				com.magearena.world.build.Palette.single(Blocks.STONE.defaultBlockState()), 2, Long.MAX_VALUE);
		h.assertTrue(steps == 2 && !cursor.isFinished(),
				"Foundation staging must stop after the configured operation budget");
		h.succeed();
	}


	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_unloaded_chunk_is_deferred_without_force_loading", maxTicks = 40)
	public void unloadedChunkIsDeferredWithoutForceLoading(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		var config = ConfigManager.get().world;
		int oldOperations = config.maxBlocksPerPlacementTick;
		int oldMillis = config.placementTimeBudgetMillis;
		BlockPos base = h.absolutePos(new BlockPos(110, 2, 110));
		BlockPos unloaded = base.offset(4096, 0, 4096);
		String jobName = "test_chunk_boundary";
		PlacementScheduler.clear();
		MageArenaWorldData data = MageArenaWorldData.get(server);
		data.removePlacementJob(jobName);
		try {
			h.assertTrue(!level.isLoaded(unloaded), "Test setup requires an unloaded destination chunk");
			level.setBlock(base, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			BuildBuffer buffer = new BuildBuffer();
			buffer.set(base, Blocks.STONE.defaultBlockState());
			buffer.set(unloaded, Blocks.STONE.defaultBlockState());
			config.maxBlocksPerPlacementTick = 16;
			config.placementTimeBudgetMillis = 50;
			PlacementScheduler.enqueueNatural(jobName, level, base, 1, buffer, null);
			PlacementScheduler.tick(server);
			h.assertTrue(level.getBlockState(base).is(Blocks.STONE),
					"The loaded side of the chunk boundary must be written");
			h.assertTrue(!level.isLoaded(unloaded),
					"Scheduling must not force-load an unloaded destination chunk");
			List<BlockOp> remaining = data.findPlacementJob(jobName).orElseThrow().remainingOps();
			h.assertTrue(remaining.size() == 1 && remaining.get(0).pos().equals(unloaded),
					"The unloaded operation must remain in the durable deferred queue");
		} finally {
			PlacementScheduler.clear();
			data.removePlacementJob(jobName);
			config.maxBlocksPerPlacementTick = oldOperations;
			config.placementTimeBudgetMillis = oldMillis;
		}
		h.succeed();
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_cleared_flag_site_never_regenerates", maxTicks = 40)
	public void clearedFlagSiteNeverRegenerates(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		FlagChainService.ensureInitialized(server);
		MageArenaWorldData data = MageArenaWorldData.get(server);
		FlagSite original = data.findFlagSite(1).orElseThrow();
		BlockPos testOrigin = h.absolutePos(new BlockPos(130, 2, 130));
		FlagSite cleared = new FlagSite(1, "hollow_titan_oak", level.dimension().identifier().toString(),
				testOrigin.getX(), testOrigin.getY(), testOrigin.getZ(), "minecraft:forest", false, false, true,
				FlagSite.STATE_UNPLACED, "");
		data.updateFlagSite(cleared);
		FlagSiteGenerator.clearTransient();
		FlagSiteGenerator.onChunkLoad(level, testOrigin.getX() >> 4, testOrigin.getZ() >> 4);
		h.assertFalse(FlagSiteGenerator.isJobActive(1),
				"The coordinate-only callback must not activate a cleared site");
		h.runAfterDelay(3, () -> {
			try {
				FlagSiteGenerator.onServerTickStart(server);
				h.assertFalse(FlagSiteGenerator.isJobActive(1),
						"A cleared site must not regenerate on the later tick");
				h.assertTrue(data.findFlagSite(1).orElseThrow().clearedOnce(),
						"The cleared-site marker must remain intact");
			} finally {
				FlagSiteGenerator.clearTransient();
				data.updateFlagSite(original);
			}
			h.succeed();
		});
	}

	@GameTest(structure = EMPTY, environment = "mage_arena_gametest:s05_per_flag_palettes_and_structure_ids_are_distinct", maxTicks = 40)
	public void perFlagPalettesAndStructureIdsAreDistinct(GameTestHelper h) {
		java.util.Set<String> themes = new java.util.HashSet<>();
		java.util.Set<String> ids = new java.util.HashSet<>();
		for (int i = 1; i <= 5; i++) {
			themes.add(TestDungeonBuilder.paletteForFlag(i).themeId());
			ids.add(com.magearena.world.dungeon.FlagSiteGenerator.structureIdFor(i));
		}
		h.assertTrue(themes.size() == 5, "Expected 5 distinct per-flag dungeon palettes, got " + themes.size());
		h.assertTrue(ids.size() == 5, "Expected 5 distinct registered structure ids, got " + ids.size());
		h.succeed();
	}
}
