package com.magearena.world.build;

import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;

/**
 * Specification for a modular rectangular dungeon chamber assembled by {@link ModularLayout}.
 */
public record RoomPiece(
		String id,
		int halfWidth,
		int length,
		int height,
		Palette<BlockState> walls,
		Palette<BlockState> floor,
		Palette<BlockState> ceiling,
		Palette<BlockState> accent) {
	public RoomPiece {
		Objects.requireNonNull(id, "id");
		Objects.requireNonNull(walls, "walls");
		Objects.requireNonNull(floor, "floor");
		Objects.requireNonNull(ceiling, "ceiling");
		Objects.requireNonNull(accent, "accent");
		if (halfWidth < 2) {
			throw new IllegalArgumentException("RoomPiece halfWidth must be >= 2, got " + halfWidth);
		}
		if (length < 4) {
			throw new IllegalArgumentException("RoomPiece length must be >= 4, got " + length);
		}
		if (height < 4) {
			throw new IllegalArgumentException("RoomPiece height must be >= 4, got " + height);
		}
	}
}
