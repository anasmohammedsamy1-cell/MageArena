package com.magearena.world.build;

import net.minecraft.world.level.block.state.BlockState;

/** Blueprint dimensions and material palettes for one modular dungeon chamber. */
public record RoomPiece(
		String id,
		int halfWidth,
		int length,
		int height,
		Palette<BlockState> walls,
		Palette<BlockState> floor,
		Palette<BlockState> ceiling,
		Palette<BlockState> accent) {
}
