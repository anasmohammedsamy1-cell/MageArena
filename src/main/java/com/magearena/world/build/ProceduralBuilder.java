package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Procedural structure authoring toolkit (sphere, cylinder, arch, spiral, noise, symmetry,
 * palette-based blocks, and terrain foundation adaptation). All operations emit into a {@link BuildBuffer}
 * so callers can place chunk-safely via {@link PlacementScheduler}.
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
		int ax = Math.min(x1, x2), bx = Math.max(x1, x2);
		int ay = Math.min(y1, y2), by = Math.max(y1, y2);
		int az = Math.min(z1, z2), bz = Math.max(z1, z2);
		for (int x = ax; x <= bx; x++) {
			for (int y = ay; y <= by; y++) {
				for (int z = az; z <= bz; z++) {
					buffer.set(new BlockPos(x, y, z), palette.pickAt(seed, x, y, z));
				}
			}
		}
	}

	public void hollowBox(int x1, int y1, int z1, int x2, int y2, int z2,
			Palette<BlockState> wallPalette, Palette<BlockState> floorPalette, Palette<BlockState> ceilingPalette) {
		int ax = Math.min(x1, x2), bx = Math.max(x1, x2);
		int ay = Math.min(y1, y2), by = Math.max(y1, y2);
		int az = Math.min(z1, z2), bz = Math.max(z1, z2);
		BlockState air = Blocks.AIR.defaultBlockState();
		for (int x = ax; x <= bx; x++) {
			for (int y = ay; y <= by; y++) {
				for (int z = az; z <= bz; z++) {
					boolean isFloor = (y == ay);
					boolean isCeiling = (y == by);
					boolean isWall = (x == ax || x == bx || z == az || z == bz);
					if (isFloor) {
						buffer.set(new BlockPos(x, y, z), floorPalette.pickAt(seed, x, y, z));
					} else if (isCeiling) {
						buffer.set(new BlockPos(x, y, z), ceilingPalette.pickAt(seed, x, y, z));
					} else if (isWall) {
						buffer.set(new BlockPos(x, y, z), wallPalette.pickAt(seed, x, y, z));
					} else {
						buffer.set(new BlockPos(x, y, z), air);
					}
				}
			}
		}
	}

	public void sphere(BlockPos center, int radius, boolean hollow, Palette<BlockState> palette) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dy = -radius; dy <= radius; dy++) {
				for (int dz = -radius; dz <= radius; dz++) {
					if (GeometryMath.inSphere(dx, dy, dz, radius, hollow)) {
						int x = center.getX() + dx;
						int y = center.getY() + dy;
						int z = center.getZ() + dz;
						buffer.set(new BlockPos(x, y, z), palette.pickAt(seed, x, y, z));
					}
				}
			}
		}
	}

	public void cylinder(BlockPos baseCenter, int radius, int height, boolean hollow, Palette<BlockState> palette) {
		for (int dy = 0; dy < height; dy++) {
			int y = baseCenter.getY() + dy;
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					if (GeometryMath.inCylinder(dx, dz, radius, hollow)) {
						int x = baseCenter.getX() + dx;
						int z = baseCenter.getZ() + dz;
						buffer.set(new BlockPos(x, y, z), palette.pickAt(seed, x, y, z));
					}
				}
			}
		}
	}

	public void arch(BlockPos baseCenter, int halfSpan, int thickness, int depth, boolean alongZ, Palette<BlockState> palette) {
		for (int dx = -halfSpan; dx <= halfSpan; dx++) {
			for (int dy = 0; dy <= halfSpan * 2; dy++) {
				if (!GeometryMath.inArch(dx, dy, halfSpan, thickness)) {
					continue;
				}
				for (int d = 0; d < depth; d++) {
					int x = alongZ ? baseCenter.getX() + d : baseCenter.getX() + dx;
					int z = alongZ ? baseCenter.getZ() + dx : baseCenter.getZ() + d;
					int y = baseCenter.getY() + dy;
					buffer.set(new BlockPos(x, y, z), palette.pickAt(seed, x, y, z));
				}
			}
		}
	}

	public void spiral(BlockPos baseCenter, double radius, int height, double turns, Palette<BlockState> palette) {
		for (GeometryMath.IntPos rel : GeometryMath.spiralPoints(radius, height, turns)) {
			int x = baseCenter.getX() + rel.x();
			int y = baseCenter.getY() + rel.y();
			int z = baseCenter.getZ() + rel.z();
			buffer.set(new BlockPos(x, y, z), palette.pickAt(seed, x, y, z));
		}
	}

	/** Applies deterministic 2D value-noise surface blocks inside an XZ rectangle. */
	public void noiseLayer(int x1, int z1, int x2, int z2, int y, double scale,
			double threshold, Palette<BlockState> palette) {
		int ax = Math.min(x1, x2), bx = Math.max(x1, x2);
		int az = Math.min(z1, z2), bz = Math.max(z1, z2);
		for (int x = ax; x <= bx; x++) {
			for (int z = az; z <= bz; z++) {
				if (GeometryMath.valueNoise2d(seed, x, z, scale) >= threshold) {
					buffer.set(new BlockPos(x, y, z), palette.pickAt(seed, x, y, z));
				}
			}
		}
	}

	/** Mirrors relative offset points symmetrically around {@code origin} (X, Z, or 4-way). */
	public void placeMirrored(BlockPos origin, List<GeometryMath.IntPos> relativeOffsets,
			boolean mirrorX, boolean mirrorZ, Palette<BlockState> palette) {
		for (GeometryMath.IntPos rel : GeometryMath.mirror(relativeOffsets, mirrorX, mirrorZ)) {
			int x = origin.getX() + rel.x();
			int y = origin.getY() + rel.y();
			int z = origin.getZ() + rel.z();
			buffer.set(new BlockPos(x, y, z), palette.pickAt(seed, x, y, z));
		}
	}

	/**
	 * Adapts a structure's footprint to terrain below {@code baseY} by dropping support pillars
	 * downward up to {@code maxDrop} blocks wherever existing ground is air/liquid/replaceable.
	 */
	public void adaptTerrainFoundation(ServerLevel level, int x1, int z1, int x2, int z2, int baseY,
			int maxDrop, Palette<BlockState> foundationPalette) {
		int ax = Math.min(x1, x2), bx = Math.max(x1, x2);
		int az = Math.min(z1, z2), bz = Math.max(z1, z2);
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int x = ax; x <= bx; x++) {
			for (int z = az; z <= bz; z++) {
				for (int dy = 1; dy <= maxDrop; dy++) {
					int y = baseY - dy;
					cursor.set(x, y, z);
					if (!level.isLoaded(cursor)) {
						break;
					}
					if (!level.getBlockState(cursor).canBeReplaced()) {
						break;
					}
					buffer.set(cursor.immutable(), foundationPalette.pickAt(seed, x, y, z));
				}
			}
		}
	}

	/** Convenience: build a 4-way symmetric set of decorative pillars around {@code center}. */
	public void cornerPillars(BlockPos center, int offsetX, int offsetZ, int height, Palette<BlockState> palette) {
		List<GeometryMath.IntPos> oneCorner = new ArrayList<>(height);
		for (int dy = 0; dy < height; dy++) {
			oneCorner.add(new GeometryMath.IntPos(offsetX, dy, offsetZ));
		}
		placeMirrored(center, oneCorner, true, true, palette);
	}
}
