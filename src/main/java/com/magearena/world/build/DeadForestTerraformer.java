package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Prototype Dead Forest terraforming generator (Option c from CONTEXT.md).
 * Reuses the procedural builder to convert a loaded surface patch into dead soil
 * and gnarled leafless trees; expanded for Flag 5 (Mausoleum & Catacombs) in S21.
 */
public final class DeadForestTerraformer {
	private DeadForestTerraformer() {
	}

	public static BuildBuffer generatePatch(ServerLevel level, BlockPos center, int radius, long seed) {
		BuildBuffer buf = new BuildBuffer();
		int r = Math.max(4, radius);
		Palette<BlockState> ground = Palette.<BlockState>builder()
				.add(Blocks.PODZOL.defaultBlockState(), 5)
				.add(Blocks.COARSE_DIRT.defaultBlockState(), 4)
				.add(Blocks.MUD.defaultBlockState(), 2)
				.add(Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 1)
				.build();
		Palette<BlockState> deadLog = Palette.<BlockState>builder()
				.add(Blocks.DARK_OAK_LOG.defaultBlockState(), 6)
				.add(Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState(), 3)
				.add(Blocks.OAK_LOG.defaultBlockState(), 1)
				.build();

		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				double dist = Math.sqrt(dx * dx + dz * dz);
				double noise = GeometryMath.valueNoise2D(seed, (center.getX() + dx) * 0.14, (center.getZ() + dz) * 0.14);
				if (dist > r - 2.0 + noise * 3.5) {
					continue;
				}
				int x = center.getX() + dx;
				int z = center.getZ() + dz;
				cursor.set(x, center.getY(), z);
				if (!level.isLoaded(cursor)) {
					continue;
				}
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
				if (y <= level.getMinY() + 1) {
					continue;
				}
				buf.set(x, y, z, ground.pickAt(seed, x, y, z));

				// Occasional sparse dead bushes or cobwebs on the forest floor.
				double scatter = GeometryMath.valueNoise2D(seed ^ 0x517C_C1B7_2722_0A95L, x * 0.63, z * 0.63);
				if (scatter > 0.90) {
					buf.set(x, y + 1, z, Blocks.DEAD_BUSH.defaultBlockState());
				} else if (scatter > 0.87 && dist < r * 0.65) {
					buf.set(x, y + 1, z, Blocks.COBWEB.defaultBlockState());
				}

				// Deterministic sparse gnarled dead trunks.
				if (Math.floorMod(dx * 7 + dz * 13, 29) == 0 && dist < r - 3 && scatter < 0.7) {
					int treeH = 5 + (int) Math.floor(noise * 5.0);
					for (int ty = 1; ty <= treeH; ty++) {
						buf.set(x, y + ty, z, deadLog.pickAt(seed, x, y + ty, z));
					}
					if (treeH >= 6) {
						int dir = (dx + dz) % 2 == 0 ? 1 : -1;
						buf.set(x + dir, y + treeH - 1, z, deadLog.pickAt(seed, x + dir, y + treeH - 1, z));
						buf.set(x + dir * 2, y + treeH, z, deadLog.pickAt(seed, x + dir * 2, y + treeH, z));
						buf.set(x, y + treeH - 2, z + dir, deadLog.pickAt(seed, x, y + treeH - 2, z + dir));
					}
				}
			}
		}
		return buf;
	}
}
