package com.magearena.gametest;

import com.magearena.block.DungeonChestBlock;
import com.magearena.block.FlagAltarBlock;
import com.magearena.block.MageBlocks;
import com.magearena.items.DungeonItems;
import com.magearena.world.MageArenaWorldData;
import com.magearena.world.dungeon.DungeonEngine;
import com.magearena.world.dungeon.DungeonRules;
import com.magearena.world.dungeon.DungeonState;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;

import java.util.List;
import java.util.UUID;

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

	@GameTest(structure = EMPTY, maxTicks = 40)
	public void flagChainPersistsFiveSitesWithNetherFlag(GameTestHelper h) {
		var server = h.getLevel().getServer();
		List<FlagSite> first = FlagChainService.ensureInitialized(server);
		List<FlagSite> second = FlagChainService.ensureInitialized(server);
		h.assertTrue(first.size() == 5, "Expected 5 flag sites, got " + first.size());
		h.assertTrue(first.equals(second), "Flag chain must be deterministic and persisted across calls");
		h.assertTrue(FlagDefinition.NETHER_ID.equals(first.get(3).dimensionId()), "Flag 4 must be in the Nether by default");
		h.succeed();
	}

	@GameTest(structure = EMPTY, maxTicks = 40)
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

	@GameTest(structure = EMPTY, maxTicks = 60)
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

	@GameTest(structure = EMPTY, maxTicks = 120)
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

	@GameTest(structure = EMPTY, maxTicks = 40)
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

	@GameTest(structure = EMPTY, maxTicks = 40)
	public void savedDataAndAttachmentCodecsAreNonNull(GameTestHelper h) {
		h.assertTrue(MageArenaWorldData.type() != null && MageArenaWorldData.type().codec() != null,
				"MageArenaWorldData SavedDataType codec must never be null (static init order check)");
		h.assertTrue(com.magearena.block.TempBlocks.type() != null && com.magearena.block.TempBlocks.type().codec() != null,
				"TempBlocks SavedDataType codec must never be null");
		h.assertTrue(com.magearena.core.MageAttachments.PLAYER_DATA.persistenceCodec() != null,
				"PLAYER_DATA attachment persistence codec must never be null");
		h.succeed();
	}

	@GameTest(structure = EMPTY, maxTicks = 80)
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

		var nbt = MageArenaWorldData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, data).getOrThrow();
		MageArenaWorldData fromNbt = MageArenaWorldData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, nbt).getOrThrow();
		h.assertTrue(fromNbt.claimedCount(mutated.chestId()) == 2, "NBT round-trip must preserve 2 chest claims");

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
		h.succeed();
	}

	@GameTest(structure = EMPTY, maxTicks = 80)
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

		// Simulate server restart / chunk reload: clearing transient set must NOT cause a second placement.
		com.magearena.world.dungeon.FlagSiteGenerator.clearTransient();
		boolean requeued = com.magearena.world.dungeon.FlagSiteGenerator.onChunkLoad(level,
				origin.getX() >> 4, origin.getZ() >> 4);
		h.assertFalse(requeued, "Already-PLACED site must never re-queue on reload");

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
	}

	@GameTest(structure = EMPTY, maxTicks = 30)
	public void diagnosticNaturalFlagOneChunkLoad(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		FlagChainService.ensureInitialized(server);
		MageArenaWorldData data = MageArenaWorldData.get(server);
		FlagSite original = data.findFlagSite(1).orElseThrow();
		BlockPos origin = h.absolutePos(new BlockPos(2, 2, 2));
		String dimId = level.dimension().identifier().toString();
		FlagSite testSite = new FlagSite(1, "hollow_titan_oak", dimId,
				origin.getX(), origin.getY(), origin.getZ(), "minecraft:forest", false, false, false,
				FlagSite.STATE_UNPLACED, "");
		data.updateFlagSite(testSite);
		com.magearena.world.dungeon.FlagSiteGenerator.clearTransient();
		com.magearena.world.build.PlacementScheduler.clear();
		long startNs = System.nanoTime();
		boolean first = com.magearena.world.dungeon.FlagSiteGenerator.onChunkLoad(level,
				origin.getX() >> 4, origin.getZ() >> 4);
		boolean second = com.magearena.world.dungeon.FlagSiteGenerator.onChunkLoad(level,
				origin.getX() >> 4, origin.getZ() >> 4);
		com.magearena.MageArena.LOGGER.info("FLAG1-DIAG callback-test first={} second={} activeJobs={} schedulerJobs={} elapsedMs={}",
				first, second, com.magearena.world.dungeon.FlagSiteGenerator.isJobActive(1),
				com.magearena.world.build.PlacementScheduler.activeJobCount(),
				(System.nanoTime() - startNs) / 1_000_000L);
		h.runAfterDelay(4, () -> {
			com.magearena.world.build.PlacementScheduler.clear();
			com.magearena.world.dungeon.FlagSiteGenerator.clearTransient();
			data.updateFlagSite(original);
			h.succeed();
		});
	}

	@GameTest(structure = EMPTY, maxTicks = 40)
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
