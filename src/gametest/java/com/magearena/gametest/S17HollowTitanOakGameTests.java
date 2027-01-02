package com.magearena.gametest;

import com.magearena.block.DungeonChestBlock;
import com.magearena.block.FlagAltarBlock;
import com.magearena.block.MageBlocks;
import com.magearena.config.ConfigManager;
import com.magearena.mobs.AncientTreantEntity;
import com.magearena.mobs.AncientTreantMath;
import com.magearena.mobs.S17Bosses;
import com.magearena.spell.SpellRules;
import com.magearena.world.MageArenaWorldData;
import com.magearena.world.build.BlockOp;
import com.magearena.world.build.BuildBuffer;
import com.magearena.world.build.Palette;
import com.magearena.world.build.PlacementJobState;
import com.magearena.world.build.PlacementScheduler;
import com.magearena.world.build.ProceduralBuilder;
import com.magearena.world.dungeon.DungeonEngine;
import com.magearena.world.dungeon.DungeonRules;
import com.magearena.world.dungeon.DungeonState;
import com.magearena.world.dungeon.FlagSiteGenerator;
import com.magearena.world.dungeon.oak.HollowTitanOakBuilder;
import com.magearena.world.dungeon.oak.HollowTitanOakLayout;
import com.magearena.world.flag.FlagChainService;
import com.magearena.world.flag.FlagProgress;
import com.magearena.world.flag.FlagSite;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongConsumer;

/**
 * Isolated GameTests for S17: Hollow Titan Oak (Flag Dungeon 1) and Ancient Treant boss.
 */
public class S17HollowTitanOakGameTests {
	private static final String ENV = "mage_arena_gametest:s17_hollow_titan_oak";
	private static final String TP_FLAG_ENV = "mage_arena_gametest:s17_tp_flag_async";

	@GameTest(environment = ENV, maxTicks = 100)
	public void s17_ancient_treant_boss_tag_stats_and_spec06_immunities(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		AncientTreantEntity boss = new AncientTreantEntity(S17Bosses.ANCIENT_TREANT, level);
		boss.setPos(h.absolutePos(new BlockPos(2, 2, 2)).getX() + 0.5,
				h.absolutePos(new BlockPos(2, 2, 2)).getY(),
				h.absolutePos(new BlockPos(2, 2, 2)).getZ() + 0.5);
		boss.applyConfiguredStats();
		level.addFreshEntity(boss);

		h.assertTrue(SpellRules.isBoss(boss), "Ancient Treant must be listed in #mage_arena:bosses");
		double expectedHp = Math.round(ConfigManager.get().bosses.ancientTreant.hp
				* Math.max(0.25, ConfigManager.get().world.bossDefaultHpMultiplier));
		h.assertTrue(Math.abs(boss.getMaxHealth() - expectedHp) < 0.5,
				"Expected max HP " + expectedHp + ", got " + boss.getMaxHealth());
		h.assertTrue(boss.slamPhase() == AncientTreantMath.SlamPhase.IDLE, "Boss starts in IDLE slam phase");
		h.assertTrue(!boss.isPhase2(), "Boss starts in Phase 1");
		h.assertTrue(boss.getBbWidth() >= 1.8F && boss.getBbHeight() >= 4.0F,
				"Boss hitbox must match giant tree silhouette");
		boss.discard();
		h.succeed();
	}

	@GameTest(environment = ENV, maxTicks = 100)
	public void s17_flag1_provider_registered_and_gate_open_while_others_gated(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		ServerPlayer player = h.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);

