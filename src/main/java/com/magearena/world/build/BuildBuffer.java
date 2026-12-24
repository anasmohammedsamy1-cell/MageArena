package com.magearena.world.build;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory block staging buffer that deduplicates writes by position and emits
 * chunk-sorted {@link BlockOp} lists for cache-friendly, chunk-safe placement.
 */
public final class BuildBuffer {
	private final Map<BlockPos, BlockState> ops = new LinkedHashMap<>();

	public void set(BlockPos pos, BlockState state) {
		if (pos == null || state == null) {
			return;
		}
		ops.put(pos.immutable(), state);
	}

	public void set(int x, int y, int z, BlockState state) {
		if (state == null) {
			return;
		}
		ops.put(new BlockPos(x, y, z), state);
	}

	public BlockState get(BlockPos pos) {
		return ops.get(pos);
	}

	public int size() {
		return ops.size();
	}

	public boolean isEmpty() {
		return ops.isEmpty();
	}

	/** Returns all staged operations sorted by chunk coordinates, then bottom-to-top Y. */
	public List<BlockOp> toChunkSortedOps() {
		List<BlockOp> list = new ArrayList<>(ops.size());
		for (Map.Entry<BlockPos, BlockState> entry : ops.entrySet()) {
			list.add(new BlockOp(entry.getKey(), entry.getValue()));
		}
		list.sort(Comparator
				.comparingInt(BlockOp::chunkX)
				.thenComparingInt(BlockOp::chunkZ)
				.thenComparingInt(op -> op.pos().getY())
				.thenComparingInt(op -> op.pos().getZ())
				.thenComparingInt(op -> op.pos().getX()));
		return list;
	}

	/** Immediately writes every staged operation whose chunk is already loaded. Returns elapsed ms. */
	public long stampImmediate(ServerLevel level) {
		long startNs = System.nanoTime();
		for (BlockOp op : toChunkSortedOps()) {
			if (level.isLoaded(op.pos())) {
				level.setBlock(op.pos(), op.state(), Block.UPDATE_ALL);
			}
		}
		return (System.nanoTime() - startNs) / 1_000_000L;
	}
}
