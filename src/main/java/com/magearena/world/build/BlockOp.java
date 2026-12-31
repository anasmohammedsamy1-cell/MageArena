package com.magearena.world.build;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;

/** Immutable scheduled block placement operation. */
public record BlockOp(BlockPos pos, BlockState state) {
	public static final Codec<BlockOp> CODEC = RecordCodecBuilder.create(i -> i.group(
			BlockPos.CODEC.fieldOf("pos").forGetter(BlockOp::pos),
			BlockState.CODEC.fieldOf("state").forGetter(BlockOp::state)
	).apply(i, BlockOp::new));

	public BlockOp {
		Objects.requireNonNull(pos, "pos");
		Objects.requireNonNull(state, "state");
		pos = pos.immutable();
	}

	public int chunkX() {
		return pos.getX() >> 4;
	}

	public int chunkZ() {
		return pos.getZ() >> 4;
	}
}
