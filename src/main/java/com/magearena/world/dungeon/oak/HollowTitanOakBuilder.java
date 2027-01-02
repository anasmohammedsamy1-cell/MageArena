package com.magearena.world.dungeon.oak;

import com.magearena.MageArena;
import com.magearena.block.DungeonChestBlock;
import com.magearena.block.FlagAltarBlock;
import com.magearena.block.MageBlocks;
import com.magearena.block.TalkingMirrorBlock;
import com.magearena.config.ConfigManager;
import com.magearena.world.MageArenaWorldData;
import com.magearena.world.build.BuildBuffer;
import com.magearena.world.build.Palette;
import com.magearena.world.build.PlacementScheduler;
import com.magearena.world.build.ProceduralBuilder;
import com.magearena.world.dungeon.DungeonState;
import com.magearena.world.dungeon.FlagSiteGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.LongConsumer;

/**
 * Procedural builder and {@link FlagSiteGenerator.StructureProvider} for Flag Dungeon 1:
 * the Hollow Titan Oak ({@code ~130x130} footprint, {@code -40} roots to {@code +90} canopy).
 *
 * <p>Uses the existing off-thread planning + bounded on-server foundation cursor + durable
 * {@link PlacementScheduler} pipeline with zero forced chunk loads.
 */
public final class HollowTitanOakBuilder {
	public static final String STRUCTURE_ID = HollowTitanOakLayout.STRUCTURE_ID;
	private static final Identifier HIDDEN_LOOT_ID =
			Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "chests/hollow_titan_oak_hidden");

	public record BuildResult(BuildBuffer buffer, DungeonState state, List<BlockPos> hiddenChests, long buildMathMs) {
	}

	private record GeometryPlan(BuildBuffer buffer, DungeonState state, List<BlockPos> hiddenChests, long buildMathMs) {
	}

	private static final Palette<BlockState> BARK = Palette.<BlockState>builder()
			.add(Blocks.OAK_LOG.defaultBlockState(), 5)
			.add(Blocks.DARK_OAK_LOG.defaultBlockState(), 3)
			.add(Blocks.STRIPPED_OAK_WOOD.defaultBlockState(), 1)
			.build();
	private static final Palette<BlockState> INNER_WOOD = Palette.<BlockState>builder()
			.add(Blocks.OAK_PLANKS.defaultBlockState(), 5)
			.add(Blocks.SPRUCE_PLANKS.defaultBlockState(), 3)
			.add(Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 1)
			.build();
	private static final Palette<BlockState> BRIDGE_WOOD = Palette.<BlockState>builder()
			.add(Blocks.SPRUCE_PLANKS.defaultBlockState(), 5)
			.add(Blocks.OAK_PLANKS.defaultBlockState(), 4)
			.build();
	private static final Palette<BlockState> ROOT_SHELL = Palette.<BlockState>builder()
			.add(Blocks.DARK_OAK_WOOD.defaultBlockState(), 4)
			.add(Blocks.OAK_WOOD.defaultBlockState(), 4)
			.add(Blocks.ROOTED_DIRT.defaultBlockState(), 2)
			.build();
	private static final Palette<BlockState> CANOPY_LEAVES = Palette.<BlockState>builder()
			.add(Blocks.OAK_LEAVES.defaultBlockState(), 5)
			.add(Blocks.DARK_OAK_LEAVES.defaultBlockState(), 3)
			.add(Blocks.AZALEA_LEAVES.defaultBlockState(), 2)
			.build();
	private static final Palette<BlockState> ARENA_FLOOR = Palette.<BlockState>builder()
			.add(Blocks.OAK_PLANKS.defaultBlockState(), 4)
			.add(Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 3)
			.add(Blocks.DARK_OAK_PLANKS.defaultBlockState(), 2)
			.build();
	private static final Palette<BlockState> MOSS_TRIM = Palette.<BlockState>builder()
			.add(Blocks.MOSS_BLOCK.defaultBlockState(), 4)
			.add(Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3)
			.add(Blocks.OAK_WOOD.defaultBlockState(), 2)
			.build();
	private static final Palette<BlockState> AIR = Palette.single(Blocks.AIR.defaultBlockState());

	private static final class PendingNatural {
		final String jobName;
		final ServerLevel level;
		final BlockPos origin;
		final int flagIndex;
		final long seed;
		final LongConsumer onComplete;
		final CompletableFuture<GeometryPlan> geometry;
		GeometryPlan plan;
		ProceduralBuilder foundationBuilder;
		ProceduralBuilder.FoundationCursor foundationCursor;
		long foundationStartNs;

		PendingNatural(String jobName, ServerLevel level, BlockPos origin, int flagIndex, long seed,
				LongConsumer onComplete) {
			this.jobName = jobName;
			this.level = level;
			this.origin = origin.immutable();
			this.flagIndex = flagIndex;
			this.seed = seed;
			this.onComplete = onComplete;
			String dimId = level.dimension().identifier().toString();
			long gameTime = level.getGameTime();
			int detectRadius = Math.max(48, ConfigManager.get().world.hollowTitanOak.detectRadius);
			int minAllowedY = level.getMinY() + 2;
			int maxAllowedY = level.getMaxY() - 2;
			this.geometry = CompletableFuture.supplyAsync(
					() -> planGeometry(dimId, gameTime, this.origin, flagIndex, seed, detectRadius, minAllowedY, maxAllowedY),
					Util.backgroundExecutor());
		}
	}

	private static final ConcurrentMap<String, PendingNatural> PENDING_NATURAL = new ConcurrentHashMap<>();

	public static final FlagSiteGenerator.StructureProvider PROVIDER = new FlagSiteGenerator.StructureProvider() {
		@Override
		public int schedule(String jobName, ServerLevel level, BlockPos origin, int flagIndex, long seed,
				LongConsumer onCompleteTotalMs) {
			return scheduleNatural(jobName, level, origin, flagIndex, seed, onCompleteTotalMs);
		}

		@Override
		public long buildImmediate(ServerLevel level, BlockPos origin, int flagIndex, long seed) {
			return buildImmediateNatural(level, origin, flagIndex, seed);
		}

		@Override
		public boolean isPendingNatural(String jobName) {
			return PENDING_NATURAL.containsKey(jobName);
		}

		@Override
		public void cancelNatural(String jobName) {
			HollowTitanOakBuilder.cancelNatural(jobName);
		}

		@Override
		public BlockPos footprintMin(BlockPos origin) {
			return HollowTitanOakBuilder.footprintMin(origin);
		}

		@Override
		public BlockPos footprintMax(BlockPos origin) {
			return HollowTitanOakBuilder.footprintMax(origin);
		}

		@Override
		public BlockPos entranceLanding(BlockPos origin) {
			return origin.offset(0, 1, -26);
		}

		@Override
		public void clearTransient() {
			HollowTitanOakBuilder.clearTransient();
		}
	};

	private HollowTitanOakBuilder() {
	}

	public static BlockPos footprintMin(BlockPos origin) {
		return origin.offset(HollowTitanOakLayout.MIN_X, -HollowTitanOakLayout.ROOT_DEPTH, HollowTitanOakLayout.MIN_Z);
	}

	public static BlockPos footprintMax(BlockPos origin) {
		return origin.offset(HollowTitanOakLayout.MAX_X, HollowTitanOakLayout.CANOPY_HEIGHT, HollowTitanOakLayout.MAX_Z);
	}

	public static void clearTransient() {
		for (PendingNatural pending : PENDING_NATURAL.values()) {
			pending.geometry.cancel(true);
		}
		PENDING_NATURAL.clear();
	}

	public static void cancelNatural(String jobName) {
		PendingNatural pending = PENDING_NATURAL.remove(jobName);
		if (pending != null) {
			pending.geometry.cancel(true);
		}
	}

	public static int scheduleNatural(String jobName, ServerLevel level, BlockPos origin, int flagIndex, long seed,
			LongConsumer onCompleteTotalMs) {
		if (PENDING_NATURAL.containsKey(jobName) || PlacementScheduler.hasJob(jobName)) {
			return 0;
		}
		PendingNatural pending = new PendingNatural(jobName, level, origin, flagIndex, seed, onCompleteTotalMs);
		PENDING_NATURAL.put(jobName, pending);
		return 1;
	}

	/** Advances off-thread plans and bounded foundation staging on the server thread. */
	public static void tick(MinecraftServer server) {
		if (!server.isSameThread() || PENDING_NATURAL.isEmpty()) {
			return;
		}
		long tickStartNs = System.nanoTime();
		var cfg = ConfigManager.get().world;
		long deadlineNs = tickStartNs + TimeUnit.MILLISECONDS.toNanos(Math.max(1, cfg.naturalPlanTimeBudgetMillis));
		int opsLeft = Math.max(1, cfg.naturalPlanMaxOperationsPerTick);
		boolean processed = false;
		for (PendingNatural pending : PENDING_NATURAL.values()) {
			if (pending.level.getServer() != server) {
				continue;
			}
			if (opsLeft <= 0 || (processed && System.nanoTime() >= deadlineNs)) {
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
				} catch (ExecutionException ex) {
					failNatural(pending, ex.getCause() == null ? ex : ex.getCause());
					continue;
				}
				pending.foundationBuilder = new ProceduralBuilder(pending.plan.buffer(), pending.seed);
				pending.foundationCursor = new ProceduralBuilder.FoundationCursor(
						pending.origin.getX() - 10, pending.origin.getZ() - 32,
						pending.origin.getX() + 10, pending.origin.getZ() - 16,
						pending.origin.getY(), 14, pending.level.getMinY() + 2);
				pending.foundationStartNs = System.nanoTime();
			}
			int steps = pending.foundationBuilder.adaptTerrainFoundation(
					pending.level, pending.foundationCursor, MOSS_TRIM, opsLeft, deadlineNs);
			opsLeft -= steps;
			if (pending.foundationCursor.isFinished()) {
				long foundationMs = (System.nanoTime() - pending.foundationStartNs) / 1_000_000L;
				PENDING_NATURAL.remove(pending.jobName, pending);
				long buildMs = pending.plan.buildMathMs() + foundationMs;
				MageArenaWorldData.get(server).putNaturalDungeonIfAbsent(pending.plan.state());
				List<BlockPos> hiddenChests = pending.plan.hiddenChests();
				PlacementScheduler.enqueueNatural(pending.jobName, pending.level, pending.origin,
						pending.flagIndex, pending.plan.buffer(), placeMs -> {
							populateHiddenChests(pending.level, hiddenChests, pending.seed);
							if (pending.onComplete != null) {
								pending.onComplete.accept(buildMs + placeMs);
							}
						});
			}
		}
	}

	private static void failNatural(PendingNatural pending, Throwable error) {
		if (!PENDING_NATURAL.remove(pending.jobName, pending)) {
			return;
		}
		MageArena.LOGGER.error("Hollow Titan Oak planning failed for flag site #{}", pending.flagIndex, error);
		if (pending.onComplete != null) {
			pending.onComplete.accept(-1L);
		}
	}

	public static long buildImmediateNatural(ServerLevel level, BlockPos origin, int flagIndex, long seed) {
		BuildResult result = plan(level, origin, flagIndex, seed);
		long stampMs = result.buffer().stampImmediate(level);
		populateHiddenChests(level, result.hiddenChests(), seed);
		MageArenaWorldData.get(level.getServer()).putNaturalDungeon(result.state());
		return result.buildMathMs() + stampMs;
	}

	public static long buildImmediate(ServerLevel level, BlockPos origin, int flagIndex, long seed) {
		BuildResult result = plan(level, origin, flagIndex, seed);
		long stampMs = result.buffer().stampImmediate(level);
		populateHiddenChests(level, result.hiddenChests(), seed);
		MageArenaWorldData.get(level.getServer()).replaceDungeonForFlag(result.state());
		return result.buildMathMs() + stampMs;
	}

	public static BuildResult plan(ServerLevel level, BlockPos origin, int flagIndex, long seed) {
		GeometryPlan g = planGeometry(
				level.dimension().identifier().toString(),
				level.getGameTime(),
				origin.immutable(),
				flagIndex,
				seed,
				Math.max(48, ConfigManager.get().world.hollowTitanOak.detectRadius),
				level.getMinY() + 2,
				level.getMaxY() - 2);
		long startNs = System.nanoTime();
		new ProceduralBuilder(g.buffer(), seed).adaptTerrainFoundation(
				level, origin.getX() - 10, origin.getZ() - 32,
				origin.getX() + 10, origin.getZ() - 16, origin.getY(), 14, MOSS_TRIM);
		long foundationMs = (System.nanoTime() - startNs) / 1_000_000L;
		return new BuildResult(g.buffer(), g.state(), g.hiddenChests(), g.buildMathMs() + foundationMs);
	}

	/** Pure deterministic geometry pass (zero ServerLevel/chunk/world reads). */
	private static GeometryPlan planGeometry(String dimensionId, long gameTime, BlockPos origin,
			int flagIndex, long seed, int detectRadius, int minAllowedY, int maxAllowedY) {
		long startNs = System.nanoTime();
		HollowTitanOakLayout.Plan layout = HollowTitanOakLayout.plan(seed);
		BuildBuffer buf = new BuildBuffer();
		ProceduralBuilder b = new ProceduralBuilder(buf, seed);

		int ox = origin.getX();
		int oy = origin.getY();
		int oz = origin.getZ();

		// 1. Hollow cylindrical trunk (-24..+66) with gently flared root base.
		int trunkMinY = clampY(oy - 24, minAllowedY, maxAllowedY);
		int trunkMaxY = clampY(oy + 66, minAllowedY, maxAllowedY);
		for (int y = trunkMinY; y <= trunkMaxY; y++) {
			int ry = y - oy;
			double flare = ry < 4 ? (4 - ry) * 0.22 : (ry > 54 ? (ry - 54) * 0.35 : 0.0);
			int outerR = (int) Math.round(HollowTitanOakLayout.TRUNK_OUTER_RADIUS + Math.min(8.0, flare));
			int innerR = HollowTitanOakLayout.TRUNK_INNER_RADIUS;
			for (int dz = -outerR; dz <= outerR; dz++) {
				for (int dx = -outerR; dx <= outerR; dx++) {
					int dSq = dx * dx + dz * dz;
					if (dSq <= outerR * outerR && dSq >= innerR * innerR) {
						double wobble = Math.sin((dx + dz) * 0.25 + ry * 0.18) * 1.1;
						if (dSq >= (outerR - 1 + wobble) * (outerR - 1 + wobble) || dSq <= (innerR + 1.5) * (innerR + 1.5)) {
							b.set(ox + dx, y, oz + dz, ry < 0 ? ROOT_SHELL : BARK);
						} else if ((dx + dz + ry) % 2 == 0) {
							b.set(ox + dx, y, oz + dz, BARK);
						}
					} else if (dSq < innerR * innerR) {
						// Clear hollow trunk interior (floors/bridges written next).
						buf.set(ox + dx, y, oz + dz, Blocks.AIR.defaultBlockState());
					}
				}
			}
		}

		// 2. Six deep curving buttress roots reaching down to -40 (clamped safely to minAllowedY).
		for (HollowTitanOakLayout.RootArm root : layout.roots()) {
			int steps = 20;
			for (int s = 0; s <= steps; s++) {
				double t = (double) s / steps;
				double dist = 12.0 + t * root.length();
				int rx = (int) Math.round(Math.cos(root.angleRad()) * dist);
				int rz = (int) Math.round(Math.sin(root.angleRad()) * dist);
				int ry = clampY(oy + (int) Math.round(4.0 - t * t * root.depth()), minAllowedY, maxAllowedY);
				int r = Math.max(1, (int) Math.round(root.baseRadius() * (1.0 - t * 0.65)));
				carveBallShell(b, ox + rx, ry, oz + rz, r, ROOT_SHELL);
			}
		}

		// 3. Canopy crown boughs + broad layered leaf dome (+66..+90).
		for (HollowTitanOakLayout.BranchArm branch : layout.branches()) {
			int steps = 16;
			for (int s = 0; s <= steps; s++) {
				double t = (double) s / steps;
				double dist = 14.0 + t * branch.length();
				int bx = (int) Math.round(Math.cos(branch.angleRad()) * dist);
				int bz = (int) Math.round(Math.sin(branch.angleRad()) * dist);
				int by = clampY(oy + (int) Math.round(branch.startY() + (branch.endY() - branch.startY()) * t),
						minAllowedY, maxAllowedY);
				int r = Math.max(2, (int) Math.round(branch.radius() * (1.0 - t * 0.45)));
				carveBallShell(b, ox + bx, by, oz + bz, r, BARK);
				if (t > 0.55) {
					carveFoliageCluster(buf, seed, ox + bx, clampY(by + 4, minAllowedY, maxAllowedY), oz + bz,
							9, 5, minAllowedY, maxAllowedY);
				}
			}
		}
		// Crown roof shell arching up to y=+90.
		int crownCenterY = clampY(oy + 76, minAllowedY, maxAllowedY);
		for (int dy = -2; dy <= 14; dy++) {
			int y = clampY(crownCenterY + dy, minAllowedY, maxAllowedY);
			double norm = dy / 14.0;
			int r = (int) Math.round(38.0 * Math.sqrt(Math.max(0.0, 1.0 - norm * norm * 0.85)));
			for (int dz = -r; dz <= r; dz++) {
				for (int dx = -r; dx <= r; dx++) {
					int dSq = dx * dx + dz * dz;
					if (dSq <= r * r && (dSq >= (r - 3) * (r - 3) || dy >= 11)) {
						// Open lattice leaf dome with warm sky shafts.
						if (dy < 11 || ((dx * 31 + dz * 17) & 3) != 0) {
							buf.set(ox + dx, y, oz + dz, CANOPY_LEAVES.pickAt(seed, ox + dx, y, oz + dz));
						}
					}
				}
			}
		}

		// 4. Five ascending sealed combat chambers with oak/moss floors + corner lanterns + ladder/stair ascent.
		List<DungeonState.ChamberState> chamberStates = new ArrayList<>(layout.chambers().size());
		for (HollowTitanOakLayout.ChamberSpec ch : layout.chambers()) {
			int cy = clampY(oy + ch.center().y(), minAllowedY, maxAllowedY);
			int r = ch.radius();
			for (int dz = -r; dz <= r; dz++) {
				for (int dx = -r; dx <= r; dx++) {
					if (dx * dx + dz * dz <= r * r) {
						b.set(ox + dx, cy - 1, oz + dz, ch.index() == 1 ? MOSS_TRIM : INNER_WOOD);
						// Cut clear central stair opening above chamber 1 so ascent feels vertical & airy.
						if (ch.index() > 1 && dx >= -2 && dx <= 2 && dz >= -2 && dz <= 2) {
							buf.set(ox + dx, cy - 1, oz + dz, Blocks.AIR.defaultBlockState());
						}
					}
				}
			}
			// Corner hanging glow/lantern lighting (coherent warm woodland palette).
			buf.set(ox - 6, cy + 4, oz - 6, Blocks.LANTERN.defaultBlockState());
			buf.set(ox + 6, cy + 4, oz - 6, Blocks.LANTERN.defaultBlockState());
			buf.set(ox - 6, cy + 4, oz + 6, Blocks.LANTERN.defaultBlockState());
			buf.set(ox + 6, cy + 4, oz + 6, Blocks.LANTERN.defaultBlockState());
			buf.set(ox, cy + 4, oz, Blocks.SHROOMLIGHT.defaultBlockState());

			chamberStates.add(new DungeonState.ChamberState(
					ch.index(),
					new BlockPos(ox + ch.center().x(), cy, oz + ch.center().z()),
					0,
					ch.totalWaves(),
					true,
					false,
					List.of()));
		}

		// 5. Spiral wooden walkway inside the hollow shaft connecting root vault (-18) up to boss arena (+66).
		int spiralMin = clampY(oy - 18, minAllowedY, maxAllowedY);
		int spiralMax = clampY(oy + 66, minAllowedY, maxAllowedY);
		int totalH = Math.max(1, spiralMax - spiralMin);
		for (int i = 0; i <= totalH * 2; i++) {
			double t = (double) i / (totalH * 2);
			double angle = t * Math.PI * 2.0 * 4.5 + layout.yawOffsetRad();
			int y = spiralMin + i / 2;
			int px = (int) Math.round(Math.cos(angle) * (HollowTitanOakLayout.TRUNK_INNER_RADIUS - 3));
			int pz = (int) Math.round(Math.sin(angle) * (HollowTitanOakLayout.TRUNK_INNER_RADIUS - 3));
			for (int ox2 = -1; ox2 <= 1; ox2++) {
				for (int oz2 = -1; oz2 <= 1; oz2++) {
					b.set(ox + px + ox2, y, oz + pz + oz2, BRIDGE_WOOD);
					buf.set(ox + px + ox2, y + 1, oz + pz + oz2, Blocks.AIR.defaultBlockState());
					buf.set(ox + px + ox2, y + 2, oz + pz + oz2, Blocks.AIR.defaultBlockState());
					buf.set(ox + px + ox2, y + 3, oz + pz + oz2, Blocks.AIR.defaultBlockState());
				}
			}
			if (i % 14 == 0) {
				buf.set(ox + px, y + 3, oz + pz, Blocks.LANTERN.defaultBlockState());
			}
		}

		// 6. Hanging wooden platforms inside trunk + canopy overlook.
		for (HollowTitanOakLayout.PlatformSpec plat : layout.platforms()) {
			int py = clampY(oy + plat.center().y(), minAllowedY, maxAllowedY);
			int pr = plat.radius();
			for (int dz = -pr; dz <= pr; dz++) {
				for (int dx = -pr; dx <= pr; dx++) {
					if (dx * dx + dz * dz <= pr * pr) {
						b.set(ox + plat.center().x() + dx, py, oz + plat.center().z() + dz, BRIDGE_WOOD);
					}
				}
			}
			if (plat.hasBridgeToCenter()) {
				drawBridge(b, ox + plat.center().x(), py, oz + plat.center().z(), ox, py, oz, BRIDGE_WOOD);
			}
		}

		// 7. Three nest rooms (spider webs, mossy cavities, bridges, bounded nest spawn anchors).
		List<BlockPos> nestSpawners = new ArrayList<>(layout.nests().size());
		for (HollowTitanOakLayout.NestSpec nest : layout.nests()) {
			int ny = clampY(oy + nest.center().y(), minAllowedY, maxAllowedY);
			BlockPos nc = new BlockPos(ox + nest.center().x(), ny, oz + nest.center().z());
			carveHollowRoom(b, nc.getX(), nc.getY(), nc.getZ(), nest.radius(), MOSS_TRIM, AIR);
			drawBridge(b, nc.getX(), ny - 1, nc.getZ(), ox + nest.bridgeTarget().x(), ny - 1, oz + nest.bridgeTarget().z(), BRIDGE_WOOD);
			buf.set(nc.getX() - 2, ny + 1, nc.getZ() - 1, Blocks.COBWEB.defaultBlockState());
			buf.set(nc.getX() + 2, ny + 2, nc.getZ() + 1, Blocks.COBWEB.defaultBlockState());
			buf.set(nc.getX(), ny + 3, nc.getZ(), Blocks.SOUL_LANTERN.defaultBlockState());
			nestSpawners.add(new BlockPos(nc.getX(), ny, nc.getZ()));
		}

		// 8. Three hidden loot rooms (concealed mossy pockets with oak barrels populated with hidden loot table).
		List<BlockPos> hiddenChests = new ArrayList<>(layout.hiddenRooms().size());
		for (HollowTitanOakLayout.HiddenRoomSpec room : layout.hiddenRooms()) {
			int hy = clampY(oy + room.center().y(), minAllowedY, maxAllowedY);
			BlockPos hc = new BlockPos(ox + room.center().x(), hy, oz + room.center().z());
			carveHollowRoom(b, hc.getX(), hc.getY(), hc.getZ(), room.radius(), BARK, AIR);
			drawBridge(b, hc.getX(), hy - 1, hc.getZ(), ox + room.accessFrom().x(), hy - 1, oz + room.accessFrom().z(), BRIDGE_WOOD);
			// Moss-veiled entrance signifier (subtle glowing spore/vine cue).
			BlockPos chestPos = new BlockPos(hc.getX(), hy, hc.getZ());
			buf.set(chestPos.below(), MOSS_TRIM.pickAt(seed, chestPos.getX(), chestPos.getY() - 1, chestPos.getZ()));
			buf.set(chestPos, Blocks.BARREL.defaultBlockState());
			buf.set(chestPos.offset(0, 2, 0), Blocks.SHROOMLIGHT.defaultBlockState());
			hiddenChests.add(chestPos);
		}

		// 9. Canopy Boss Arena (+66..+82), Flag Altar, Dungeon Chest, and Exit Arch.
		int bossFloorY = clampY(oy + 66, minAllowedY, maxAllowedY);
		int arenaR = 24;
		for (int dz = -arenaR; dz <= arenaR; dz++) {
			for (int dx = -arenaR; dx <= arenaR; dx++) {
				int dSq = dx * dx + dz * dz;
				if (dSq <= arenaR * arenaR) {
					b.set(ox + dx, bossFloorY, oz + dz, dSq >= (arenaR - 2) * (arenaR - 2) ? MOSS_TRIM : ARENA_FLOOR);
					if (dSq >= (arenaR - 1) * (arenaR - 1) && ((dx + dz) % 4 == 0)) {
						buf.set(ox + dx, bossFloorY + 1, oz + dz, Blocks.OAK_FENCE.defaultBlockState());
						buf.set(ox + dx, bossFloorY + 2, oz + dz, Blocks.LANTERN.defaultBlockState());
					}
					for (int dy = 1; dy <= 11; dy++) {
						buf.set(ox + dx, clampY(bossFloorY + dy, minAllowedY, maxAllowedY), oz + dz, Blocks.AIR.defaultBlockState());
					}
				}
			}
		}
		// Keep a clear stair landing opening from the top of the spiral straight into the canopy boss arena.
		double topAngle = Math.PI * 2.0 * 4.5 + layout.yawOffsetRad();
		int topPx = (int) Math.round(Math.cos(topAngle) * (HollowTitanOakLayout.TRUNK_INNER_RADIUS - 3));
		int topPz = (int) Math.round(Math.sin(topAngle) * (HollowTitanOakLayout.TRUNK_INNER_RADIUS - 3));
		for (int dz = -2; dz <= 2; dz++) {
			for (int dx = -2; dx <= 2; dx++) {
				buf.set(ox + topPx + dx, bossFloorY, oz + topPz + dz, Blocks.AIR.defaultBlockState());
				buf.set(ox + topPx + dx, clampY(bossFloorY + 1, minAllowedY, maxAllowedY), oz + topPz + dz, Blocks.AIR.defaultBlockState());
				buf.set(ox + topPx + dx, clampY(bossFloorY + 2, minAllowedY, maxAllowedY), oz + topPz + dz, Blocks.AIR.defaultBlockState());
				buf.set(ox + topPx + dx, clampY(bossFloorY + 3, minAllowedY, maxAllowedY), oz + topPz + dz, Blocks.AIR.defaultBlockState());
			}
		}
		// Keep a clean central skylight shaft opening in the arena floor rim too.
		for (int dz = -4; dz <= 4; dz++) {
			for (int dx = -2; dx <= 2; dx++) {
				if (dx == 0 && dz == 0) {
					buf.set(ox + dx, bossFloorY, oz + dz, ARENA_FLOOR.pickAt(seed, ox, bossFloorY, oz));
				}
			}
		}

		BlockPos bossSpawnPos = new BlockPos(ox + layout.bossSpawnPos().x(), bossFloorY + 1, oz + layout.bossSpawnPos().z());
		BlockPos altarPos = new BlockPos(ox + layout.altarPos().x(), bossFloorY + 1, oz + layout.altarPos().z());
		BlockPos chestPos = new BlockPos(ox + layout.chestPos().x(), bossFloorY + 1, oz + layout.chestPos().z());
		BlockPos exitGateCenter = new BlockPos(ox + layout.exitGateCenter().x(), bossFloorY + 1, oz + layout.exitGateCenter().z());

		buf.set(altarPos.below(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
		buf.set(altarPos, MageBlocks.FLAG_ALTAR.defaultBlockState()
				.setValue(FlagAltarBlock.ACTIVE, false)
				.setValue(FlagAltarBlock.RISE_STAGE, 0));
		buf.set(chestPos.below(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
		buf.set(chestPos, MageBlocks.DUNGEON_CHEST.defaultBlockState()
				.setValue(DungeonChestBlock.UNLOCKED, false));
		// Exit arch + sealed bars (opened only after flag-rise completes).
		b.arch(exitGateCenter, 3, 1, 2, false, BARK);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = 0; dy <= 2; dy++) {
				buf.set(exitGateCenter.offset(dx, dy, 0), Blocks.IRON_BARS.defaultBlockState());
			}
		}

		// 10. Open South Entrance Courtyard + Arch + Talking Mirror (Flag 1 has no prerequisite gate).
		b.fillBox(ox - 7, oy, oz - 30, ox + 7, oy, oz - 12, MOSS_TRIM);
		b.fillBox(ox - 6, oy + 1, oz - 29, ox + 6, oy + 7, oz - 10, AIR);
		b.arch(new BlockPos(ox, oy + 1, oz - 17), 4, 2, 3, false, BARK);
		// Open tunnel from entrance into hollow base & down toward root vault.
		b.fillBox(ox - 3, oy + 1, oz - 19, ox + 3, oy + 5, oz - 11, AIR);
		// Talking Mirror on pedestal beside entrance.
		BlockPos mirrorPos = new BlockPos(ox + layout.mirrorPos().x(), oy + 1, oz + layout.mirrorPos().z());
		buf.set(mirrorPos.below(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
		buf.set(mirrorPos, MageBlocks.TALKING_MIRROR.defaultBlockState()
				.setValue(TalkingMirrorBlock.FACING, Direction.NORTH));
		buf.set(ox - 4, oy + 4, oz - 18, Blocks.LANTERN.defaultBlockState());
		buf.set(ox + 4, oy + 4, oz - 18, Blocks.LANTERN.defaultBlockState());

		BlockPos gateCenter = new BlockPos(ox + layout.gateCenter().x(), oy + 1, oz + layout.gateCenter().z());
		DungeonState.LayoutPositions positions = new DungeonState.LayoutPositions(
				gateCenter, mirrorPos, bossSpawnPos, altarPos, chestPos, exitGateCenter);

		// Gate starts OPEN for Flag 1 (spec 11.2: no prerequisite).
		DungeonState state = new DungeonState(
				flagIndex,
				dimensionId,
				origin.immutable(),
				Math.max(48, detectRadius),
				false, false, true, false, false, false, 0,
				gameTime,
				"",
				chamberStates,
				positions,
				STRUCTURE_ID,
				false,
				nestSpawners);

		long ms = (System.nanoTime() - startNs) / 1_000_000L;
		return new GeometryPlan(buf, state, List.copyOf(hiddenChests), ms);
	}

	public static void populateHiddenChests(ServerLevel level, List<BlockPos> chestPositions, long seed) {
		if (chestPositions.isEmpty()) {
			return;
		}
		ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, HIDDEN_LOOT_ID);
		LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
		if (table == LootTable.EMPTY) {
			MageArena.LOGGER.warn("Missing hidden loot table {}", HIDDEN_LOOT_ID);
			return;
		}
		int bonusLogs = Math.max(0, ConfigManager.get().world.hollowTitanOak.hiddenChestLogs);
		for (int i = 0; i < chestPositions.size(); i++) {
			BlockPos pos = chestPositions.get(i);
			if (!level.isLoaded(pos)) {
				continue;
			}
			if (!(level.getBlockEntity(pos) instanceof Container container) || !container.isEmpty()) {
				continue;
			}
			try {
				LootParams params = new LootParams.Builder(level)
						.withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
						.create(LootContextParamSets.CHEST);
				List<ItemStack> items = table.getRandomItems(params, seed ^ (0x517C_C1B7_2722_0A95L * (i + 1)));
				int slot = 0;
				for (ItemStack stack : items) {
					if (slot >= container.getContainerSize()) {
						break;
					}
					container.setItem(slot++, stack);
				}
				if (bonusLogs > 0 && slot < container.getContainerSize()) {
					container.setItem(slot, new ItemStack(net.minecraft.world.item.Items.OAK_LOG, bonusLogs));
				}
				container.setChanged();
			} catch (RuntimeException ex) {
				MageArena.LOGGER.debug("Skipping hidden chest populate at {}: {}", pos, ex.getMessage());
			}
		}
	}

	private static void carveBallShell(ProceduralBuilder b, int cx, int cy, int cz, int r, Palette<BlockState> pal) {
		int rSq = r * r;
		int inSq = Math.max(0, (r - 1) * (r - 1));
		for (int dy = -r; dy <= r; dy++) {
			for (int dz = -r; dz <= r; dz++) {
				for (int dx = -r; dx <= r; dx++) {
					int dSq = dx * dx + dy * dy + dz * dz;
					if (dSq <= rSq && dSq >= inSq) {
						b.set(cx + dx, cy + dy, cz + dz, pal);
					}
				}
			}
		}
	}

	private static void carveFoliageCluster(BuildBuffer buf, long seed, int cx, int cy, int cz,
			int rx, int ry, int minY, int maxY) {
		for (int dy = -ry; dy <= ry; dy++) {
			int y = clampY(cy + dy, minY, maxY);
			double ny = (double) dy / Math.max(1, ry);
			for (int dz = -rx; dz <= rx; dz++) {
				for (int dx = -rx; dx <= rx; dx++) {
					double n = (dx * dx + dz * dz) / (double) (rx * rx) + ny * ny;
					if (n <= 1.0 && n >= 0.45) {
						buf.set(cx + dx, y, cz + dz, CANOPY_LEAVES.pickAt(seed, cx + dx, y, cz + dz));
					}
				}
			}
		}
	}

	private static void carveHollowRoom(ProceduralBuilder b, int cx, int cy, int cz, int r,
			Palette<BlockState> shell, Palette<BlockState> air) {
		int rSq = r * r;
		int inSq = Math.max(1, (r - 1) * (r - 1));
		for (int dy = -2; dy <= r - 1; dy++) {
			for (int dz = -r; dz <= r; dz++) {
				for (int dx = -r; dx <= r; dx++) {
					int dSq = dx * dx + dz * dz;
					if (dy == -2 && dSq <= rSq) {
						b.set(cx + dx, cy + dy, cz + dz, shell);
					} else if (dy >= -1 && dy < r - 1) {
						if (dSq <= rSq && dSq >= inSq) {
							b.set(cx + dx, cy + dy, cz + dz, shell);
						} else if (dSq < inSq) {
							b.set(cx + dx, cy + dy, cz + dz, air);
						}
					} else if (dy == r - 1 && dSq <= rSq) {
						b.set(cx + dx, cy + dy, cz + dz, shell);
					}
				}
			}
		}
	}

	private static void drawBridge(ProceduralBuilder b, int x0, int y0, int z0, int x1, int y1, int z1,
			Palette<BlockState> pal) {
		int steps = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0)));
		for (int i = 0; i <= steps; i++) {
			double t = (double) i / steps;
			int x = (int) Math.round(x0 + (x1 - x0) * t);
			int y = (int) Math.round(y0 + (y1 - y0) * t);
			int z = (int) Math.round(z0 + (z1 - z0) * t);
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					b.set(x + dx, y, z + dz, pal);
				}
			}
			b.set(x, y + 1, z, AIR);
			b.set(x, y + 2, z, AIR);
		}
	}

	private static int clampY(int y, int minY, int maxY) {
		return Math.max(minY, Math.min(maxY, y));
	}
}
