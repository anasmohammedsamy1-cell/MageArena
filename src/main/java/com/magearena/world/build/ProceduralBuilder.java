package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** High-level procedural shape builder writing into a {@link BuildBuffer}. */
public final class ProceduralBuilder {
	private final BuildBuffer buffer;
	private final long seed;

	public ProceduralBuilder(BuildBuffer buffer, long seed) {
		this.buffer = buffer;
		this.seed = seed;
	}

	public BuildBuffer buffer() {
		return buffer;
	}

	public long seed() {
		return seed;
	}

	public void fillBox(int x1, int y1, int z1, int x2, int y2, int z2, Palette<BlockState> palette) {
		int minX = Math.min(x1, x2);
		int maxX = Math.max(x1, x2);
		int minY = Math.min(y1, y2);
		int maxY = Math.max(y1, y2);
		int minZ = Math.min(z1, z2);
		int maxZ = Math.max(z1, z2);
		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				for (int z = minZ; z <= maxZ; z++) {
					buffer.set(x, y, z, palette.pickAt(seed, x, y, z));
				}
			}
		}
	}

	public void clearBox(int x1, int y1, int z1, int x2, int y2, int z2) {
		fillBox(x1, y1, z1, x2, y2, z2, Palette.single(Blocks.AIR.defaultBlockState()));
	}

	public void sphere(BlockPos center, int radius, boolean hollow, Palette<BlockState> palette) {
		for (GeometryMath.Point p : GeometryMath.sphereOffsets(radius, hollow)) {
			int x = center.getX() + p.x();
			int y = center.getY() + p.y();
			int z = center.getZ() + p.z();
			buffer.set(x, y, z, palette.pickAt(seed, x, y, z));
		}
	}

	public void cylinder(BlockPos base, int radius, int height, boolean hollow, Palette<BlockState> palette) {
		for (GeometryMath.Point p : GeometryMath.cylinderOffsets(radius, height, hollow)) {
			int x = base.getX() + p.x();
			int y = base.getY() + p.y();
			int z = base.getZ() + p.z();
			buffer.set(x, y, z, palette.pickAt(seed, x, y, z));
		}
	}

	public void arch(BlockPos baseCenter, int width, int depth, int thickness, boolean filled,
			Palette<BlockState> palette) {
		for (GeometryMath.Point p : GeometryMath.archOffsets(width, depth, thickness, filled)) {
			int x = baseCenter.getX() + p.x();
			int y = baseCenter.getY() + p.y();
			int z = baseCenter.getZ() + p.z();
			buffer.set(x, y, z, palette.pickAt(seed, x, y, z));
		}
	}

	public void spiral(BlockPos baseCenter, double radius, int height, double turns, Palette<BlockState> palette) {
		for (GeometryMath.Point p : GeometryMath.spiralOffsets(radius, height, turns)) {
			int x = baseCenter.getX() + p.x();
			int y = baseCenter.getY() + p.y();
			int z = baseCenter.getZ() + p.z();
			buffer.set(x, y, z, palette.pickAt(seed, x, y, z));
		}
	}

	/**
	 * Extends support columns downward from {@code floorY - 1} up to {@code maxDrop} blocks
	 * wherever already-loaded terrain below the structure footprint is replaceable (air/water/lava).
	 * Never force-loads unloaded chunks.
	 */
	public void adaptTerrainFoundation(ServerLevel level, int minX, int minZ, int maxX, int maxZ,
			int floorY, int maxDrop, Palette<BlockState> palette) {
		int dropLimit = Math.max(0, maxDrop);
		if (dropLimit == 0) {
			return;
		}
		int minY = level.getMinY();
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				// Only inspect already-loaded columns so foundation planning never triggers chunk loads.
				cursor.set(x, floorY - 1, z);
				if (!level.isLoaded(cursor)) {
					continue;
				}
				for (int dy = 1; dy <= dropLimit; dy++) {
					int y = floorY - dy;
					if (y <= minY) {
						break;
					}
					cursor.set(x, y, z);
					if (!level.getBlockState(cursor).canBeReplaced()) {
						break;
					}
					buffer.set(x, y, z, palette.pickAt(seed, x, y, z));
				}
			}
		}
	}
}
