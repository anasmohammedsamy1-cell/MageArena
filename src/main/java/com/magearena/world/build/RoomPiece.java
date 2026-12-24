package com.magearena.world.build;

import net.minecraft.world.level.block.state.BlockState;

/** Definition of a modular rectangular room piece used by {@link ModularLayout}. */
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
