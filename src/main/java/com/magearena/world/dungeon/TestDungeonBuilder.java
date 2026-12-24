package com.magearena.world.dungeon;

import com.magearena.block.DungeonChestBlock;
import com.magearena.block.FlagAltarBlock;
import com.magearena.block.MageBlocks;
import com.magearena.block.TalkingMirrorBlock;
import com.magearena.config.ConfigManager;
import com.magearena.world.MageArenaWorldData;
import com.magearena.world.build.BuildBuffer;
import com.magearena.world.build.ModularLayout;
import com.magearena.world.build.Palette;
import com.magearena.world.build.PlacementScheduler;
import com.magearena.world.build.ProceduralBuilder;
import com.magearena.world.build.RoomPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.function.LongConsumer;

/**
 * Builds the S05 3-chamber placeholder test dungeon using the procedural authoring toolkit.
 * Uses vanilla placeholder stone/deepslate palettes, vanilla mobs, and a placeholder boss.
 * Replaced by the 5 bespoke Flag Dungeons in S16–S21.
 */
public final class TestDungeonBuilder {
	public record BuildResult(BuildBuffer buffer, DungeonState state, long buildMathMs) {
	}

	private TestDungeonBuilder() {
	}

	/** Plans the entire 3-chamber test dungeon into a {@link BuildBuffer} and prepares its initial {@link DungeonState}. */
	public static BuildResult plan(ServerLevel level, BlockPos origin, int flagIndex, long seed) {
		long startNs = System.nanoTime();
		BuildBuffer buffer = new BuildBuffer();
		ProceduralBuilder b = new ProceduralBuilder(buffer, seed);

		Palette<BlockState> wallPal = Palette.<BlockState>builder()
				.add(Blocks.STONE_BRICKS.defaultBlockState(), 6)
				.add(Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 2)
				.add(Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 2)
				.build();
		Palette<BlockState> floorPal = Palette.<BlockState>builder()
				.add(Blocks.POLISHED_ANDESITE.defaultBlockState(), 5)
				.add(Blocks.COBBLESTONE.defaultBlockState(), 3)
				.add(Blocks.STONE_BRICKS.defaultBlockState(), 2)
				.build();
		Palette<BlockState> ceilPal = Palette.<BlockState>builder()
				.add(Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 5)
				.add(Blocks.STONE_BRICKS.defaultBlockState(), 5)
				.build();
		Palette<BlockState> accentPal = Palette.<BlockState>builder()
				.add(Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), 3)
				.add(Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 2)
				.build();

		// Entrance courtyard (south of room 1).
		BlockPos courtyardStart = origin.offset(0, 0, -6);
		b.fillBox(origin.getX() - 4, origin.getY(), courtyardStart.getZ(),
				origin.getX() + 4, origin.getY(), origin.getZ(), floorPal);
		b.fillBox(origin.getX() - 4, origin.getY() + 1, courtyardStart.getZ(),
				origin.getX() + 4, origin.getY() + 5, origin.getZ() - 1,
				Palette.single(Blocks.AIR.defaultBlockState()));
		b.arch(origin.offset(0, 1, 0), 3, 1, 1, false, accentPal);

