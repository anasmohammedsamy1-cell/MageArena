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
import com.magearena.world.dungeon.DungeonEngine;
import com.magearena.world.dungeon.DungeonRules;
import com.magearena.world.dungeon.DungeonState;
import com.magearena.world.dungeon.FlagSiteGenerator;
import com.magearena.world.dungeon.oak.HollowTitanOakBuilder;
import com.magearena.world.dungeon.oak.HollowTitanOakLayout;
import com.magearena.world.flag.FlagProgress;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Isolated GameTests for S17: Hollow Titan Oak (Flag Dungeon 1) and Ancient Treant boss.
 */
public class S17HollowTitanOakGameTests {
	private static final String ENV = "mage_arena_gametest:s17_hollow_titan_oak";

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
		ServerPlayer player = (ServerPlayer) h.makeMockPlayer(GameType.SURVIVAL);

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
		var enc = DungeonState.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, state);
		h.assertTrue(enc.result().isPresent(), "DungeonState must encode cleanly");
		var dec = DungeonState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, enc.result().get());
		h.assertTrue(dec.result().isPresent(), "DungeonState must decode cleanly");
		DungeonState roundTripped = dec.result().get();
		h.assertTrue(roundTripped.isHollowTitanOak(), "structureId must survive codec round-trip");
		h.assertTrue(roundTripped.nestSpawners().size() == 3, "nestSpawners must survive codec round-trip");
		h.assertTrue(roundTripped.totalSealCount() == 5, "5 chambers must survive codec round-trip");
		h.succeed();
	}
}
