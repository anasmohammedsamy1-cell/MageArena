package com.magearena.world.build;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Assembles modular {@link RoomPiece}s along +Z with seeded room centers and connecting doorways.
 */
public final class ModularLayout {
	public record PlacedRoom(String id, BlockPos start, BlockPos center, BlockPos end) {
	}

	private ModularLayout() {
	}

	public static List<PlacedRoom> assembleLinear(ProceduralBuilder builder, BlockPos origin,
			List<RoomPiece> pieces, int gapBetweenRooms, long layoutSeed) {
		Random rng = new Random(layoutSeed);
		List<PlacedRoom> placed = new ArrayList<>(pieces.size());
		BlockPos cursor = origin;
		for (int i = 0; i < pieces.size(); i++) {
			RoomPiece piece = pieces.get(i);
			boolean openEntrance = (i > 0);
			boolean openExit = (i < pieces.size() - 1);
			// Small seeded variation: could swap accent style or corridor spacing in full dungeons (S16+).
			int corridor = gapBetweenRooms + (i > 0 ? rng.nextInt(1) : 0);
			if (i > 0 && corridor > 0) {
				BlockPos bridgeStart = cursor.offset(0, 0, -corridor);
				builder.hollowBox(
						bridgeStart.getX() - 2, bridgeStart.getY(), bridgeStart.getZ(),
						bridgeStart.getX() + 2, bridgeStart.getY() + 4, cursor.getZ(),
						piece.wallPalette(), piece.floorPalette(), piece.ceilingPalette());
				builder.fillBox(
						bridgeStart.getX() - 1, bridgeStart.getY() + 1, bridgeStart.getZ(),
						bridgeStart.getX() + 1, bridgeStart.getY() + 3, cursor.getZ(),
						Palette.single(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()));
			}
			piece.build(builder, cursor, openEntrance, openExit);
			BlockPos center = cursor.offset(0, 1, piece.length() / 2);
			BlockPos end = cursor.offset(0, 0, piece.length());
			placed.add(new PlacedRoom(piece.id(), cursor, center, end));
			cursor = end.offset(0, 0, gapBetweenRooms);
		}
		return placed;
	}
}
