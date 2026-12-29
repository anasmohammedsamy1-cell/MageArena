package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Deterministic procedural geometry helper writing into a {@link BuildBuffer}.
 */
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

	public void set(int x, int y, int z, Palette<BlockState> palette) {
		buffer.set(x, y, z, palette.pickAt(seed, x, y, z));
	}

	public void fillBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Palette<BlockState> palette) {
		int x0 = Math.min(minX, maxX);
		int x1 = Math.max(minX, maxX);
		int y0 = Math.min(minY, maxY);
		int y1 = Math.max(minY, maxY);
		int z0 = Math.min(minZ, maxZ);
		int z1 = Math.max(minZ, maxZ);
		for (int y = y0; y <= y1; y++) {
			for (int z = z0; z <= z1; z++) {
				for (int x = x0; x <= x1; x++) {
					set(x, y, z, palette);
				}
			}
		}
	}

	public void sphere(BlockPos center, int radius, boolean hollow, Palette<BlockState> palette) {
		for (GeometryMath.Point3i p : GeometryMath.sphereOffsets(radius, hollow)) {
			set(center.getX() + p.x(), center.getY() + p.y(), center.getZ() + p.z(), palette);
		}
	}

	public void cylinder(BlockPos baseCenter, int radius, int height, boolean hollow, Palette<BlockState> palette) {
		for (GeometryMath.Point3i p : GeometryMath.cylinderOffsets(radius, height, hollow)) {
			set(baseCenter.getX() + p.x(), baseCenter.getY() + p.y(), baseCenter.getZ() + p.z(), palette);
		}
	}

	public void arch(BlockPos baseCenter, int halfSpan, int depth, int pillarHeight, boolean alongZ,
			Palette<BlockState> palette) {
		for (GeometryMath.Point3i p : GeometryMath.archOffsets(halfSpan, depth, pillarHeight, alongZ)) {
			set(baseCenter.getX() + p.x(), baseCenter.getY() + p.y(), baseCenter.getZ() + p.z(), palette);
		}
	}

	public void spiral(BlockPos baseCenter, double radius, int height, double turns, Palette<BlockState> palette) {
		for (GeometryMath.Point3i p : GeometryMath.spiralOffsets(radius, height, turns)) {
			set(baseCenter.getX() + p.x(), baseCenter.getY() + p.y(), baseCenter.getZ() + p.z(), palette);
		}
	}

	/**
	 * Extends support columns downward from {@code floorY - 1} up to {@code maxDrop} blocks
	 * whenever terrain underneath is replaceable (air, fluids, foliage). Never force-loads chunks.
	 */
	public void adaptTerrainFoundation(ServerLevel level, int minX, int minZ, int maxX, int maxZ,
			int floorY, int maxDrop, Palette<BlockState> foundation) {
		int x0 = Math.min(minX, maxX);
		int x1 = Math.max(minX, maxX);
		int z0 = Math.min(minZ, maxZ);
		int z1 = Math.max(minZ, maxZ);
		int minAllowedY = level.getMinY() + 1;
		int drop = Math.max(0, maxDrop);
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

		for (int z = z0; z <= z1; z++) {
			for (int x = x0; x <= x1; x++) {
				for (int dy = 1; dy <= drop; dy++) {
					int y = floorY - dy;
					if (y < minAllowedY) {
						break;
					}
					cursor.set(x, y, z);
					if (!level.isLoaded(cursor)) {
						break;
					}
					if (!level.getBlockState(cursor).canBeReplaced()) {
						break;
					}
					set(x, y, z, foundation);
				}
			}
		}
	}
}
