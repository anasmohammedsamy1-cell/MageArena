package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** One immutable block placement operation emitted by the procedural builder toolkit. */
public record BlockOp(BlockPos pos, BlockState state) {
}
