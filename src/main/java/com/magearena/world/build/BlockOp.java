package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** A single deferred block placement inside a {@link BuildBuffer}. */
public record BlockOp(BlockPos pos, BlockState state) {
	public BlockOp {
		pos = pos.immutable();
	}

	public int chunkX() {
		return pos.getX() >> 4;
	}

	public int chunkZ() {
		return pos.getZ() >> 4;
	}
}
