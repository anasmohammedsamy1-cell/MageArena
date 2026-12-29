package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Assembles linear sequences of {@link RoomPiece} chambers along +Z with connecting corridors,
 * pillar accents, cleared interiors, and open entrance/exit doorways.
 */
public final class ModularLayout {
	public record PlacedRoom(String id, BlockPos start, BlockPos center, BlockPos end) {
	}

	private static final int DOOR_HALF_WIDTH = 1;
	private static final int DOOR_HEIGHT = 3;
	private static final Palette<BlockState> AIR_PALETTE = Palette.single(Blocks.AIR.defaultBlockState());

	private ModularLayout() {
	}

	public static List<PlacedRoom> assembleLinear(ProceduralBuilder builder, BlockPos origin,
			List<RoomPiece> pieces, int corridorGap, long seed) {
		List<PlacedRoom> placed = new ArrayList<>(pieces.size());
		int ox = origin.getX();
		int oy = origin.getY();
		int curZ = origin.getZ();
		int gap = Math.max(0, corridorGap);
		BuildBuffer buf = builder.buffer();

		for (int i = 0; i < pieces.size(); i++) {
			RoomPiece piece = pieces.get(i);
			int hw = piece.halfWidth();
			int startZ = curZ;
			int endZ = curZ + piece.length();
			int topY = oy + piece.height();
			int centerZ = (startZ + endZ) / 2;

			// Floor and ceiling slabs.
			builder.fillBox(ox - hw, oy, startZ, ox + hw, oy, endZ, piece.floor());
			builder.fillBox(ox - hw, topY, startZ, ox + hw, topY, endZ, piece.ceiling());

			// Outer walls.
			builder.fillBox(ox - hw, oy + 1, startZ, ox - hw, topY - 1, endZ, piece.walls());
			builder.fillBox(ox + hw, oy + 1, startZ, ox + hw, topY - 1, endZ, piece.walls());
			builder.fillBox(ox - hw, oy + 1, startZ, ox + hw, topY - 1, startZ, piece.walls());
			builder.fillBox(ox - hw, oy + 1, endZ, ox + hw, topY - 1, endZ, piece.walls());

			// Clear chamber interior air so terrain never blocks rooms.
			builder.fillBox(ox - hw + 1, oy + 1, startZ + 1, ox + hw - 1, topY - 1, endZ - 1, AIR_PALETTE);

			// Corner accent pillars.
			for (int dy = 1; dy <= piece.height() - 1; dy++) {
				int py = oy + dy;
				builder.set(ox - hw, py, startZ, piece.accent());
				builder.set(ox + hw, py, startZ, piece.accent());
				builder.set(ox - hw, py, endZ, piece.accent());
				builder.set(ox + hw, py, endZ, piece.accent());
			}

			// Carve centered south & north doorways (3 wide x 3 tall).
			builder.fillBox(ox - DOOR_HALF_WIDTH, oy + 1, startZ,
					ox + DOOR_HALF_WIDTH, oy + DOOR_HEIGHT, startZ, AIR_PALETTE);
			builder.fillBox(ox - DOOR_HALF_WIDTH, oy + 1, endZ,
					ox + DOOR_HALF_WIDTH, oy + DOOR_HEIGHT, endZ, AIR_PALETTE);

			// Subtle accent trim above south doorway.
			for (int dx = -DOOR_HALF_WIDTH - 1; dx <= DOOR_HALF_WIDTH + 1; dx++) {
				buf.set(ox + dx, oy + DOOR_HEIGHT + 1, startZ,
						piece.accent().pickAt(seed, ox + dx, oy + DOOR_HEIGHT + 1, startZ));
			}

			placed.add(new PlacedRoom(
					piece.id(),
					new BlockPos(ox, oy, startZ),
					new BlockPos(ox, oy, centerZ),
					new BlockPos(ox, oy, endZ)));

			// Connecting enclosed corridor to the next room.
			if (i + 1 < pieces.size() && gap > 0) {
				int corrStart = endZ + 1;
				int corrEnd = endZ + gap - 1;
				if (corrStart <= corrEnd) {
					int corrHalfW = DOOR_HALF_WIDTH + 1;
					builder.fillBox(ox - corrHalfW, oy, corrStart, ox + corrHalfW, oy, corrEnd, piece.floor());
					builder.fillBox(ox - corrHalfW, oy + DOOR_HEIGHT + 1, corrStart,
							ox + corrHalfW, oy + DOOR_HEIGHT + 1, corrEnd, piece.ceiling());
					builder.fillBox(ox - corrHalfW, oy + 1, corrStart,
							ox - corrHalfW, oy + DOOR_HEIGHT, corrEnd, piece.walls());
					builder.fillBox(ox + corrHalfW, oy + 1, corrStart,
							ox + corrHalfW, oy + DOOR_HEIGHT, corrEnd, piece.walls());
					builder.fillBox(ox - DOOR_HALF_WIDTH, oy + 1, corrStart,
							ox + DOOR_HALF_WIDTH, oy + DOOR_HEIGHT, corrEnd, AIR_PALETTE);
				}
			}

			curZ = endZ + gap;
		}
		return placed;
	}
}
