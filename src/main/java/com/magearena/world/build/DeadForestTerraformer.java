package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Random;

/**
 * Dead Forest biome strategy prototype — Option (c): structure-scale terraform and decoration
 * layered over vanilla {@code dark_forest} (zero extra dependencies, zero brittle biome JSON injection).
 *
 * <p>Final full-scale Dead Forest build for Flag 5 (Mausoleum &amp; Catacombs) arrives in S21.
 */
public final class DeadForestTerraformer {
	private DeadForestTerraformer() {
	}

	/**
	 * Builds a deterministic Dead Forest patch centered at {@code center} within {@code radius} blocks:
	 * podzol/coarse-dirt/mud ground, skeletal stripped dark-oak trunks, fallen dead logs, mossy boulders,
	 * and faint soul-lantern wisps.
	 */
	public static BuildBuffer generatePatch(ServerLevel level, BlockPos center, int radius, long seed) {
		BuildBuffer buffer = new BuildBuffer();
		Random rng = new Random(seed ^ 0xDEAD_F02E_57L);

		Palette<BlockState> ground = Palette.<BlockState>builder()
				.add(Blocks.COARSE_DIRT.defaultBlockState(), 5)
				.add(Blocks.PODZOL.defaultBlockState(), 4)
				.add(Blocks.MUD.defaultBlockState(), 2)
				.add(Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 1)
				.build();
		Palette<BlockState> boulder = Palette.<BlockState>builder()
				.add(Blocks.COBBLESTONE.defaultBlockState(), 4)
				.add(Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 4)
				.add(Blocks.TUFF.defaultBlockState(), 3)
				.build();

		int rSq = radius * radius;
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				int distSq = dx * dx + dz * dz;
				if (distSq > rSq) {
					continue;
				}
				int x = center.getX() + dx;
				int z = center.getZ() + dz;
				BlockPos probe = new BlockPos(x, center.getY(), z);
				if (!level.isLoaded(probe)) {
					continue;
				}
				int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
				if (topY < level.getMinY()) {
					continue;
				}
				double noise = GeometryMath.valueNoise2d(seed, x, z, 6.0);
				double edgeFade = 1.0 - (Math.sqrt(distSq) / Math.max(1.0, radius));
				if (noise + edgeFade * 0.6 > 0.72) {
					buffer.set(new BlockPos(x, topY, z), ground.pickAt(seed, x, topY, z));
				}

				// Sparse dead trunks & gnarled branches.
				if (distSq > 4 && rng.nextInt(48) == 0) {
					int h = 4 + rng.nextInt(4);
					for (int dy = 1; dy <= h; dy++) {
						buffer.set(new BlockPos(x, topY + dy, z), Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
					}
					if (rng.nextBoolean()) {
						buffer.set(new BlockPos(x + 1, topY + h - 1, z), Blocks.DARK_OAK_FENCE.defaultBlockState());
					} else {
						buffer.set(new BlockPos(x, topY + h - 1, z + 1), Blocks.DARK_OAK_FENCE.defaultBlockState());
					}
				} else if (distSq > 4 && rng.nextInt(75) == 0) {
					// Mossy boulder outcrop.
					buffer.set(new BlockPos(x, topY + 1, z), boulder.pickAt(seed, x, topY + 1, z));
					buffer.set(new BlockPos(x + 1, topY + 1, z), boulder.pickAt(seed, x + 1, topY + 1, z));
				} else if (rng.nextInt(120) == 0) {
					// Eerie soul-lantern wisp on a withered fence post.
					buffer.set(new BlockPos(x, topY + 1, z), Blocks.DARK_OAK_FENCE.defaultBlockState());
					buffer.set(new BlockPos(x, topY + 2, z), Blocks.SOUL_LANTERN.defaultBlockState());
				}
			}
		}
		return buffer;
	}
}
