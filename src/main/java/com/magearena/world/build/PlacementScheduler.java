package com.magearena.world.build;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.LongConsumer;

/**
 * Chunk-safe incremental block placement scheduler.
 * Places at most {@code world.maxBlocksPerPlacementTick} blocks per server tick, skips unloaded chunks
 * (retrying later without force-loading), and reports total generation/placement time in milliseconds.
 */
public final class PlacementScheduler {
	private static final class Job {
		final String name;
		final Identifier dimensionId;
		final List<BlockOp> ops;
		final long startTimeNs;
		final LongConsumer onCompleteMs;
		int cursor = 0;

		Job(String name, Identifier dimensionId, List<BlockOp> ops, LongConsumer onCompleteMs) {
			this.name = name;
			this.dimensionId = dimensionId;
			this.ops = ops;
			this.startTimeNs = System.nanoTime();
			this.onCompleteMs = onCompleteMs;
		}
	}

	private static final Deque<Job> QUEUE = new ArrayDeque<>();

	private PlacementScheduler() {
	}

	/** Enqueues a {@link BuildBuffer} for chunk-safe gradual placement. */
	public static int enqueue(String name, ServerLevel level, BuildBuffer buffer, LongConsumer onCompleteMs) {
		if (buffer == null || buffer.isEmpty()) {
			if (onCompleteMs != null) {
				onCompleteMs.accept(0L);
			}
			return 0;
		}
		List<BlockOp> sorted = buffer.toChunkSortedList();
		QUEUE.addLast(new Job(name, level.dimension().identifier(), sorted, onCompleteMs));
		return sorted.size();
	}

	public static int pendingJobs() {
		return QUEUE.size();
	}

	public static void clear() {
		QUEUE.clear();
	}

	/** Called every server tick from {@code MageArena.onServerTick}. */
	public static void tick(MinecraftServer server) {
		if (QUEUE.isEmpty()) {
			return;
		}
		int budget = Math.max(16, ConfigManager.get().world.maxBlocksPerPlacementTick);
		int placed = 0;
		while (!QUEUE.isEmpty() && placed < budget) {
			Job job = QUEUE.peekFirst();
			ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, job.dimensionId));
			if (level == null) {
				QUEUE.pollFirst();
				continue;
			}
			while (job.cursor < job.ops.size() && placed < budget) {
				BlockOp op = job.ops.get(job.cursor++);
				if (level.isLoaded(op.pos())) {
					level.setBlock(op.pos(), op.state(), Block.UPDATE_CLIENTS);
					placed++;
				}
			}
			if (job.cursor >= job.ops.size()) {
				QUEUE.pollFirst();
				long ms = (System.nanoTime() - job.startTimeNs) / 1_000_000L;
				MageArena.LOGGER.info("Placed structure '{}' ({} ops) in {} ms", job.name, job.ops.size(), ms);
				if (job.onCompleteMs != null) {
					job.onCompleteMs.accept(ms);
				}
			}
		}
	}
}
