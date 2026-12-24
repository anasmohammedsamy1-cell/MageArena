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

	/** Per-flag placeholder visual palette so each generated site looks distinct until S16–S21 replace it. */
	public record PaletteSet(
			String themeId,
			Palette<BlockState> walls,
			Palette<BlockState> floor,
			Palette<BlockState> ceiling,
			Palette<BlockState> accent,
			Palette<BlockState> foundation,
			BlockState lantern) {
	}

	public static final int FOOTPRINT_HALF_X = 6;
	public static final int FOOTPRINT_MIN_Z = -6;
	public static final int FOOTPRINT_MAX_Z = 44;
	private static final int MAX_FOUNDATION_DROP = 16;

	private TestDungeonBuilder() {
	}

	public static BlockPos footprintMin(BlockPos origin) {
		return origin.offset(-FOOTPRINT_HALF_X, 0, FOOTPRINT_MIN_Z);
	}

	public static BlockPos footprintMax(BlockPos origin) {
		return origin.offset(FOOTPRINT_HALF_X, 9, FOOTPRINT_MAX_Z);
	}

	/** Returns the safe entrance landing spot (facing +Z toward the arch and Talking Mirror). */
	public static BlockPos entranceLanding(BlockPos origin) {
		return origin.offset(0, 1, -4);
	}

	/** Distinct placeholder palettes for Flags 1–5 (swapped for real structures in S16–S21). */
	public static PaletteSet paletteForFlag(int flagIndex) {
		return switch (flagIndex) {
			case 1 -> new PaletteSet(
					"hollow_titan_oak",
					Palette.<BlockState>builder()
							.add(Blocks.STONE_BRICKS.defaultBlockState(), 5)
							.add(Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 4)
							.add(Blocks.OAK_PLANKS.defaultBlockState(), 2)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.COBBLESTONE.defaultBlockState(), 4)
							.add(Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 4)
							.add(Blocks.POLISHED_ANDESITE.defaultBlockState(), 2)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.DARK_OAK_PLANKS.defaultBlockState(), 5)
							.add(Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 5)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.DARK_OAK_LOG.defaultBlockState(), 3)
							.add(Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), 2)
							.build(),
					Palette.single(Blocks.MOSSY_COBBLESTONE.defaultBlockState()),
					Blocks.LANTERN.defaultBlockState());
			case 2 -> new PaletteSet(
					"sunken_toad_temple",
					Palette.<BlockState>builder()
							.add(Blocks.PRISMARINE_BRICKS.defaultBlockState(), 5)
							.add(Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 3)
							.add(Blocks.MUD_BRICKS.defaultBlockState(), 3)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.PRISMARINE.defaultBlockState(), 4)
							.add(Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 4)
							.add(Blocks.MUD_BRICKS.defaultBlockState(), 2)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.DARK_PRISMARINE.defaultBlockState(), 6)
							.add(Blocks.PRISMARINE_BRICKS.defaultBlockState(), 4)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.DARK_PRISMARINE.defaultBlockState(), 3)
							.add(Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), 2)
							.build(),
					Palette.single(Blocks.MUD_BRICKS.defaultBlockState()),
					Blocks.LANTERN.defaultBlockState());
			case 3 -> new PaletteSet(
					"crystal_cathedral",
					Palette.<BlockState>builder()
							.add(Blocks.CALCITE.defaultBlockState(), 5)
							.add(Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3)
							.add(Blocks.POLISHED_DIORITE.defaultBlockState(), 3)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 5)
							.add(Blocks.CALCITE.defaultBlockState(), 3)
							.add(Blocks.DIORITE.defaultBlockState(), 2)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 6)
							.add(Blocks.AMETHYST_BLOCK.defaultBlockState(), 2)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.AMETHYST_BLOCK.defaultBlockState(), 3)
							.add(Blocks.QUARTZ_BRICKS.defaultBlockState(), 3)
							.build(),
					Palette.single(Blocks.DEEPSLATE.defaultBlockState()),
					Blocks.LANTERN.defaultBlockState());
			case 4 -> new PaletteSet(
					"lava_castle",
					Palette.<BlockState>builder()
							.add(Blocks.NETHER_BRICKS.defaultBlockState(), 6)
							.add(Blocks.RED_NETHER_BRICKS.defaultBlockState(), 3)
							.add(Blocks.CRACKED_NETHER_BRICKS.defaultBlockState(), 2)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.POLISHED_BLACKSTONE.defaultBlockState(), 5)
							.add(Blocks.BASALT.defaultBlockState(), 3)
							.add(Blocks.NETHER_BRICKS.defaultBlockState(), 2)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.RED_NETHER_BRICKS.defaultBlockState(), 5)
							.add(Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 5)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.CHISELED_NETHER_BRICKS.defaultBlockState(), 3)
							.add(Blocks.GOLD_BLOCK.defaultBlockState(), 1)
							.add(Blocks.MAGMA_BLOCK.defaultBlockState(), 1)
							.build(),
					Palette.single(Blocks.NETHER_BRICKS.defaultBlockState()),
					Blocks.SOUL_LANTERN.defaultBlockState());
			case 5 -> new PaletteSet(
					"mausoleum_catacombs",
					Palette.<BlockState>builder()
							.add(Blocks.DEEPSLATE_TILES.defaultBlockState(), 6)
							.add(Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3)
							.add(Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState(), 2)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.POLISHED_BASALT.defaultBlockState(), 4)
							.add(Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 4)
							.add(Blocks.TUFF.defaultBlockState(), 2)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.DEEPSLATE_TILES.defaultBlockState(), 6)
							.add(Blocks.BONE_BLOCK.defaultBlockState(), 2)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.CHISELED_DEEPSLATE.defaultBlockState(), 3)
							.add(Blocks.BONE_BLOCK.defaultBlockState(), 2)
							.build(),
					Palette.single(Blocks.COBBLED_DEEPSLATE.defaultBlockState()),
					Blocks.SOUL_LANTERN.defaultBlockState());
			default -> new PaletteSet(
					"default_test",
					Palette.<BlockState>builder()
							.add(Blocks.STONE_BRICKS.defaultBlockState(), 6)
							.add(Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 2)
							.add(Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 2)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.POLISHED_ANDESITE.defaultBlockState(), 5)
							.add(Blocks.COBBLESTONE.defaultBlockState(), 3)
							.add(Blocks.STONE_BRICKS.defaultBlockState(), 2)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 5)
							.add(Blocks.STONE_BRICKS.defaultBlockState(), 5)
							.build(),
					Palette.<BlockState>builder()
							.add(Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), 3)
							.add(Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 2)
							.build(),
					Palette.single(Blocks.COBBLESTONE.defaultBlockState()),
					Blocks.LANTERN.defaultBlockState());
		};
	}

	/** Plans the entire 3-chamber test dungeon into a {@link BuildBuffer} and prepares its initial {@link DungeonState}. */
	public static BuildResult plan(ServerLevel level, BlockPos origin, int flagIndex, long seed) {
		long startNs = System.nanoTime();
		BuildBuffer buffer = new BuildBuffer();
		ProceduralBuilder b = new ProceduralBuilder(buffer, seed);
		PaletteSet pal = paletteForFlag(flagIndex);

		// Entrance courtyard (south of room 1) with clear headroom so terrain never buries the gate/mirror.
		BlockPos courtyardStart = origin.offset(0, 0, FOOTPRINT_MIN_Z);
		b.fillBox(origin.getX() - 4, origin.getY(), courtyardStart.getZ(),
				origin.getX() + 4, origin.getY(), origin.getZ(), pal.floor());
		b.fillBox(origin.getX() - 4, origin.getY() + 1, courtyardStart.getZ(),
				origin.getX() + 4, origin.getY() + 6, origin.getZ() - 1,
				Palette.single(Blocks.AIR.defaultBlockState()));
		b.arch(origin.offset(0, 1, 0), 3, 1, 1, false, pal.accent());

		// Talking Mirror prop beside the entrance gate.
		BlockPos mirrorPos = origin.offset(3, 1, -2);
		buffer.set(mirrorPos.below(), pal.accent().pickAt(seed, mirrorPos.getX(), mirrorPos.getY() - 1, mirrorPos.getZ()));
		buffer.set(mirrorPos, MageBlocks.TALKING_MIRROR.defaultBlockState()
				.setValue(TalkingMirrorBlock.FACING, Direction.NORTH));

		// Three modular combat/seal chambers along +Z.
		List<RoomPiece> pieces = List.of(
				new RoomPiece("seal_chamber_1", 5, 10, 6, pal.walls(), pal.floor(), pal.ceiling(), pal.accent()),
				new RoomPiece("seal_chamber_2", 5, 10, 6, pal.walls(), pal.floor(), pal.ceiling(), pal.accent()),
				new RoomPiece("boss_sanctum", 6, 12, 7, pal.ceiling(), pal.floor(), pal.ceiling(), pal.accent())
		);
		List<ModularLayout.PlacedRoom> rooms = ModularLayout.assembleLinear(b, origin, pieces, 2, seed);

		// Lighting lanterns in each chamber corner.
		for (ModularLayout.PlacedRoom room : rooms) {
			BlockPos c = room.center();
			buffer.set(c.offset(-3, 3, -3), pal.lantern());
			buffer.set(c.offset(3, 3, -3), pal.lantern());
			buffer.set(c.offset(-3, 3, 3), pal.lantern());
			buffer.set(c.offset(3, 3, 3), pal.lantern());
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

		buffer.set(altarPos.below(), pal.accent().pickAt(seed, altarPos.getX(), altarPos.getY() - 1, altarPos.getZ()));
		buffer.set(altarPos, MageBlocks.FLAG_ALTAR.defaultBlockState()
				.setValue(FlagAltarBlock.ACTIVE, false)
				.setValue(FlagAltarBlock.RISE_STAGE, 0));

		buffer.set(chestPos.below(), pal.accent().pickAt(seed, chestPos.getX(), chestPos.getY() - 1, chestPos.getZ()));
		buffer.set(chestPos, MageBlocks.DUNGEON_CHEST.defaultBlockState()
				.setValue(DungeonChestBlock.UNLOCKED, false));

		// Exit iron bars on north wall of sanctum (open once boss dies).
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = 0; dy <= 2; dy++) {
				buffer.set(exitGateCenter.offset(dx, dy, 0), Blocks.IRON_BARS.defaultBlockState());
			}
		}

		// Adapt foundation under the footprint (up to 16 blocks down over uneven terrain or Nether ledges).
		int endZ = sanctum.end().getZ();
		b.adaptTerrainFoundation(level, origin.getX() - FOOTPRINT_HALF_X, courtyardStart.getZ(),
				origin.getX() + FOOTPRINT_HALF_X, endZ, origin.getY(), MAX_FOUNDATION_DROP,
				pal.foundation());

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

	/** Schedules chunk-safe placement for dev {@code /mage place test_dungeon} and replaces flag state. */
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

	/** Schedules idempotent chunk-safe placement at a natural flag site without clobbering a cleared dungeon. */
	public static int scheduleNatural(String jobName, ServerLevel level, BlockPos origin, int flagIndex, long seed,
			LongConsumer onCompleteTotalMs) {
		BuildResult result = plan(level, origin, flagIndex, seed);
		MageArenaWorldData.get(level.getServer()).putNaturalDungeon(result.state());
		return PlacementScheduler.enqueueIfAbsent(jobName, level, result.buffer(),
				placeMs -> {
					if (onCompleteTotalMs != null) {
						onCompleteTotalMs.accept(result.buildMathMs() + placeMs);
					}
				});
	}

	/** Immediately stamps a natural flag-site dungeon into already-loaded chunks (never clobbers cleared state). */
	public static long buildImmediateNatural(ServerLevel level, BlockPos origin, int flagIndex, long seed) {
		BuildResult result = plan(level, origin, flagIndex, seed);
		long stampMs = result.buffer().stampImmediate(level);
		MageArenaWorldData.get(level.getServer()).putNaturalDungeon(result.state());
		return result.buildMathMs() + stampMs;
	}

	/** Immediately stamps the dungeon in loaded chunks (used by GameTests). Returns total elapsed ms. */
	public static long buildImmediate(ServerLevel level, BlockPos origin, int flagIndex, long seed) {
		BuildResult result = plan(level, origin, flagIndex, seed);
		long stampMs = result.buffer().stampImmediate(level);
		MageArenaWorldData.get(level.getServer()).replaceDungeonForFlag(result.state());
		return result.buildMathMs() + stampMs;
	}
}
