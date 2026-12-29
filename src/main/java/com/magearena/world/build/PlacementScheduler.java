package com.magearena.world.build;

import com.magearena.config.ConfigManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;

/**
 * Chunk-safe, tick-budgeted block placement scheduler.
 * Never force-loads chunks and never drops ops: unloaded ops are deferred and retried periodically.
 */
public final class PlacementScheduler {
	private static final int UNLOADED_RETRY_INTERVAL_TICKS = 20;

	private static final class Job {
		final String name;
		final ServerLevel level;
		final Deque<BlockOp> queue;
		final List<BlockOp> deferred = new ArrayList<>();
		final LongConsumer onCompleteMs;
		final long startNs;

		Job(String name, ServerLevel level, List<BlockOp> ops, LongConsumer onCompleteMs) {
			this.name = name;
			this.level = level;
			this.queue = new ArrayDeque<>(ops);
			this.onCompleteMs = onCompleteMs;
			this.startNs = System.nanoTime();
		}
	}

	private static final Map<String, Job> JOBS = new LinkedHashMap<>();

	private PlacementScheduler() {
	}

	public static synchronized void clear() {
		JOBS.clear();
	}

	public static synchronized boolean cancelJob(String jobName) {
		return JOBS.remove(jobName) != null;
	}

	public static synchronized int activeJobCount() {
		return JOBS.size();
	}

	public static synchronized int enqueue(String jobName, ServerLevel level, BuildBuffer buffer,
			LongConsumer onCompleteMs) {
		List<BlockOp> ops = buffer.sortedOps();
		if (ops.isEmpty()) {
			if (onCompleteMs != null) {
				onCompleteMs.accept(0L);
			}
			return 0;
		}
		JOBS.put(jobName, new Job(jobName, level, ops, onCompleteMs));
		return ops.size();
	}

	public static synchronized int enqueueIfAbsent(String jobName, ServerLevel level, BuildBuffer buffer,
			LongConsumer onCompleteMs) {
		if (JOBS.containsKey(jobName)) {
			return 0;
		}
		return enqueue(jobName, level, buffer, onCompleteMs);
	}

	public static void tick(MinecraftServer server) {
		int budget = Math.max(16, ConfigManager.get().world.maxBlocksPerPlacementTick);
		boolean retryDeferred = (server.getTickCount() % UNLOADED_RETRY_INTERVAL_TICKS) == 0;
		List<CompletedCallback> callbacks = new ArrayList<>();

		synchronized (PlacementScheduler.class) {
			if (JOBS.isEmpty()) {
				return;
			}
			Iterator<Map.Entry<String, Job>> it = JOBS.entrySet().iterator();
			while (it.hasNext() && budget > 0) {
				Job job = it.next().getValue();
				if (job.level.getServer() != server) {
					continue;
				}
				if (retryDeferred && !job.deferred.isEmpty()) {
					job.queue.addAll(job.deferred);
					job.deferred.clear();
				}
				int inspected = 0;
				int maxInspect = job.queue.size();
				while (budget > 0 && !job.queue.isEmpty() && inspected < maxInspect) {
					BlockOp op = job.queue.pollFirst();
					inspected++;
					if (!job.level.isLoaded(op.pos())) {
						job.deferred.add(op);
						continue;
					}
					job.level.setBlock(op.pos(), op.state(), Block.UPDATE_CLIENTS);
					budget--;
				}
				if (job.queue.isEmpty() && job.deferred.isEmpty()) {
					long elapsedMs = (System.nanoTime() - job.startNs) / 1_000_000L;
					it.remove();
					if (job.onCompleteMs != null) {
						callbacks.add(new CompletedCallback(job.onCompleteMs, elapsedMs));
					}
				}
			}
		}

		// Invoke completion callbacks outside the lock to prevent deadlocks or re-entrant CME.
		for (CompletedCallback cb : callbacks) {
			cb.consumer.accept(cb.elapsedMs);
		}
	}

	private record CompletedCallback(LongConsumer consumer, long elapsedMs) {
	}
}
