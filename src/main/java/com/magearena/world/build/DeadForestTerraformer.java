package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * S05 Option (c) prototype terraformer for the Dead Forest aesthetic over loaded vanilla terrain.
 */
public final class DeadForestTerraformer {
	private DeadForestTerraformer() {
	}

	public static BuildBuffer generatePatch(ServerLevel level, BlockPos center, int radius, long seed) {
		BuildBuffer buf = new BuildBuffer();
		Palette<BlockState> ground = Palette.<BlockState>builder()
				.add(Blocks.COARSE_DIRT.defaultBlockState(), 5)
				.add(Blocks.PODZOL.defaultBlockState(), 4)
				.add(Blocks.MUD.defaultBlockState(), 2)
				.build();
		int r = Math.max(4, radius);
		int r2 = r * r;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

		for (int dz = -r; dz <= r; dz++) {
			for (int dx = -r; dx <= r; dx++) {
				int d2 = dx * dx + dz * dz;
				if (d2 > r2) {
					continue;
				}
				double noise = GeometryMath.valueNoise2D(seed, center.getX() + dx, center.getZ() + dz, 4.5);
				double edgeFade = 1.0 - (Math.sqrt(d2) / r);
				if (noise * 0.65 + edgeFade * 0.55 < 0.38) {
					continue;
				}
				int x = center.getX() + dx;
				int z = center.getZ() + dz;
				cursor.set(x, center.getY(), z);
				if (!level.isLoaded(cursor)) {
					continue;
				}
				int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
				if (topY <= level.getMinY()) {
					continue;
				}
				buf.set(x, topY, z, ground.pickAt(seed, x, topY, z));
				if (noise > 0.72 && Math.floorMod(dx * 31 + dz * 17, 7) == 0) {
					buf.set(x, topY + 1, z, Blocks.DEAD_BUSH.defaultBlockState());
				} else if (edgeFade > 0.25 && noise > 0.80 && Math.floorMod(dx * 13 + dz * 29, 23) == 0) {
					int trunk = 4 + (int) Math.floor(noise * 3.0);
					for (int h = 1; h <= trunk; h++) {
						buf.set(x, topY + h, z, Blocks.DARK_OAK_LOG.defaultBlockState());
					}
					buf.set(x + 1, topY + trunk - 1, z, Blocks.DARK_OAK_LOG.defaultBlockState());
					buf.set(x - 1, topY + trunk, z, Blocks.DARK_OAK_LOG.defaultBlockState());
				}
			}
		}
		return buf;
	}
}
