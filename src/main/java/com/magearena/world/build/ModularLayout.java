package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Lays out modular dungeon chambers sequentially along {@code +Z} with connecting corridors and clear doorways.
 */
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

	public static List<PlacedRoom> assembleLinear(ProceduralBuilder b, BlockPos origin, List<RoomPiece> pieces,
			int corridorGap, long seed) {
		List<PlacedRoom> placed = new ArrayList<>(pieces.size());
		Palette<BlockState> air = Palette.single(Blocks.AIR.defaultBlockState());
		int ox = origin.getX();
		int oy = origin.getY();
		int cursorZ = origin.getZ();

		for (int i = 0; i < pieces.size(); i++) {
			RoomPiece p = pieces.get(i);
			int minZ = cursorZ;
			int maxZ = minZ + p.length();
			int minX = ox - p.halfWidth();
			int maxX = ox + p.halfWidth();
			int ceilY = oy + p.height();

			// Shell: floor, ceiling, side walls, front/back walls.
			b.fillBox(minX, oy, minZ, maxX, oy, maxZ, p.floor());
			b.fillBox(minX, ceilY, minZ, maxX, ceilY, maxZ, p.ceiling());
			b.fillBox(minX, oy + 1, minZ, minX, ceilY - 1, maxZ, p.walls());
			b.fillBox(maxX, oy + 1, minZ, maxX, ceilY - 1, maxZ, p.walls());
			b.fillBox(minX, oy + 1, minZ, maxX, ceilY - 1, minZ, p.walls());
			b.fillBox(minX, oy + 1, maxZ, maxX, ceilY - 1, maxZ, p.walls());

			// Clear interior air volume.
			b.fillBox(minX + 1, oy + 1, minZ + 1, maxX - 1, ceilY - 1, maxZ - 1, air);

			// Corner accent pillars inside the chamber.
			for (int dy = 1; dy < p.height(); dy++) {
				int y = oy + dy;
				b.buffer().set(minX + 1, y, minZ + 1, p.accent().pickAt(seed, minX + 1, y, minZ + 1));
				b.buffer().set(maxX - 1, y, minZ + 1, p.accent().pickAt(seed, maxX - 1, y, minZ + 1));
				b.buffer().set(minX + 1, y, maxZ - 1, p.accent().pickAt(seed, minX + 1, y, maxZ - 1));
				b.buffer().set(maxX - 1, y, maxZ - 1, p.accent().pickAt(seed, maxX - 1, y, maxZ - 1));
			}

			// Entrance and exit doorways (3 wide, 3 tall).
			b.fillBox(ox - 1, oy + 1, minZ, ox + 1, oy + 3, minZ, air);
			b.fillBox(ox - 1, oy + 1, maxZ, ox + 1, oy + 3, maxZ, air);

			int centerZ = (minZ + maxZ) / 2;
			placed.add(new PlacedRoom(
					p.id(),
					new BlockPos(ox, oy, minZ),
					new BlockPos(ox, oy + 1, centerZ),
					new BlockPos(ox, oy, maxZ),
					p.halfWidth(),
					p.length(),
					p.height()));

			// Connecting corridor to the next room.
			if (i + 1 < pieces.size() && corridorGap > 0) {
				int cStart = maxZ + 1;
				int cEnd = maxZ + corridorGap;
				b.fillBox(ox - 2, oy, cStart, ox + 2, oy, cEnd, p.floor());
				b.fillBox(ox - 2, oy + 4, cStart, ox + 2, oy + 4, cEnd, p.ceiling());
				b.fillBox(ox - 2, oy + 1, cStart, ox - 2, oy + 3, cEnd, p.walls());
				b.fillBox(ox + 2, oy + 1, cStart, ox + 2, oy + 3, cEnd, p.walls());
				b.fillBox(ox - 1, oy + 1, cStart, ox + 1, oy + 3, cEnd, air);
				cursorZ = cEnd + 1;
			} else {
				cursorZ = maxZ;
			}
		}

		return placed;
	}
}
