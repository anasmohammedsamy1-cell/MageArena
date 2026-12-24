package com.magearena.world.build;

import com.magearena.MageArena;
import com.magearena.config.ConfigManager;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;

/**
 * Chunk-safe, tick-budgeted block placement queue.
 *
 * <p>Operations targeting unloaded chunks are deferred (never force-loaded and never dropped)
 * and retried once per second until the player or generator loads those chunks.
 */
public final class PlacementScheduler {
	private static final class Job {
		final String name;
		final ResourceKey<Level> dimension;
		final ArrayDeque<BlockOp> pending;
		final List<BlockOp> deferred = new ArrayList<>();
		final LongConsumer onCompleteMs;
		final long startedNs;

		Job(String name, ResourceKey<Level> dimension, List<BlockOp> ops, LongConsumer onCompleteMs) {
			this.name = name;
			this.dimension = dimension;
			this.pending = new ArrayDeque<>(ops);
			this.onCompleteMs = onCompleteMs;
			this.startedNs = System.nanoTime();
		}
	}

	private static final int DEFERRED_RETRY_INTERVAL_TICKS = 20;
	private static final Map<String, Job> JOBS = new LinkedHashMap<>();

	private PlacementScheduler() {
	}

	/** Enqueues or replaces {@code jobName} with {@code buffer}. Returns total queued block ops. */
	public static int enqueue(String jobName, ServerLevel level, BuildBuffer buffer, LongConsumer onCompleteMs) {
		if (buffer == null || buffer.isEmpty()) {
			if (onCompleteMs != null) {
				onCompleteMs.accept(0L);
			}
			return 0;
		}
		List<BlockOp> ops = buffer.toChunkSortedOps();
		JOBS.put(jobName, new Job(jobName, level.dimension(), ops, onCompleteMs));
		return ops.size();
	}

	/** Enqueues {@code jobName} only if no active job with the same name exists. */
	public static int enqueueIfAbsent(String jobName, ServerLevel level, BuildBuffer buffer,
			LongConsumer onCompleteMs) {
		if (JOBS.containsKey(jobName)) {
			return 0;
		}
		return enqueue(jobName, level, buffer, onCompleteMs);
	}

	public static boolean hasJob(String jobName) {
		return JOBS.containsKey(jobName);
	}

	public static boolean cancelJob(String jobName) {
		return JOBS.remove(jobName) != null;
	}

	public static void clear() {
		JOBS.clear();
	}

	/** Advances active placement jobs within the configured per-tick block budget. */
	public static void tick(MinecraftServer server) {
		if (JOBS.isEmpty()) {
			return;
		}
		int budget = Math.max(1, ConfigManager.get().world.maxBlocksPerPlacementTick);
		boolean retryDeferred = (server.getTickCount() % DEFERRED_RETRY_INTERVAL_TICKS == 0);

		Iterator<Map.Entry<String, Job>> it = JOBS.entrySet().iterator();
		while (it.hasNext() && budget > 0) {
			Job job = it.next().getValue();
			ServerLevel level = server.getLevel(job.dimension);
			if (level == null) {
				it.remove();
				continue;
			}
			if (retryDeferred && !job.deferred.isEmpty()) {
				job.pending.addAll(job.deferred);
				job.deferred.clear();
			}
			int scanLimit = job.pending.size();
			int scanned = 0;
			while (budget > 0 && scanned < scanLimit && !job.pending.isEmpty()) {
				BlockOp op = job.pending.pollFirst();
				scanned++;
				if (!level.isLoaded(op.pos())) {
					job.deferred.add(op);
					continue;
				}
				level.setBlock(op.pos(), op.state(), Block.UPDATE_ALL);
				budget--;
			}
			if (job.pending.isEmpty() && job.deferred.isEmpty()) {
				long elapsedMs = (System.nanoTime() - job.startedNs) / 1_000_000L;
				it.remove();
				if (job.onCompleteMs != null) {
					try {
						job.onCompleteMs.accept(elapsedMs);
					} catch (RuntimeException ex) {
						MageArena.LOGGER.error("Placement completion callback failed for job {}", job.name, ex);
					}
				}
			}
		}
	}
}
