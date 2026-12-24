package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Assembles modular {@link RoomPiece} definitions into connected linear dungeon layouts. */
public final class ModularLayout {
	public record PlacedRoom(
			String id,
			BlockPos start,
			BlockPos center,
			BlockPos end,
			int halfWidth,
			int length,
			int height) {
	}

	private ModularLayout() {
	}

	/** Places a sequence of rooms end-to-end along +Z, joined by short arched corridors. */
	public static List<PlacedRoom> assembleLinear(ProceduralBuilder builder, BlockPos origin,
			List<RoomPiece> pieces, int corridorLength, long seed) {
		List<PlacedRoom> placed = new ArrayList<>(pieces.size());
		int baseX = origin.getX();
		int floorY = origin.getY();
		int curZ = origin.getZ();
		int gap = Math.max(0, corridorLength);
		Palette<BlockState> air = Palette.single(Blocks.AIR.defaultBlockState());

		for (int i = 0; i < pieces.size(); i++) {
			RoomPiece p = pieces.get(i);
			int minX = baseX - p.halfWidth();
			int maxX = baseX + p.halfWidth();
			int startZ = curZ;
			int endZ = curZ + p.length() - 1;
			int ceilY = floorY + p.height();

			// Solid floor and ceiling slabs.
			builder.fillBox(minX, floorY, startZ, maxX, floorY, endZ, p.floor());
			builder.fillBox(minX, ceilY, startZ, maxX, ceilY, endZ, p.ceiling());

			// Hollow interior volume.
			builder.fillBox(minX + 1, floorY + 1, startZ + 1, maxX - 1, ceilY - 1, endZ - 1, air);

			// Four outer walls.
			builder.fillBox(minX, floorY + 1, startZ, minX, ceilY - 1, endZ, p.walls());
			builder.fillBox(maxX, floorY + 1, startZ, maxX, ceilY - 1, endZ, p.walls());
			builder.fillBox(minX, floorY + 1, startZ, maxX, ceilY - 1, startZ, p.walls());
			builder.fillBox(minX, floorY + 1, endZ, maxX, ceilY - 1, endZ, p.walls());

			// Corner accent pillars.
			builder.fillBox(minX, floorY + 1, startZ, minX, ceilY - 1, startZ, p.accent());
			builder.fillBox(maxX, floorY + 1, startZ, maxX, ceilY - 1, startZ, p.accent());
			builder.fillBox(minX, floorY + 1, endZ, minX, ceilY - 1, endZ, p.accent());
			builder.fillBox(maxX, floorY + 1, endZ, maxX, ceilY - 1, endZ, p.accent());

			// Carve 3x3 doorway openings on the south (entrance) and north (exit) walls.
			builder.fillBox(baseX - 1, floorY + 1, startZ, baseX + 1, floorY + 3, startZ, air);
			builder.fillBox(baseX - 1, floorY + 1, endZ, baseX + 1, floorY + 3, endZ, air);

			BlockPos start = new BlockPos(baseX, floorY, startZ);
			BlockPos end = new BlockPos(baseX, floorY, endZ);
			BlockPos center = new BlockPos(baseX, floorY + 1, (startZ + endZ) / 2);
			placed.add(new PlacedRoom(p.id(), start, center, end, p.halfWidth(), p.length(), p.height()));

			// Connect to next room with a 3-wide stone corridor along +Z.
			if (i < pieces.size() - 1 && gap > 0) {
				int cz1 = endZ + 1;
				int cz2 = endZ + gap;
				builder.fillBox(baseX - 2, floorY, cz1, baseX + 2, floorY, cz2, p.floor());
				builder.fillBox(baseX - 2, floorY + 4, cz1, baseX + 2, floorY + 4, cz2, p.ceiling());
				builder.fillBox(baseX - 2, floorY + 1, cz1, baseX - 2, floorY + 3, cz2, p.accent());
				builder.fillBox(baseX + 2, floorY + 1, cz1, baseX + 2, floorY + 3, cz2, p.accent());
				builder.fillBox(baseX - 1, floorY + 1, cz1, baseX + 1, floorY + 3, cz2, air);
				curZ = cz2 + 1;
			} else {
				curZ = endZ + 1;
			}
		}
		return placed;
	}
}
