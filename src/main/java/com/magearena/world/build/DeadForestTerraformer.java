package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Deterministic dead-forest terrain patch generator used by dev {@code /mage place dead_forest_patch}
 * and future world-dressing sessions. Only inspects already-loaded chunks.
 */
public final class DeadForestTerraformer {
	private static final Palette<BlockState> GROUND = Palette.<BlockState>builder()
			.add(Blocks.COARSE_DIRT.defaultBlockState(), 5)
			.add(Blocks.PODZOL.defaultBlockState(), 4)
			.add(Blocks.ROOTED_DIRT.defaultBlockState(), 3)
			.add(Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 1)
			.build();

	private static final Palette<BlockState> FLORA = Palette.<BlockState>builder()
			.add(Blocks.DEAD_BUSH.defaultBlockState(), 5)
			.add(Blocks.BROWN_MUSHROOM.defaultBlockState(), 2)
			.add(Blocks.RED_MUSHROOM.defaultBlockState(), 1)
			.build();

	private DeadForestTerraformer() {
	}

	public static BuildBuffer generatePatch(ServerLevel level, BlockPos center, int radius, long seed) {
		BuildBuffer buffer = new BuildBuffer();
		int r = Math.max(2, radius);
		int rSq = r * r;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

		for (int dz = -r; dz <= r; dz++) {
			for (int dx = -r; dx <= r; dx++) {
				int dSq = dx * dx + dz * dz;
				if (dSq > rSq) {
					continue;
				}
				int x = center.getX() + dx;
				int z = center.getZ() + dz;
				double distFrac = Math.sqrt(dSq) / r;
				double noise = GeometryMath.fbm2D(seed, x * 0.14, z * 0.14, 3);
				if (distFrac > 0.55 + noise * 0.45) {
					continue;
				}

				cursor.set(x, center.getY(), z);
				if (!level.isLoaded(cursor)) {
					continue;
				}
				int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
				if (topY <= level.getMinY() + 1 || topY >= level.getMaxY() - 10) {
					continue;
				}
				cursor.set(x, topY, z);
				if (level.getBlockState(cursor).canBeReplaced()) {
					continue;
				}

				buffer.set(x, topY, z, GROUND.pickAt(seed, x, topY, z));
				double roll = GeometryMath.hash2Unit(seed ^ 0x517CC1B727220A95L, x, z);

				// Occasional gnarled leafless dead tree trunks inside the inner patch.
				if (distFrac < 0.78 && Math.abs(dx) % 5 == 0 && Math.abs(dz) % 5 == 0 && roll < 0.45) {
					placeDeadTree(buffer, x, topY + 1, z, seed);
				} else if (roll > 0.86) {
					buffer.set(x, topY + 1, z, FLORA.pickAt(seed, x, topY + 1, z));
				}
			}
		}
		return buffer;
	}

	private static void placeDeadTree(BuildBuffer buffer, int x, int baseY, int z, long seed) {
		int trunkH = 4 + (int) Long.remainderUnsigned(GeometryMath.hash2(seed, x, z), 4);
		BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState();
		for (int dy = 0; dy < trunkH; dy++) {
			buffer.set(x, baseY + dy, z, log);
		}
		// Simple crooked dead branches near the top.
		long h = GeometryMath.hash3(seed, x, baseY + trunkH, z);
		int branchDx = (h & 1L) == 0 ? 1 : -1;
		int branchDz = (h & 2L) == 0 ? 1 : -1;
		buffer.set(x + branchDx, baseY + trunkH - 1, z, log);
		buffer.set(x + branchDx, baseY + trunkH, z, log);
		buffer.set(x, baseY + trunkH - 2, z + branchDz, log);
	}
}