		// Talking Mirror prop beside the entrance gate.
		BlockPos mirrorPos = origin.offset(3, 1, -2);
		buffer.set(mirrorPos.below(), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
		buffer.set(mirrorPos, MageBlocks.TALKING_MIRROR.defaultBlockState()
				.setValue(TalkingMirrorBlock.FACING, Direction.NORTH));

		// Three modular combat/seal chambers along +Z.
		List<RoomPiece> pieces = List.of(
				new RoomPiece("seal_chamber_1", 5, 10, 6, wallPal, floorPal, ceilPal, accentPal),
				new RoomPiece("seal_chamber_2", 5, 10, 6, wallPal, floorPal, ceilPal, accentPal),
				new RoomPiece("boss_sanctum", 6, 12, 7, ceilPal, floorPal, ceilPal, accentPal)
		);
		List<ModularLayout.PlacedRoom> rooms = ModularLayout.assembleLinear(b, origin, pieces, 2, seed);

		// Lighting lanterns in each chamber corner.
		for (ModularLayout.PlacedRoom room : rooms) {
			BlockPos c = room.center();
			buffer.set(c.offset(-3, 3, -3), Blocks.LANTERN.defaultBlockState());
			buffer.set(c.offset(3, 3, -3), Blocks.LANTERN.defaultBlockState());
			buffer.set(c.offset(-3, 3, 3), Blocks.LANTERN.defaultBlockState());
			buffer.set(c.offset(3, 3, 3), Blocks.LANTERN.defaultBlockState());
		}

		// Entrance iron-bar gate (closed until player meets flag gate rule).
		BlockPos gateCenter = origin.offset(0, 1, 0);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = 0; dy <= 2; dy++) {
				buffer.set(gateCenter.offset(dx, dy, 0), Blocks.IRON_BARS.defaultBlockState());
			}
		}

		// Boss sanctum furnishings: Flag Altar, locked Dungeon Chest, and Exit Arch.
		ModularLayout.PlacedRoom sanctum = rooms.get(rooms.size() - 1);
		BlockPos bossSpawnPos = sanctum.center();
		BlockPos altarPos = sanctum.end().offset(0, 1, -2);
		BlockPos chestPos = altarPos.offset(2, 0, 0);
		BlockPos exitGateCenter = sanctum.end().offset(0, 1, 0);

		buffer.set(altarPos.below(), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
		buffer.set(altarPos, MageBlocks.FLAG_ALTAR.defaultBlockState()
				.setValue(FlagAltarBlock.ACTIVE, false)
				.setValue(FlagAltarBlock.RISE_STAGE, 0));

		buffer.set(chestPos.below(), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
		buffer.set(chestPos, MageBlocks.DUNGEON_CHEST.defaultBlockState()
				.setValue(DungeonChestBlock.UNLOCKED, false));

		// Exit iron bars on north wall of sanctum (open once boss dies).
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = 0; dy <= 2; dy++) {
				buffer.set(exitGateCenter.offset(dx, dy, 0), Blocks.IRON_BARS.defaultBlockState());
			}
		}

		// Adapt foundation under the footprint (up to 6 blocks down over uneven terrain).
		int endZ = sanctum.end().getZ();
		b.adaptTerrainFoundation(level, origin.getX() - 6, courtyardStart.getZ(),
				origin.getX() + 6, endZ, origin.getY(), 6,
				Palette.single(Blocks.COBBLESTONE.defaultBlockState()));

		List<DungeonState.ChamberState> chambers = List.of(
				new DungeonState.ChamberState(1, rooms.get(0).center(), 0, 2, true, false, List.of()),
				new DungeonState.ChamberState(2, rooms.get(1).center(), 0, 2, true, false, List.of()),
				new DungeonState.ChamberState(3, rooms.get(2).center(), 0, 2, true, false, List.of())
		);
		DungeonState.LayoutPositions positions = new DungeonState.LayoutPositions(
				gateCenter, mirrorPos, bossSpawnPos, altarPos, chestPos, exitGateCenter);
		int detectRadius = (int) Math.round(ConfigManager.get().world.dungeonDetectRadius);
		DungeonState state = new DungeonState(
				flagIndex,
				level.dimension().identifier().toString(),
				origin.immutable(),
				Math.max(16, detectRadius),
				false, false, false, false, false, false, 0,
				level.getGameTime(),
				"",
				chambers,
				positions);

		long ms = (System.nanoTime() - startNs) / 1_000_000L;
		return new BuildResult(buffer, state, ms);
	}

	/** Schedules chunk-safe placement via {@link PlacementScheduler} and registers the dungeon state. */
	public static int schedule(ServerLevel level, BlockPos origin, int flagIndex, long seed,
			LongConsumer onCompleteTotalMs) {
		BuildResult result = plan(level, origin, flagIndex, seed);
		MageArenaWorldData.get(level.getServer()).replaceDungeonForFlag(result.state());
		return PlacementScheduler.enqueue("test_dungeon_flag_" + flagIndex, level, result.buffer(),
				placeMs -> {
					if (onCompleteTotalMs != null) {
						onCompleteTotalMs.accept(result.buildMathMs() + placeMs);
					}
				});
	}

	/** Immediately stamps the dungeon in loaded chunks (used by GameTests). Returns total elapsed ms. */
	public static long buildImmediate(ServerLevel level, BlockPos origin, int flagIndex, long seed) {
		BuildResult result = plan(level, origin, flagIndex, seed);
		long stampMs = result.buffer().stampImmediate(level);
		MageArenaWorldData.get(level.getServer()).replaceDungeonForFlag(result.state());
		return result.buildMathMs() + stampMs;
	}
}
