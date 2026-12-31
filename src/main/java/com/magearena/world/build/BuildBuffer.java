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
 * In-memory staging buffer for procedural builds. Deduplicates repeated writes (last-write-wins)
 * and sorts operations by chunk coordinates for cache-friendly, chunk-safe placement.
 */
public final class BuildBuffer {
	private static final Comparator<BlockOp> CHUNK_ORDER = Comparator
			.comparingInt(BlockOp::chunkX)
			.thenComparingInt(BlockOp::chunkZ)
			.thenComparingInt(op -> op.pos().getY())
			.thenComparingInt(op -> op.pos().getZ())
			.thenComparingInt(op -> op.pos().getX());

	private final Map<BlockPos, BlockOp> ops = new LinkedHashMap<>();

	public BuildBuffer() {
	}

	public void set(BlockPos pos, BlockState state) {
		BlockPos immutable = pos.immutable();
		ops.put(immutable, new BlockOp(immutable, state));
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

	public List<BlockOp> sortedOps() {
		return sortedOps(new ArrayList<>(ops.values()));
	}

	/** Returns a deterministic chunk-first copy without mutating the caller's list. */
	public static List<BlockOp> sortedOps(List<BlockOp> input) {
		List<BlockOp> list = new ArrayList<>(input);
		list.sort(CHUNK_ORDER);
		return list;
	}

	/** Immediately writes all operations whose chunks are already loaded. Returns elapsed ms. */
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
