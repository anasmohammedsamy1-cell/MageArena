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
 * Deduplicated, chunk-sorted buffer of planned {@link BlockOp} writes.
 * Later writes at the same {@link BlockPos} overwrite earlier ones.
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
		set(new BlockPos(x, y, z), state);
	}

	public int size() {
		return ops.size();
	}

	public boolean isEmpty() {
		return ops.isEmpty();
	}

	/** Returns all planned writes sorted by chunk (X, Z) then Y, Z, X for cache-friendly chunk placement. */
	public List<BlockOp> sortedOps() {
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

	/** Immediately stamps every op whose chunk is currently loaded. Returns elapsed milliseconds. */
	public long stampImmediate(ServerLevel level) {
		long startNs = System.nanoTime();
		for (BlockOp op : sortedOps()) {
			if (level.isLoaded(op.pos())) {
				level.setBlock(op.pos(), op.state(), Block.UPDATE_CLIENTS);
			}
		}
		return (System.nanoTime() - startNs) / 1_000_000L;
	}
}