		h.assertTrue(HollowTitanOakLayout.STRUCTURE_ID.equals(FlagSiteGenerator.structureIdFor(1)),
				"Flag 1 must use Hollow Titan Oak structure provider");
		h.assertTrue(FlagProgress.canEnter(player, 1), "Flag 1 must be open from a fresh world");
		for (int i = 2; i <= 5; i++) {
			h.assertTrue(!FlagProgress.canEnter(player, i), "Flag " + i + " must remain gated initially");
		}
		h.assertTrue(ConfigManager.tunables().find("bosses.ancientTreant.hp").isPresent(),
				"Ancient Treant HP tunable must be registered");
		h.assertTrue(ConfigManager.tunables().find("world.hollowTitanOak.detectRadius").isPresent(),
				"Hollow Titan Oak detectRadius tunable must be registered");
		h.succeed();
	}

	@GameTest(environment = ENV, maxTicks = 240)
	public void s17_boss_defeat_gates_chest_until_flag_rise_completes(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		MageArenaWorldData data = MageArenaWorldData.get(server);
		BlockPos origin = h.absolutePos(new BlockPos(2, 10, 2));
		BlockPos altarPos = origin.offset(0, 2, 4);
		BlockPos chestPos = origin.offset(2, 2, 4);
		BlockPos exitPos = origin.offset(0, 2, 6);

		level.setBlock(altarPos, MageBlocks.FLAG_ALTAR.defaultBlockState()
				.setValue(FlagAltarBlock.ACTIVE, false)
				.setValue(FlagAltarBlock.RISE_STAGE, 0), 3);
		level.setBlock(chestPos, MageBlocks.DUNGEON_CHEST.defaultBlockState()
				.setValue(DungeonChestBlock.UNLOCKED, false), 3);

		List<DungeonState.ChamberState> chambers = new ArrayList<>();
		for (int i = 1; i <= 5; i++) {
			chambers.add(new DungeonState.ChamberState(i, origin.offset(0, i * 2, 0), 2, 2, false, true, List.of()));
		}
		DungeonState.LayoutPositions pos = new DungeonState.LayoutPositions(
				origin.offset(0, 1, -4), origin.offset(2, 1, -4), origin.offset(0, 2, 0),
				altarPos, chestPos, exitPos);

		// Spawn boss and kill it to trigger flag rise.
		AncientTreantEntity boss = new AncientTreantEntity(S17Bosses.ANCIENT_TREANT, level);
		boss.setPos(origin.getX() + 0.5, origin.getY() + 2, origin.getZ() + 0.5);
		boss.applyConfiguredStats();
		level.addFreshEntity(boss);

		DungeonState state = new DungeonState(
				1, level.dimension().identifier().toString(), origin, 64,
				true, false, true, true, false, false, 0,
				level.getGameTime(), boss.getUUID().toString(), chambers, pos,
				HollowTitanOakLayout.STRUCTURE_ID, false, List.of());
		data.replaceDungeonForFlag(state);

		boss.discard();
		DungeonEngine.tick(server);

		DungeonState duringRise = data.findDungeonByFlag(1).orElseThrow();
		h.assertTrue(duringRise.unlockPending(), "Chest unlock must enter unlockPending state on boss defeat");
		h.assertTrue(!duringRise.chestUnlocked(), "Chest MUST stay locked while flag is rising");
		h.assertTrue(!duringRise.cleared(), "Dungeon MUST not report cleared before flag rise completes");
		BlockState chestDuring = level.getBlockState(chestPos);
		h.assertTrue(!chestDuring.getValue(DungeonChestBlock.UNLOCKED), "Chest block MUST stay locked during rise");

		// Drive rise animation to completion.
		int riseTicks = Math.max(10, ConfigManager.get().world.flagRiseTicks) + 5;
		for (int t = 0; t < riseTicks; t++) {
			DungeonEngine.tickVisuals(server);
		}
		DungeonEngine.tick(server);

		DungeonState afterRise = data.findDungeonByFlag(1).orElseThrow();
		h.assertTrue(afterRise.cleared(), "Dungeon must be cleared after flag rise completes");
		h.assertTrue(afterRise.chestUnlocked(), "Chest must unlock after flag rise completes");
		h.assertTrue(!afterRise.unlockPending(), "unlockPending must clear after flag rise completes");
		h.assertTrue(level.getBlockState(chestPos).getValue(DungeonChestBlock.UNLOCKED),
				"Chest block must be UNLOCKED after flag rise completes");
		h.succeed();
	}

	@GameTest(environment = ENV, maxTicks = 100)
	public void s17_empty_reset_preserves_flag1_gate_open_and_never_resets_cleared(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos origin = h.absolutePos(new BlockPos(4, 10, 4));
		List<DungeonState.ChamberState> chambers = List.of(
				new DungeonState.ChamberState(1, origin, 2, 2, false, true, List.of()),
				new DungeonState.ChamberState(2, origin.above(4), 1, 2, true, false, List.of()),
				new DungeonState.ChamberState(3, origin.above(8), 0, 2, true, false, List.of()),
				new DungeonState.ChamberState(4, origin.above(12), 0, 2, true, false, List.of()),
				new DungeonState.ChamberState(5, origin.above(16), 0, 2, true, false, List.of())
		);
		DungeonState.LayoutPositions pos = new DungeonState.LayoutPositions(
				origin, origin, origin, origin, origin, origin);
		DungeonState incomplete = new DungeonState(
				1, level.dimension().identifier().toString(), origin, 96,
				true, false, true, false, false, false, 0,
				100L, "", chambers, pos, HollowTitanOakLayout.STRUCTURE_ID, false, List.of(origin.east(4)));

		DungeonState reset = incomplete.resetIncomplete(100L + 20L * 60L * 25L);
		h.assertTrue(reset.gateOpen(), "Hollow Titan Oak Flag 1 gate must stay open after empty reset");
		h.assertTrue(reset.clearedSealCount() == 0, "Incomplete reset must clear chamber seals back to 0");
		h.assertTrue(reset.isHollowTitanOak(), "Reset must preserve structureId");
		h.assertTrue(DungeonRules.shouldResetEmpty(false, true, false, 100L + 20L * 60L * 25L, 100L, 20),
				"20-min empty reset rule must trigger");

		DungeonState cleared = incomplete.withFlagRiseCompleted();
		h.assertTrue(cleared.resetIncomplete(999_999L).equals(cleared), "Cleared dungeon must NEVER reset");
		h.succeed();
	}

	@GameTest(environment = ENV, maxTicks = 100)
	public void s17_state_codec_round_trips_oak_fields_and_builder_plan_bounds(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos origin = h.absolutePos(new BlockPos(0, 64, 0));
		HollowTitanOakBuilder.BuildResult built = HollowTitanOakBuilder.plan(level, origin, 1, 2027L);
		DungeonState state = built.state();

		h.assertTrue(state.isHollowTitanOak(), "Planned state must be marked as hollow_titan_oak");
		h.assertTrue(state.gateOpen(), "Flag 1 Hollow Titan Oak must start with gateOpen=true");
		h.assertTrue(state.totalSealCount() == 5, "Expected 5 seal chambers, got " + state.totalSealCount());
		h.assertTrue(state.nestSpawners().size() == 3, "Expected 3 nest anchors, got " + state.nestSpawners().size());
		h.assertTrue(built.hiddenChests().size() == 3, "Expected 3 hidden chests, got " + built.hiddenChests().size());
		h.assertTrue(!built.buffer().isEmpty(), "BuildBuffer must contain dungeon blocks");

		// Round-trip via Codec (persisted in MageArenaWorldData across restart).
		var enc = DungeonState.CODEC.encodeStart(JsonOps.INSTANCE, state);
		h.assertTrue(enc.result().isPresent(), "DungeonState must encode cleanly");
		JsonObject encodedObj = enc.result().get().getAsJsonObject();
		h.assertTrue(encodedObj.has("metadata") && encodedObj.get("metadata").isJsonObject(),
				"S17 metadata must be encoded under nested 'metadata' object");
		h.assertTrue(!encodedObj.has("structure_id") && !encodedObj.has("unlock_pending") && !encodedObj.has("nest_spawners"),
				"S17 metadata fields must not leak as flat top-level keys");
		var dec = DungeonState.CODEC.parse(JsonOps.INSTANCE, encodedObj);
		h.assertTrue(dec.result().isPresent(), "DungeonState must decode cleanly");
		DungeonState roundTripped = dec.result().get();
		h.assertTrue(roundTripped.isHollowTitanOak(), "structureId must survive codec round-trip");
		h.assertTrue(roundTripped.nestSpawners().size() == 3, "nestSpawners must survive codec round-trip");
		h.assertTrue(roundTripped.totalSealCount() == 5, "5 chambers must survive codec round-trip");
		h.assertTrue(roundTripped.equals(state), "Encoded/decoded S17 DungeonState must match original exactly");
		h.succeed();
	}

	@GameTest(environment = ENV, maxTicks = 100)
	public void s17_legacy_15_field_dungeon_state_decodes_and_preserves_s05_behavior(GameTestHelper h) {
		String legacyJson = """
				{
				  "flag_index": 2,
				  "dimension_id": "minecraft:overworld",
				  "origin": [128, 64, -256],
				  "detect_radius": 48,
				  "active": true,
				  "cleared": false,
				  "gate_open": true,
				  "boss_spawned": false,
				  "boss_defeated": false,
				  "chest_unlocked": false,
				  "flag_rise_progress": 0,
				  "last_player_seen": 4200,
				  "active_boss_uuid": "",
				  "chambers": [
				    {
				      "index": 1,
				      "center": [130, 64, -250],
				      "current_wave": 1,
				      "total_waves": 2,
				      "sealed": true,
				      "cleared": false,
				      "alive_mob_uuids": []
				    }
				  ],
				  "positions": {
				    "gate_center": [128, 64, -240],
				    "mirror_pos": [126, 64, -240],
				    "boss_spawn_pos": [128, 64, -270],
				    "altar_pos": [128, 64, -275],
				    "chest_pos": [130, 64, -275],
				    "exit_gate_center": [128, 64, -280]
				  }
				}
				""";
		JsonElement parsed = JsonParser.parseString(legacyJson);
		DungeonState legacy = DungeonState.CODEC.parse(JsonOps.INSTANCE, parsed).getOrThrow();

		h.assertTrue(legacy.flagIndex() == 2, "Legacy flag_index must decode");
		h.assertTrue("minecraft:overworld".equals(legacy.dimensionId()), "Legacy dimension_id must decode");
		h.assertTrue(legacy.origin().equals(new BlockPos(128, 64, -256)), "Legacy origin must decode");
		h.assertTrue(legacy.detectRadius() == 48, "Legacy detect_radius must decode");
		h.assertTrue(legacy.active() && legacy.gateOpen() && !legacy.cleared(), "Legacy flags must decode");
		h.assertTrue(legacy.lastPlayerSeenGameTime() == 4200L, "Legacy last_player_seen must decode");
		h.assertTrue(legacy.chambers().size() == 1, "Legacy chambers must decode");
		h.assertTrue(legacy.structureId().isEmpty(), "Missing metadata must default structureId to empty");
		h.assertTrue(!legacy.unlockPending(), "Missing metadata must default unlockPending to false");
		h.assertTrue(legacy.nestSpawners().isEmpty(), "Missing metadata must default nestSpawners to empty");
		h.assertTrue(!legacy.isHollowTitanOak(), "Legacy dungeon must not report as Hollow Titan Oak");
		h.assertTrue(legacy.metadata().equals(DungeonState.DungeonMetadata.EMPTY),
				"Missing metadata must map to DungeonMetadata.EMPTY");

		// Re-encoding a legacy state preserves all 15 top-level keys without injecting metadata.
		JsonObject reencoded = DungeonState.CODEC.encodeStart(JsonOps.INSTANCE, legacy).getOrThrow().getAsJsonObject();
		h.assertTrue(reencoded.has("flag_index") && reencoded.has("positions") && reencoded.has("chambers"),
				"Legacy top-level keys must be preserved");
		h.assertTrue(!reencoded.has("metadata"), "Legacy EMPTY metadata should be omitted on encode");
		h.assertTrue(!reencoded.has("structure_id") && !reencoded.has("unlock_pending") && !reencoded.has("nest_spawners"),
				"Flat S17 keys must never be emitted");

		// Existing S05/S13 legacy behaviors remain intact: reset closes gate, boss defeat unlocks immediately.
		DungeonState legacyReset = legacy.resetIncomplete(9000L);
		h.assertTrue(!legacyReset.gateOpen(), "Legacy incomplete reset must close gate");
		h.assertTrue(legacyReset.clearedSealCount() == 0, "Legacy reset must reset chambers");
		h.assertTrue(!legacyReset.unlockPending() && legacyReset.structureId().isEmpty(),
				"Legacy reset must keep empty metadata");

		DungeonState legacyCleared = legacy.withBossDefeated();
		h.assertTrue(legacyCleared.cleared() && legacyCleared.chestUnlocked() && !legacyCleared.unlockPending(),
				"Legacy withBossDefeated() must retain immediate unlock behavior");
		h.succeed();
	}

	@GameTest(environment = ENV, maxTicks = 100)
	public void s17_nested_metadata_decodes_and_survives_all_copy_methods(GameTestHelper h) {
		String s17Json = """
				{
				  "flag_index": 1,
				  "dimension_id": "minecraft:overworld",
				  "origin": [0, 64, 0],
				  "detect_radius": 72,
				  "active": true,
				  "cleared": false,
				  "gate_open": true,
				  "boss_spawned": false,
				  "boss_defeated": false,
				  "chest_unlocked": false,
				  "flag_rise_progress": 0,
				  "last_player_seen": 1000,
				  "active_boss_uuid": "",
				  "chambers": [
				    {
				      "index": 1,
				      "center": [0, 70, 0],
				      "current_wave": 0,
				      "total_waves": 2,
				      "sealed": true,
				      "cleared": false,
				      "alive_mob_uuids": []
				    }
				  ],
				  "positions": {
				    "gate_center": [0, 65, -20],
				    "mirror_pos": [3, 65, -20],
				    "boss_spawn_pos": [0, 120, 0],
				    "altar_pos": [0, 120, 8],
				    "chest_pos": [3, 120, 8],
				    "exit_gate_center": [0, 120, 18]
				  },
				  "metadata": {
				    "structure_id": "mage_arena:hollow_titan_oak",
				    "unlock_pending": true,
				    "nest_spawners": [
				      [10, 60, 10],
				      [-12, 74, 8],
				      [14, 88, -6]
				    ]
				  }
				}
				""";
		DungeonState decoded = DungeonState.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(s17Json)).getOrThrow();
		List<BlockPos> expectedNests = List.of(
				new BlockPos(10, 60, 10),
				new BlockPos(-12, 74, 8),
				new BlockPos(14, 88, -6));
		h.assertTrue(decoded.isHollowTitanOak(), "Nested structure_id must decode");
		h.assertTrue(decoded.unlockPending(), "Nested unlock_pending must decode");
		h.assertTrue(decoded.nestSpawners().equals(expectedNests), "Nested nest_spawners must decode exactly");

		// Round-trip encoded JSON preserves nested metadata without loss.
		JsonObject encoded = DungeonState.CODEC.encodeStart(JsonOps.INSTANCE, decoded).getOrThrow().getAsJsonObject();
		h.assertTrue(encoded.has("metadata") && encoded.get("metadata").isJsonObject(), "Nested metadata must encode");
		DungeonState roundTripped = DungeonState.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
		h.assertTrue(roundTripped.equals(decoded), "S17 DungeonState with metadata must round-trip losslessly");

		// Every copy/update method must preserve metadata fields.
		DungeonState.ChamberState clearedCh = decoded.chambers().get(0).withCleared();
		for (DungeonState updated : List.of(
				decoded.withChamber(clearedCh),
				decoded.withActive(false, 1234L),
				decoded.withLastPlayerSeen(2345L),
				decoded.withGateOpen(false),
				decoded.withBossSpawned("boss-uuid-123"),
				decoded.withFlagRiseProgress(2),
				decoded.withBossDefeatedPendingRise())) {
			h.assertTrue(updated.isHollowTitanOak(), "Update helper lost structureId");
			h.assertTrue(updated.unlockPending(), "Update helper lost unlockPending");
			h.assertTrue(updated.nestSpawners().equals(expectedNests), "Update helper lost nestSpawners");
		}

		// unlockPending=true must block resetIncomplete().
		h.assertTrue(decoded.resetIncomplete(999_999L).equals(decoded), "Pending rise must never reset");

		// Incomplete non-pending reset keeps Flag 1 gate open and preserves structureId + nestSpawners.
		DungeonState incomplete = new DungeonState(
				decoded.flagIndex(), decoded.dimensionId(), decoded.origin(), decoded.detectRadius(),
				true, false, true, false, false, false, 0,
				100L, "", decoded.chambers(), decoded.positions(),
				decoded.structureId(), false, decoded.nestSpawners());
		DungeonState reset = incomplete.resetIncomplete(50_000L);
		h.assertTrue(reset.gateOpen() && reset.isHollowTitanOak() && reset.nestSpawners().equals(expectedNests)
				&& !reset.unlockPending(), "Incomplete S17 reset must keep gate open and preserve metadata");

		// Flag rise completion clears unlockPending while keeping structureId and nestSpawners.
		DungeonState finished = decoded.withFlagRiseCompleted();
		h.assertTrue(finished.cleared() && finished.chestUnlocked() && !finished.unlockPending()
				&& finished.isHollowTitanOak() && finished.nestSpawners().equals(expectedNests),
				"withFlagRiseCompleted() must clear unlockPending and preserve structureId/nestSpawners");
		h.succeed();
	}

	@GameTest(environment = TP_FLAG_ENV, maxTicks = 120)
	public void s17_tp_flag_is_non_blocking_deduplicates_and_keeps_server_alive(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		FlagChainService.ensureInitialized(server);
		MageArenaWorldData data = MageArenaWorldData.get(server);
		var worldCfg = ConfigManager.get().world;

		FlagSite originalSite = data.findFlagSite(1).orElseThrow();
		List<DungeonState> originalDungeons = data.dungeons().stream().filter(d -> d.flagIndex() == 1).toList();
		String jobName = FlagSiteGenerator.jobNameFor(1);
		PlacementJobState originalJob = data.findPlacementJob(jobName).orElse(null);
		int oldPlanOps = worldCfg.naturalPlanMaxOperationsPerTick;
		int oldPlanMs = worldCfg.naturalPlanTimeBudgetMillis;
		int oldPlaceOps = worldCfg.maxBlocksPerPlacementTick;
		int oldPlaceMs = worldCfg.placementTimeBudgetMillis;

		ServerPlayer player = h.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		BlockPos testOrigin = h.absolutePos(new BlockPos(2, 64, 2));
		BlockPos farUntouched = testOrigin.offset(2048, 0, 2048);
		BlockPos zombiePos = h.absolutePos(new BlockPos(6, 65, 6));
		BlockPos logPos = h.absolutePos(new BlockPos(8, 65, 6));

		for (int dx = -1; dx <= 3; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				level.setBlock(zombiePos.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 3);
				level.setBlock(zombiePos.offset(dx, 2, dz), Blocks.STONE.defaultBlockState(), 3);
			}
		}
		level.setBlock(logPos, Blocks.OAK_LOG.defaultBlockState(), 3);
		Zombie zombie = new Zombie(EntityTypes.ZOMBIE, level);
		zombie.setPos(zombiePos.getX() + 0.5, zombiePos.getY(), zombiePos.getZ() + 0.5);
		level.addFreshEntity(zombie);
		int initialZombieTicks = zombie.tickCount;

		worldCfg.naturalPlanMaxOperationsPerTick = 16;
		worldCfg.naturalPlanTimeBudgetMillis = 4;
		worldCfg.maxBlocksPerPlacementTick = 16;
		worldCfg.placementTimeBudgetMillis = 4;

		FlagSiteGenerator.clearTransient();
		PlacementScheduler.clear();
		data.removePlacementJob(jobName);
		data.removeDungeon(1, testOrigin);
		FlagSiteGenerator.register(1, HollowTitanOakLayout.STRUCTURE_ID, HollowTitanOakBuilder.PROVIDER);
		data.updateFlagSite(new FlagSite(1, "hollow_titan_oak", level.dimension().identifier().toString(),
				testOrigin.getX(), testOrigin.getY(), testOrigin.getZ(), "minecraft:forest", false, false, false,
				FlagSite.STATE_UNPLACED, ""));

		FlagSiteGenerator.TeleportRequestResult first = FlagSiteGenerator.requestTeleportToFlag(player, level, 1);
		FlagSite afterFirst = data.findFlagSite(1).orElseThrow();
		boolean jobInFlight = HollowTitanOakBuilder.PROVIDER.isPendingNatural(jobName)
				|| PlacementScheduler.hasJob(jobName);
		FlagSiteGenerator.TeleportRequestResult second = FlagSiteGenerator.requestTeleportToFlag(player, level, 1);

		h.assertTrue(first.status() == FlagSiteGenerator.TeleportRequestStatus.STARTED_GENERATION,
				"First tp_flag request must start async generation, got " + first.status());
		h.assertTrue(afterFirst.isPlacing() && !afterFirst.isPlaced(),
				"tp_flag must leave Flag 1 in PLACING state instead of stamping synchronously");
		h.assertTrue(jobInFlight, "tp_flag must enqueue an async natural job or placement job");
		h.assertTrue(!level.isLoaded(farUntouched), "tp_flag must never force-load unrelated chunks");
		h.assertTrue(second.status() == FlagSiteGenerator.TeleportRequestStatus.ALREADY_IN_PROGRESS,
				"Repeated tp_flag request must deduplicate instead of cancelling/restarting, got " + second.status());
		if (!first.awaitingArrival()) {
			h.assertTrue(player.blockPosition().distSqr(first.landing()) <= 9.0,
					"Loaded landing must teleport player safely to Hollow Titan Oak entrance");
		} else {
			h.assertTrue(FlagSiteGenerator.hasPendingTeleport(player.getUUID()),
					"Unloaded landing must register a pending teleport request");
		}

		h.runAfterDelay(10, () -> {
			level.destroyBlock(logPos, true, player);
			h.runAfterDelay(4, () -> {
				try {
					FlagSite duringGen = data.findFlagSite(1).orElseThrow();
					h.assertTrue(zombie.isAlive() && zombie.tickCount > initialZombieTicks,
							"Entities must keep ticking while S17 generates asynchronously");
					List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class,
							AABB.ofSize(Vec3.atCenterOf(logPos), 5.0, 5.0, 5.0));
					h.assertTrue(!drops.isEmpty(),
							"Breaking a block during S17 generation must produce item drops");
					h.assertTrue(duringGen.isPlacing() && !duringGen.isPlaced(),
							"Hollow Titan Oak must progress across ticks instead of completing instantly");
				} finally {
					zombie.discard();
					for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class,
							AABB.ofSize(Vec3.atCenterOf(logPos), 6.0, 6.0, 6.0))) {
						item.discard();
					}
					restoreFlag1State(data, player, jobName, originalSite, originalDungeons, originalJob);
					worldCfg.naturalPlanMaxOperationsPerTick = oldPlanOps;
					worldCfg.naturalPlanTimeBudgetMillis = oldPlanMs;
					worldCfg.maxBlocksPerPlacementTick = oldPlaceOps;
					worldCfg.placementTimeBudgetMillis = oldPlaceMs;
				}
				h.succeed();
			});
		});
	}

	@GameTest(environment = TP_FLAG_ENV, maxTicks = 40)
	public void s17_tp_flag_unloaded_chunk_defers_without_force_loading_and_cleans_up(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		FlagChainService.ensureInitialized(server);
		MageArenaWorldData data = MageArenaWorldData.get(server);

		FlagSite originalSite = data.findFlagSite(1).orElseThrow();
		List<DungeonState> originalDungeons = data.dungeons().stream().filter(d -> d.flagIndex() == 1).toList();
		String jobName = FlagSiteGenerator.jobNameFor(1);
		PlacementJobState originalJob = data.findPlacementJob(jobName).orElse(null);

		ServerPlayer player = h.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		BlockPos farOrigin = new BlockPos(4096, 64, 4096);
		if (level.isLoaded(farOrigin)) {
			farOrigin = new BlockPos(8192, 64, 8192);
		}
		AtomicInteger scheduleCalls = new AtomicInteger();
		AtomicInteger immediateCalls = new AtomicInteger();
		AtomicInteger cancelCalls = new AtomicInteger();

		try {
			FlagSiteGenerator.clearTransient();
			PlacementScheduler.clear();
			data.removePlacementJob(jobName);
			data.updateFlagSite(new FlagSite(1, "hollow_titan_oak", level.dimension().identifier().toString(),
					farOrigin.getX(), farOrigin.getY(), farOrigin.getZ(), "minecraft:forest", false, false, false,
					FlagSite.STATE_UNPLACED, ""));
			FlagSiteGenerator.register(1, HollowTitanOakLayout.STRUCTURE_ID,
					countingProvider(scheduleCalls, immediateCalls, cancelCalls));

			FlagSiteGenerator.TeleportRequestResult first = FlagSiteGenerator.requestTeleportToFlag(player, level, 1);
			h.assertTrue(first.status() == FlagSiteGenerator.TeleportRequestStatus.STARTED_GENERATION,
					"Unloaded origin tp_flag must report STARTED_GENERATION");
			h.assertTrue(first.awaitingArrival(), "Unloaded origin must defer arrival asynchronously");
			h.assertTrue(!level.isLoaded(farOrigin), "tp_flag must NOT force-load farOrigin synchronously");
			h.assertTrue(FlagSiteGenerator.hasPendingTeleport(player.getUUID()),
					"Pending teleport must be tracked for player");
			h.assertTrue(FlagSiteGenerator.pendingTeleportCount() == 1,
					"Expected exactly 1 pending teleport");
			h.assertTrue(scheduleCalls.get() == 0 && immediateCalls.get() == 0 && cancelCalls.get() == 0,
					"Unloaded origin must neither schedule immediately nor run buildImmediate/cancel");

			FlagSiteGenerator.TeleportRequestResult duplicate = FlagSiteGenerator.requestTeleportToFlag(player, level, 1);
			h.assertTrue(duplicate.status() == FlagSiteGenerator.TeleportRequestStatus.ALREADY_IN_PROGRESS,
					"Repeated unloaded tp_flag request must deduplicate");
			h.assertTrue(FlagSiteGenerator.pendingTeleportCount() == 1,
					"Deduplicated request must keep pending count at 1");

			FlagSiteGenerator.onPlayerDisconnect(player.getUUID());
			h.assertTrue(!FlagSiteGenerator.hasPendingTeleport(player.getUUID())
					&& FlagSiteGenerator.pendingTeleportCount() == 0,
					"Disconnect must clear pending teleport and release its chunk ticket");
		} finally {
			restoreFlag1State(data, player, jobName, originalSite, originalDungeons, originalJob);
		}
		h.succeed();
	}

	@GameTest(environment = TP_FLAG_ENV, maxTicks = 60)
	public void s17_tp_flag_reuses_placing_job_and_never_regenerates_cleared(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		FlagChainService.ensureInitialized(server);
		MageArenaWorldData data = MageArenaWorldData.get(server);
		var worldCfg = ConfigManager.get().world;

		FlagSite originalSite = data.findFlagSite(1).orElseThrow();
		List<DungeonState> originalDungeons = data.dungeons().stream().filter(d -> d.flagIndex() == 1).toList();
		String jobName = FlagSiteGenerator.jobNameFor(1);
		PlacementJobState originalJob = data.findPlacementJob(jobName).orElse(null);
		int oldPlaceOps = worldCfg.maxBlocksPerPlacementTick;
		int oldPlaceMs = worldCfg.placementTimeBudgetMillis;

		ServerPlayer player = h.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		BlockPos testOrigin = h.absolutePos(new BlockPos(10, 64, 10));
		AtomicInteger scheduleCalls = new AtomicInteger();
		AtomicInteger immediateCalls = new AtomicInteger();
		AtomicInteger cancelCalls = new AtomicInteger();

		try {
			worldCfg.maxBlocksPerPlacementTick = 2;
			worldCfg.placementTimeBudgetMillis = 50;
			FlagSiteGenerator.clearTransient();
			PlacementScheduler.clear();
			data.removePlacementJob(jobName);
			FlagSiteGenerator.register(1, HollowTitanOakLayout.STRUCTURE_ID,
					countingProvider(scheduleCalls, immediateCalls, cancelCalls));

			// Part A: Resume persisted PLACING job without replanning or cancelling.
			List<BlockOp> ops = List.of(
					new BlockOp(testOrigin.above(1), Blocks.COBBLESTONE.defaultBlockState()),
					new BlockOp(testOrigin.above(2), Blocks.COBBLESTONE.defaultBlockState()),
					new BlockOp(testOrigin.above(3), Blocks.COBBLESTONE.defaultBlockState()),
					new BlockOp(testOrigin.above(4), Blocks.COBBLESTONE.defaultBlockState()));
			for (BlockOp op : ops) {
				level.setBlock(op.pos(), Blocks.AIR.defaultBlockState(), 3);
			}
			data.updateFlagSite(new FlagSite(1, "hollow_titan_oak", level.dimension().identifier().toString(),
					testOrigin.getX(), testOrigin.getY(), testOrigin.getZ(), "minecraft:forest", false, false, false,
					FlagSite.STATE_PLACING, HollowTitanOakLayout.STRUCTURE_ID));
			data.putPlacementJob(new PlacementJobState(jobName, level.dimension().identifier().toString(),
					1, testOrigin, ops));

			FlagSiteGenerator.requestTeleportToFlag(player, level, 1);
			h.assertTrue(scheduleCalls.get() == 0 && immediateCalls.get() == 0 && cancelCalls.get() == 0,
					"Resuming a PLACING site must never replan, cancel, or call buildImmediate");
			h.assertTrue(PlacementScheduler.hasJob(jobName),
					"Resumed PLACING job must be active in PlacementScheduler");

			PlacementScheduler.tick(server);
			h.assertTrue(countCobble(level, ops) == 2,
					"Placement tick must honor maxBlocksPerPlacementTick=2");
			h.assertTrue(data.findPlacementJob(jobName).orElseThrow().remainingOps().size() == 2,
					"Durable placement queue must retain remaining 2 ops mid-placement");
			h.assertTrue(data.findFlagSite(1).orElseThrow().isPlacing(),
					"Site must remain PLACING until final op finishes");

			PlacementScheduler.tick(server);
			h.assertTrue(countCobble(level, ops) == 4, "Second tick must place final 2 ops");
			h.assertTrue(data.findPlacementJob(jobName).isEmpty(), "Completed job snapshot must be removed");
			h.assertTrue(data.findFlagSite(1).orElseThrow().isPlaced(), "Completed site must transition to PLACED");

			// Part B: Cleared dungeon site must never regenerate or overwrite.
			scheduleCalls.set(0);
			immediateCalls.set(0);
			cancelCalls.set(0);
			data.updateFlagSite(new FlagSite(1, "hollow_titan_oak", level.dimension().identifier().toString(),
					testOrigin.getX(), testOrigin.getY(), testOrigin.getZ(), "minecraft:forest", false, true, true,
					FlagSite.STATE_PLACED, HollowTitanOakLayout.STRUCTURE_ID));
			FlagSiteGenerator.TeleportRequestResult clearedRes = FlagSiteGenerator.requestTeleportToFlag(player, level, 1);
			h.assertTrue(clearedRes.status() == FlagSiteGenerator.TeleportRequestStatus.TELEPORTED_EXISTING,
					"Cleared site must report TELEPORTED_EXISTING");
			h.assertTrue(scheduleCalls.get() == 0 && immediateCalls.get() == 0 && cancelCalls.get() == 0,
					"Cleared site must NEVER regenerate or call buildImmediate");
			h.assertTrue(!PlacementScheduler.hasJob(jobName) && data.findFlagSite(1).orElseThrow().clearedOnce(),
					"Cleared flag must remain clearedOnce with no active job");
		} finally {
			worldCfg.maxBlocksPerPlacementTick = oldPlaceOps;
			worldCfg.placementTimeBudgetMillis = oldPlaceMs;
			restoreFlag1State(data, player, jobName, originalSite, originalDungeons, originalJob);
		}
		h.succeed();
	}

	@GameTest(environment = TP_FLAG_ENV, maxTicks = 60)
	public void s17_natural_plan_and_placement_budgets_respected_and_s13_deferral_intact(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var server = level.getServer();
		FlagChainService.ensureInitialized(server);
		MageArenaWorldData data = MageArenaWorldData.get(server);
		var worldCfg = ConfigManager.get().world;

		FlagSite originalSite = data.findFlagSite(1).orElseThrow();
		List<DungeonState> originalDungeons = data.dungeons().stream().filter(d -> d.flagIndex() == 1).toList();
		String flagJobName = FlagSiteGenerator.jobNameFor(1);
		PlacementJobState originalJob = data.findPlacementJob(flagJobName).orElse(null);
		int oldPlaceOps = worldCfg.maxBlocksPerPlacementTick;
		int oldPlaceMs = worldCfg.placementTimeBudgetMillis;

		String timeJob = "s17_time_budget_test";
		String deferJob = "s17_unloaded_defer_test";
		BlockPos base = h.absolutePos(new BlockPos(14, 64, 14));
		BlockPos unloadedPos = new BlockPos(8192, 64, 8192);
		AtomicInteger scheduleCalls = new AtomicInteger();
		AtomicInteger immediateCalls = new AtomicInteger();
		AtomicInteger cancelCalls = new AtomicInteger();

		try {
			h.assertTrue(ConfigManager.tunables().find("world.naturalPlanMaxOperationsPerTick").isPresent(),
					"naturalPlanMaxOperationsPerTick tunable must be registered");
			h.assertTrue(ConfigManager.tunables().find("world.naturalPlanTimeBudgetMillis").isPresent(),
					"naturalPlanTimeBudgetMillis tunable must be registered");
			h.assertTrue(ConfigManager.tunables().find("world.maxBlocksPerPlacementTick").isPresent(),
					"maxBlocksPerPlacementTick tunable must be registered");
			h.assertTrue(ConfigManager.tunables().find("world.placementTimeBudgetMillis").isPresent(),
					"placementTimeBudgetMillis tunable must be registered");

			// 1. FoundationCursor stops at maxSteps budget.
			ProceduralBuilder.FoundationCursor cursor = new ProceduralBuilder.FoundationCursor(
					base.getX(), base.getZ(), base.getX() + 4, base.getZ() + 4, base.getY(), 6, level.getMinY() + 2);
			int steps = new ProceduralBuilder(new BuildBuffer(), 123L).adaptTerrainFoundation(
					level, cursor, Palette.single(Blocks.COBBLESTONE.defaultBlockState()), 5, Long.MAX_VALUE);
			h.assertTrue(steps == 5 && !cursor.isFinished(),
					"FoundationCursor must stop after exact maxSteps budget (got " + steps + ")");

			// 2. Placement time budget stops after 1 op when elapsed clock exceeds 1ms.
			PlacementScheduler.clear();
			worldCfg.maxBlocksPerPlacementTick = 10;
			worldCfg.placementTimeBudgetMillis = 1;
			BuildBuffer timeBuf = new BuildBuffer();
			List<BlockOp> timeOps = List.of(
					new BlockOp(base.above(1), Blocks.COBBLESTONE.defaultBlockState()),
					new BlockOp(base.above(2), Blocks.COBBLESTONE.defaultBlockState()),
					new BlockOp(base.above(3), Blocks.COBBLESTONE.defaultBlockState()));
			for (BlockOp op : timeOps) {
				level.setBlock(op.pos(), Blocks.AIR.defaultBlockState(), 3);
				timeBuf.set(op.pos(), op.state());
			}
			PlacementScheduler.enqueue(timeJob, level, timeBuf, null);
			AtomicLong fakeClock = new AtomicLong(0L);
			PlacementScheduler.tick(server, () -> fakeClock.getAndAdd(10_000_000L));
			h.assertTrue(countCobble(level, timeOps) == 1,
					"placementTimeBudgetMillis must stop placement after 1 op on clock overrun");
			PlacementScheduler.cancelJob(timeJob);

			// 3. Unloaded block op is deferred in durable queue without force-loading.
			if (!level.isLoaded(unloadedPos)) {
				worldCfg.maxBlocksPerPlacementTick = 2;
				worldCfg.placementTimeBudgetMillis = 50;
				BuildBuffer deferBuf = new BuildBuffer();
				List<BlockOp> loadedOps = List.of(
						new BlockOp(base.east(2).above(1), Blocks.COBBLESTONE.defaultBlockState()),
						new BlockOp(base.east(2).above(2), Blocks.COBBLESTONE.defaultBlockState()));
				for (BlockOp op : loadedOps) {
					level.setBlock(op.pos(), Blocks.AIR.defaultBlockState(), 3);
					deferBuf.set(op.pos(), op.state());
				}
				deferBuf.set(unloadedPos, Blocks.COBBLESTONE.defaultBlockState());
				PlacementScheduler.enqueueNatural(deferJob, level, base, 1, deferBuf, null);
				for (int i = 0; i < 4; i++) {
					PlacementScheduler.tick(server);
				}
				h.assertTrue(!level.isLoaded(unloadedPos),
						"PlacementScheduler must never force-load unloaded target chunk");
				h.assertTrue(countCobble(level, loadedOps) == 2,
						"Loaded ops must still complete even while an unloaded op is deferred");
				List<BlockOp> remaining = data.findPlacementJob(deferJob).orElseThrow().remainingOps();
				h.assertTrue(remaining.size() == 1 && remaining.get(0).pos().equals(unloadedPos),
						"Unloaded op must remain safely deferred in durable queue");
				PlacementScheduler.cancelJob(deferJob);
			}

			// 4. S13 CHUNK_LOAD deferral remains intact (never schedules inline or on same tick).
			FlagSiteGenerator.clearTransient();
			data.removePlacementJob(flagJobName);
			data.updateFlagSite(new FlagSite(1, "hollow_titan_oak", level.dimension().identifier().toString(),
					base.getX(), base.getY(), base.getZ(), "minecraft:forest", false, false, false,
					FlagSite.STATE_UNPLACED, ""));
			FlagSiteGenerator.register(1, HollowTitanOakLayout.STRUCTURE_ID,
					countingProvider(scheduleCalls, immediateCalls, cancelCalls));
			boolean queued = FlagSiteGenerator.onChunkLoad(level, base.getX() >> 4, base.getZ() >> 4);
			FlagSiteGenerator.onServerTickStart(server);
			h.assertTrue(queued && scheduleCalls.get() == 0,
					"S13 CHUNK_LOAD must defer scheduling past the callback tick");
			h.assertTrue(FlagSite.STATE_UNPLACED.equals(data.findFlagSite(1).orElseThrow().placementState()),
					"S13 CHUNK_LOAD must not mutate site state inline");

			h.runAfterDelay(4, () -> {
				try {
					h.assertTrue(scheduleCalls.get() == 1 && immediateCalls.get() == 0,
							"Deferred S13 CHUNK_LOAD must schedule exactly once on a later tick");
					h.assertTrue(data.findFlagSite(1).orElseThrow().isPlacing(),
							"Scheduled S13 site must transition to PLACING");
				} finally {
					PlacementScheduler.cancelJob(timeJob);
					PlacementScheduler.cancelJob(deferJob);
					worldCfg.maxBlocksPerPlacementTick = oldPlaceOps;
					worldCfg.placementTimeBudgetMillis = oldPlaceMs;
					restoreFlag1State(data, null, flagJobName, originalSite, originalDungeons, originalJob);
				}
				h.succeed();
			});
		} catch (RuntimeException ex) {
			PlacementScheduler.cancelJob(timeJob);
			PlacementScheduler.cancelJob(deferJob);
			worldCfg.maxBlocksPerPlacementTick = oldPlaceOps;
			worldCfg.placementTimeBudgetMillis = oldPlaceMs;
			restoreFlag1State(data, null, flagJobName, originalSite, originalDungeons, originalJob);
			throw ex;
		}
	}

	private static FlagSiteGenerator.StructureProvider countingProvider(AtomicInteger scheduleCalls,
			AtomicInteger immediateCalls, AtomicInteger cancelCalls) {
		return new FlagSiteGenerator.StructureProvider() {
			@Override
			public int schedule(String jobName, ServerLevel level, BlockPos origin, int flagIndex, long seed,
					LongConsumer onCompleteTotalMs) {
				scheduleCalls.incrementAndGet();
				return 1;
			}

			@Override
			public long buildImmediate(ServerLevel level, BlockPos origin, int flagIndex, long seed) {
				immediateCalls.incrementAndGet();
				return 0L;
			}

			@Override
			public boolean isPendingNatural(String jobName) {
				return false;
			}

			@Override
			public void cancelNatural(String jobName) {
				cancelCalls.incrementAndGet();
			}

			@Override
			public BlockPos entranceLanding(BlockPos origin) {
				return HollowTitanOakBuilder.PROVIDER.entranceLanding(origin);
			}
		};
	}

	private static int countCobble(ServerLevel level, List<BlockOp> ops) {
		int placed = 0;
		for (BlockOp op : ops) {
			if (level.getBlockState(op.pos()).is(Blocks.COBBLESTONE)) {
				placed++;
			}
		}
		return placed;
	}

	private static void restoreFlag1State(MageArenaWorldData data, ServerPlayer player, String jobName,
			FlagSite originalSite, List<DungeonState> originalDungeons, PlacementJobState originalJob) {
		if (player != null) {
			FlagSiteGenerator.onPlayerDisconnect(player.getUUID());
		}
		FlagSiteGenerator.clearTransient();
		PlacementScheduler.clear();
		data.removePlacementJob(jobName);
		if (originalJob != null) {
			data.putPlacementJob(originalJob);
		}
		for (DungeonState d : List.copyOf(data.dungeons())) {
			if (d.flagIndex() == 1) {
				data.removeDungeon(1, d.origin());
			}
		}
		for (DungeonState d : originalDungeons) {
			data.putDungeon(d);
		}
		data.updateFlagSite(originalSite);
		FlagSiteGenerator.register(1, HollowTitanOakLayout.STRUCTURE_ID, HollowTitanOakBuilder.PROVIDER);
	}
}
