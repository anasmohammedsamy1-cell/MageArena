package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Modular room-piece descriptor used by {@link ModularLayout} to assemble dungeons from seeded pieces.
 */
public record RoomPiece(
		String id,
		int halfWidth,
		int length,
		int height,
		Palette<BlockState> wallPalette,
		Palette<BlockState> floorPalette,
		Palette<BlockState> ceilingPalette,
		Palette<BlockState> accentPalette) {

	/** Carves a room extending along +Z from {@code start} with optional north/south doorway arches. */
	public void build(ProceduralBuilder builder, BlockPos start, boolean openEntrance, boolean openExit) {
		int x1 = start.getX() - halfWidth;
		int x2 = start.getX() + halfWidth;
		int y1 = start.getY();
		int y2 = start.getY() + height;
		int z1 = start.getZ();
		int z2 = start.getZ() + length;

		builder.hollowBox(x1, y1, z1, x2, y2, z2, wallPalette, floorPalette, ceilingPalette);
		builder.cornerPillars(new BlockPos(start.getX(), y1 + 1, (z1 + z2) / 2),
				Math.max(1, halfWidth - 1), Math.max(1, length / 2 - 1), height - 1, accentPalette);

		if (openEntrance) {
			builder.fillBox(start.getX() - 1, y1 + 1, z1, start.getX() + 1, y1 + 3, z1,
					Palette.single(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()));
		}
		if (openExit) {
			builder.fillBox(start.getX() - 1, y1 + 1, z2, start.getX() + 1, y1 + 3, z2,
					Palette.single(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()));
		}
	}
}
