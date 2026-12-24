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
 * Deduplicated, chunk-sorted list of {@link BlockOp}s ready to be stamped immediately
 * (for tiny pieces / GameTests) or submitted to {@link PlacementScheduler} (for zero-spike builds).
 */
public final class BuildBuffer {
	private final Map<BlockPos, BlockState> ops = new LinkedHashMap<>();
	private int minX = Integer.MAX_VALUE;
	private int minY = Integer.MAX_VALUE;
	private int minZ = Integer.MAX_VALUE;
	private int maxX = Integer.MIN_VALUE;
	private int maxY = Integer.MIN_VALUE;
	private int maxZ = Integer.MIN_VALUE;

	public void set(BlockPos pos, BlockState state) {
		BlockPos immutable = pos.immutable();
		ops.put(immutable, state);
		if (immutable.getX() < minX) minX = immutable.getX();
		if (immutable.getY() < minY) minY = immutable.getY();
		if (immutable.getZ() < minZ) minZ = immutable.getZ();
		if (immutable.getX() > maxX) maxX = immutable.getX();
		if (immutable.getY() > maxY) maxY = immutable.getY();
		if (immutable.getZ() > maxZ) maxZ = immutable.getZ();
	}

	public int size() {
		return ops.size();
	}

	public boolean isEmpty() {
		return ops.isEmpty();
	}

	public BlockPos min() {
		return isEmpty() ? BlockPos.ZERO : new BlockPos(minX, minY, minZ);
	}

	public BlockPos max() {
		return isEmpty() ? BlockPos.ZERO : new BlockPos(maxX, maxY, maxZ);
	}

	/** Returns ops sorted by chunk (XZ) so placement touches chunks cleanly and avoids thrashing. */
	public List<BlockOp> toChunkSortedList() {
		List<BlockOp> list = new ArrayList<>(ops.size());
		for (var e : ops.entrySet()) {
			list.add(new BlockOp(e.getKey(), e.getValue()));
		}
		list.sort(Comparator.comparingInt((BlockOp o) -> o.pos().getX() >> 4)
				.thenComparingInt(o -> o.pos().getZ() >> 4)
				.thenComparingInt(o -> o.pos().getY()));
		return list;
	}

	/**
	 * Immediately stamps all loaded ops into {@code level} (used for tests or tiny pieces).
	 * Returns elapsed milliseconds.
	 */
	public long stampImmediate(ServerLevel level) {
		long startNs = System.nanoTime();
		for (BlockOp op : toChunkSortedList()) {
			if (level.isLoaded(op.pos())) {
				level.setBlock(op.pos(), op.state(), Block.UPDATE_CLIENTS);
			}
		}
		return (System.nanoTime() - startNs) / 1_000_000L;
	}
}
