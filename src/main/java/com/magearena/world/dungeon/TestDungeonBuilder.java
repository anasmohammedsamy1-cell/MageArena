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
import net.minecraft.util.Util;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.LongConsumer;

/**
 * Builds the S05 3-chamber placeholder test dungeon using the procedural authoring toolkit.
 * Uses vanilla placeholder stone/deepslate palettes, vanilla mobs, and a placeholder boss.
 * Replaced by the 5 bespoke Flag Dungeons in S16–S21.
 */
public final class TestDungeonBuilder {
	public record BuildResult(BuildBuffer buffer, DungeonState state, long buildMathMs) {
	}

	/** Terrain-only inputs kept separate from the deterministic geometry plan. */
	public record FoundationSpec(int minX, int minZ, int maxX, int maxZ, int floorY, int maxDrop,
			Palette<BlockState> foundation) {
	}

	/** Immutable geometry result produced without accessing a ServerLevel. */
	public record GeometryPlan(BuildBuffer buffer, DungeonState state, FoundationSpec foundation,
			long buildMathMs) {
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

	private static final ConcurrentMap<String, PendingNatural> PENDING_NATURAL = new ConcurrentHashMap<>();

	private static final class PendingNatural {
		final String jobName;
		final ServerLevel level;
		final BlockPos origin;
		final int flagIndex;
		final long seed;
		final int resolvedY;
		final String dimensionId;
		final long gameTime;
		final int detectRadius;
		final LongConsumer onComplete;
		final CompletableFuture<GeometryPlan> geometry;
		GeometryPlan plan;
		ProceduralBuilder foundationBuilder;
		ProceduralBuilder.FoundationCursor foundationCursor;
		long foundationStartNs;
		long foundationMs;

		PendingNatural(String jobName, ServerLevel level, BlockPos origin, int flagIndex, long seed,
				int resolvedY, LongConsumer onComplete) {
			this.jobName = jobName;
			this.level = level;
			this.origin = origin.immutable();
			this.flagIndex = flagIndex;
			this.seed = seed;
			this.resolvedY = resolvedY;
			this.dimensionId = level.dimension().identifier().toString();
			this.gameTime = level.getGameTime();
			this.detectRadius = (int) Math.round(ConfigManager.get().world.dungeonDetectRadius);
			this.onComplete = onComplete;
			this.geometry = CompletableFuture.supplyAsync(() -> planGeometry(
					dimensionId, gameTime, this.origin, flagIndex, seed, detectRadius), Util.backgroundExecutor());
		}
	}

	/** Clears transient asynchronous planning state on server stop; durable placement queues are separate. */
	public static void clearTransient() {
		for (PendingNatural pending : PENDING_NATURAL.values()) {
			pending.geometry.cancel(true);
		}
		PENDING_NATURAL.clear();
	}

	public static int pendingNaturalCount() {
		return PENDING_NATURAL.size();
	}

	public static boolean isPendingNatural(String jobName) {
		return PENDING_NATURAL.containsKey(jobName);
	}

	public static void cancelNatural(String jobName) {
		PendingNatural pending = PENDING_NATURAL.remove(jobName);
		if (pending != null) {
			pending.geometry.cancel(true);
		}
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
		GeometryPlan geometry = planGeometry(
				level.dimension().identifier().toString(), level.getGameTime(), origin, flagIndex, seed,
				(int) Math.round(ConfigManager.get().world.dungeonDetectRadius));
		FoundationSpec f = geometry.foundation();
		new ProceduralBuilder(geometry.buffer(), seed).adaptTerrainFoundation(level, f.minX(), f.minZ(),
				f.maxX(), f.maxZ(), f.floorY(), f.maxDrop(), f.foundation());
		long ms = (System.nanoTime() - startNs) / 1_000_000L;
		return new BuildResult(geometry.buffer(), geometry.state(), ms);
	}

	/** Pure deterministic geometry; no level, chunk, config, or world-data access is allowed here. */
	private static GeometryPlan planGeometry(String dimensionId, long gameTime, BlockPos origin,
			int flagIndex, long seed, int configuredDetectRadius) {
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

		// Terrain reads are deliberately excluded from the pure geometry plan.
		int endZ = sanctum.end().getZ();
		FoundationSpec foundation = new FoundationSpec(
				origin.getX() - FOOTPRINT_HALF_X, courtyardStart.getZ(),
				origin.getX() + FOOTPRINT_HALF_X, endZ, origin.getY(), MAX_FOUNDATION_DROP,
				pal.foundation());

		List<DungeonState.ChamberState> chambers = List.of(
				new DungeonState.ChamberState(1, rooms.get(0).center(), 0, 2, true, false, List.of()),
				new DungeonState.ChamberState(2, rooms.get(1).center(), 0, 2, true, false, List.of()),
				new DungeonState.ChamberState(3, rooms.get(2).center(), 0, 2, true, false, List.of())
		);
		DungeonState.LayoutPositions positions = new DungeonState.LayoutPositions(
				gateCenter, mirrorPos, bossSpawnPos, altarPos, chestPos, exitGateCenter);
		int detectRadius = Math.max(16, configuredDetectRadius);
		DungeonState state = new DungeonState(
				flagIndex,
				dimensionId,
				origin.immutable(),
				Math.max(16, detectRadius),
				false, false, false, false, false, false, 0,
				gameTime,
				"",
				chambers,
				positions);

		long ms = (System.nanoTime() - startNs) / 1_000_000L;
		return new GeometryPlan(buffer, state, foundation, ms);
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

	/** Starts deterministic geometry off-thread, then stages foundation and durable placement on-server. */
	public static int scheduleNatural(String jobName, ServerLevel level, BlockPos origin, int flagIndex, long seed,
			LongConsumer onCompleteTotalMs) {
		if (PENDING_NATURAL.containsKey(jobName) || PlacementScheduler.hasJob(jobName)) {
			return 0;
		}
		PendingNatural pending = new PendingNatural(jobName, level, origin, flagIndex, seed,
				origin.getY(), onCompleteTotalMs);
		PENDING_NATURAL.put(jobName, pending);
		// The real operation count is known only after foundation staging. FlagSiteGenerator treats
		// this positive start acknowledgement as an active job, not as a completed placement.
		return 1;
	}

	/** Advances natural plans with independent operation and elapsed-time budgets. Server thread only. */
	public static void tick(net.minecraft.server.MinecraftServer server) {
		if (!server.isSameThread()) {
			return;
		}
		long tickStartNs = System.nanoTime();
		var config = ConfigManager.get().world;
		long deadlineNs = tickStartNs + java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(
				Math.max(1, config.naturalPlanTimeBudgetMillis));
		int operationsLeft = Math.max(1, config.naturalPlanMaxOperationsPerTick);
		boolean processed = false;
		for (PendingNatural pending : PENDING_NATURAL.values()) {
			if (pending.level.getServer() != server) {
				continue;
			}
			if (operationsLeft <= 0 || (processed && System.nanoTime() >= deadlineNs)) {
				break;
			}
			processed = true;
			if (pending.plan == null) {
				if (!pending.geometry.isDone()) {
					continue;
				}
				try {
					pending.plan = pending.geometry.get();
				} catch (InterruptedException ex) {
					Thread.currentThread().interrupt();
					failNatural(pending, ex);
					continue;
				} catch (java.util.concurrent.ExecutionException ex) {
					failNatural(pending, ex.getCause() == null ? ex : ex.getCause());
					continue;
				}
				FoundationSpec f = pending.plan.foundation();
				pending.foundationBuilder = new ProceduralBuilder(pending.plan.buffer(), pending.seed);
				pending.foundationCursor = new ProceduralBuilder.FoundationCursor(
						f.minX(), f.minZ(), f.maxX(), f.maxZ(), f.floorY(), f.maxDrop(), pending.level.getMinY() + 1);
				pending.foundationStartNs = System.nanoTime();
			}

			FoundationSpec f = pending.plan.foundation();
			int steps = pending.foundationBuilder.adaptTerrainFoundation(pending.level,
					pending.foundationCursor, f.foundation(), operationsLeft, deadlineNs);
			operationsLeft -= steps;
			if (pending.foundationCursor.isFinished()) {
				pending.foundationMs = (System.nanoTime() - pending.foundationStartNs) / 1_000_000L;
				PENDING_NATURAL.remove(pending.jobName, pending);
				long buildMs = pending.plan.buildMathMs() + pending.foundationMs;
				BuildResult result = new BuildResult(pending.plan.buffer(), pending.plan.state(), buildMs);
				MageArenaWorldData.get(server).putNaturalDungeonIfAbsent(result.state());
				PlacementScheduler.enqueueNatural(pending.jobName, pending.level, pending.origin,
						pending.flagIndex, result.buffer(), placeMs -> {
							if (pending.onComplete != null) {
								pending.onComplete.accept(buildMs + placeMs);
							}
						});
			} else if (operationsLeft <= 0 || System.nanoTime() >= deadlineNs) {
				break;
			}
		}
	}

	private static void failNatural(PendingNatural pending, Throwable error) {
		if (!PENDING_NATURAL.remove(pending.jobName, pending)) {
			return;
		}
		com.magearena.MageArena.LOGGER.error("Natural planning failed for flag site #{}", pending.flagIndex, error);
		if (pending.onComplete != null) {
			// Negative elapsed time is an internal failure signal; it is never reported as a build duration.
			pending.onComplete.accept(-1L);
		}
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
