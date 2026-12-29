package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Procedural shape and terrain-adaptation builder that writes into a {@link BuildBuffer}.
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

	public void fillBox(int x1, int y1, int z1, int x2, int y2, int z2, Palette<BlockState> palette) {
		int minX = Math.min(x1, x2);
		int maxX = Math.max(x1, x2);
		int minY = Math.min(y1, y2);
		int maxY = Math.max(y1, y2);
		int minZ = Math.min(z1, z2);
		int maxZ = Math.max(z1, z2);
		for (int y = minY; y <= maxY; y++) {
			for (int z = minZ; z <= maxZ; z++) {
				for (int x = minX; x <= maxX; x++) {
					buffer.set(x, y, z, palette.pickAt(seed, x, y, z));
				}
			}
		}
	}

	public void sphere(BlockPos center, int radius, boolean hollow, Palette<BlockState> palette) {
		for (int dy = -radius; dy <= radius; dy++) {
			for (int dz = -radius; dz <= radius; dz++) {
				for (int dx = -radius; dx <= radius; dx++) {
					if (GeometryMath.inSphere(dx, dy, dz, radius, hollow)) {
						int x = center.getX() + dx;
						int y = center.getY() + dy;
						int z = center.getZ() + dz;
						buffer.set(x, y, z, palette.pickAt(seed, x, y, z));
					}
				}
			}
		}
	}

	public void cylinder(BlockPos baseCenter, int radius, int height, boolean hollow, Palette<BlockState> palette) {
		for (int dy = 0; dy < height; dy++) {
			int y = baseCenter.getY() + dy;
			for (int dz = -radius; dz <= radius; dz++) {
				for (int dx = -radius; dx <= radius; dx++) {
					if (GeometryMath.inCylinder(dx, dz, radius, hollow)) {
						int x = baseCenter.getX() + dx;
						int z = baseCenter.getZ() + dz;
						buffer.set(x, y, z, palette.pickAt(seed, x, y, z));
					}
				}
			}
		}
	}

	/**
	 * Builds a vertical arch rising from {@code baseCenter}. When {@code alongX} is false, the arch spans the X axis
	 * with depth along Z (used for north-south doorways).
	 */
	public void arch(BlockPos baseCenter, int halfSpan, int thickness, int depth, boolean alongX,
			Palette<BlockState> palette) {
		int thick = Math.max(1, thickness);
		int dep = Math.max(1, depth);
		int dMin = -(dep / 2);
		int dMax = dMin + dep - 1;
		for (int d = dMin; d <= dMax; d++) {
			for (int u = -halfSpan; u <= halfSpan; u++) {
				for (int dy = 0; dy <= halfSpan; dy++) {
					if (!GeometryMath.inArchRing(u, dy, halfSpan, thick)) {
						continue;
					}
					int x = alongX ? baseCenter.getX() + d : baseCenter.getX() + u;
					int y = baseCenter.getY() + dy;
					int z = alongX ? baseCenter.getZ() + u : baseCenter.getZ() + d;
					buffer.set(x, y, z, palette.pickAt(seed, x, y, z));
				}
			}
		}
	}

	/** Builds a decorative ascending spiral column around {@code baseCenter}. */
	public void spiral(BlockPos baseCenter, double radius, int height, double turns, Palette<BlockState> palette) {
		int steps = Math.max(16, height * 10);
		for (int i = 0; i <= steps; i++) {
			double t = i / (double) steps;
			double angle = t * turns * Math.PI * 2.0;
			int x = baseCenter.getX() + (int) Math.round(Math.cos(angle) * radius);
			int y = baseCenter.getY() + (int) Math.round(t * height);
			int z = baseCenter.getZ() + (int) Math.round(Math.sin(angle) * radius);
			buffer.set(x, y, z, palette.pickAt(seed, x, y, z));
		}
	}

	/** Extends foundation blocks downward under air/replaceable spaces to anchor the structure to uneven terrain. */
	public void adaptTerrainFoundation(ServerLevel level, int minX, int minZ, int maxX, int maxZ,
			int topY, int maxDrop, Palette<BlockState> foundation) {
		int dropLimit = Math.max(0, maxDrop);
		int floorY = Math.max(level.getMinY(), topY - dropLimit);
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int z = minZ; z <= maxZ; z++) {
			for (int x = minX; x <= maxX; x++) {
				cursor.set(x, topY, z);
				if (!level.isLoaded(cursor)) {
					continue;
				}
				for (int y = topY - 1; y >= floorY; y--) {
					cursor.set(x, y, z);
					if (!level.isLoaded(cursor)) {
						break;
					}
					if (!level.getBlockState(cursor).canBeReplaced()) {
						break;
					}
					buffer.set(x, y, z, foundation.pickAt(seed, x, y, z));
				}
			}
		}
	}
}
