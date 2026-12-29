package com.magearena.world.build;

import com.magearena.config.ConfigManager;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;

/**
 * Chunk-safe, tick-budgeted block placement scheduler.
 *
 * <p>Operations in unloaded chunks are deferred (never force-loaded, never dropped) and retried every 20 ticks.
 */
public final class PlacementScheduler {
	private static final int RETRY_INTERVAL_TICKS = 20;

	private static final class Job {
		final String name;
		final ResourceKey<Level> dimension;
		final Deque<BlockOp> pending;
		final Deque<BlockOp> deferred = new ArrayDeque<>();
		final LongConsumer onCompleteMs;
		final long startNs = System.nanoTime();
		int retryCooldown;

		Job(String name, ResourceKey<Level> dimension, List<BlockOp> ops, LongConsumer onCompleteMs) {
			this.name = name;
			this.dimension = dimension;
			this.pending = new ArrayDeque<>(ops);
			this.onCompleteMs = onCompleteMs;
		}
	}

	private static final Map<String, Job> JOBS = new LinkedHashMap<>();

	private PlacementScheduler() {
	}

	/** Enqueues (replacing any existing job with the same name) and returns the number of ops scheduled. */
	public static int enqueue(String jobName, ServerLevel level, BuildBuffer buffer, LongConsumer onCompleteMs) {
		if (buffer == null || buffer.isEmpty()) {
			if (onCompleteMs != null) {
				onCompleteMs.accept(0L);
			}
			return 0;
		}
		List<BlockOp> ops = buffer.sortedOps();
		JOBS.put(jobName, new Job(jobName, level.dimension(), ops, onCompleteMs));
		return ops.size();
	}

	/** Enqueues only if no active job already exists under {@code jobName}. */
	public static int enqueueIfAbsent(String jobName, ServerLevel level, BuildBuffer buffer, LongConsumer onCompleteMs) {
		Job existing = JOBS.get(jobName);
		if (existing != null) {
			return existing.pending.size() + existing.deferred.size();
		}
		return enqueue(jobName, level, buffer, onCompleteMs);
	}

	public static void cancelJob(String jobName) {
		JOBS.remove(jobName);
	}

	public static void clear() {
		JOBS.clear();
	}

	/** Places up to {@code world.maxBlocksPerPlacementTick} ops across active jobs. Call once per server tick. */
	public static void tick(MinecraftServer server) {
		if (JOBS.isEmpty()) {
			return;
		}
		int budget = Math.max(16, ConfigManager.get().world.maxBlocksPerPlacementTick);
		Iterator<Map.Entry<String, Job>> it = JOBS.entrySet().iterator();
		while (it.hasNext() && budget > 0) {
			Job job = it.next().getValue();
			ServerLevel level = server.getLevel(job.dimension);
			if (level == null) {
				it.remove();
				continue;
			}
			if (job.pending.isEmpty()) {
				if (job.deferred.isEmpty()) {
					it.remove();
					notifyComplete(job);
					continue;
				}
				if (job.retryCooldown > 0) {
					job.retryCooldown--;
					continue;
				}
				while (!job.deferred.isEmpty()) {
					job.pending.addLast(job.deferred.pollFirst());
				}
			}

			boolean deferredAny = false;
			int attempts = Math.min(budget, job.pending.size());
			for (int i = 0; i < attempts; i++) {
				BlockOp op = job.pending.pollFirst();
				if (op == null) {
					break;
				}
				if (!level.isLoaded(op.pos())) {
					job.deferred.addLast(op);
					deferredAny = true;
					continue;
				}
				level.setBlock(op.pos(), op.state(), Block.UPDATE_CLIENTS);
				budget--;
				if (budget <= 0) {
					break;
				}
			}
			if (deferredAny && job.pending.isEmpty()) {
				job.retryCooldown = RETRY_INTERVAL_TICKS;
			}
			if (job.pending.isEmpty() && job.deferred.isEmpty()) {
				it.remove();
				notifyComplete(job);
			}
		}
	}

	private static void notifyComplete(Job job) {
		if (job.onCompleteMs != null) {
			long elapsedMs = (System.nanoTime() - job.startNs) / 1_000_000L;
			job.onCompleteMs.accept(elapsedMs);
		}
	}
}
