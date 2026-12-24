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
import net.minecraft.world.level.GameType;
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
		ServerPlayer player = h.makeMockPlayer(GameType.SURVIVAL);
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
		ServerPlayer player = h.makeMockPlayer(GameType.SURVIVAL);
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
		ServerPlayer playerB = h.makeMockPlayer(GameType.SURVIVAL);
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
}
