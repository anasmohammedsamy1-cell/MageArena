package com.magearena.world.build;

import com.magearena.config.ConfigManager;
import com.magearena.world.MageArenaWorldData;
import net.minecraft.core.BlockPos;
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
import java.util.concurrent.TimeUnit;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

/**
 * Chunk-safe, tick-budgeted block placement scheduler.
 * Never force-loads chunks and never drops ops: unloaded ops are deferred and retried periodically.
 * Natural flag jobs additionally persist their remaining immutable operations in MageArenaWorldData.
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
		final PlacementJobState durable;

		Job(String name, ServerLevel level, List<BlockOp> ops, LongConsumer onCompleteMs,
				PlacementJobState durable) {
			this.name = name;
			this.level = level;
			this.queue = new ArrayDeque<>(ops);
			this.onCompleteMs = onCompleteMs;
			this.startNs = System.nanoTime();
			this.durable = durable;
		}
	}

	private record Progress(Job job, List<BlockOp> remaining) {
	}

	private record Completion(Job job, long elapsedMs) {
	}

	private static final Map<String, Job> JOBS = new LinkedHashMap<>();

	private PlacementScheduler() {
	}

	public static synchronized int activeJobCount() {
		return JOBS.size();
	}

	public static synchronized boolean hasJob(String jobName) {
		return JOBS.containsKey(jobName);
	}

	/** Clears only transient jobs. Persisted queues deliberately survive a restart. */
	public static synchronized void clear() {
		JOBS.clear();
	}

	public static boolean cancelJob(String jobName) {
		Job removed;
		synchronized (PlacementScheduler.class) {
			removed = JOBS.remove(jobName);
		}
		if (removed != null && removed.durable != null) {
			MageArenaWorldData.get(removed.level.getServer()).removePlacementJob(jobName);
		}
		return removed != null;
	}

	public static int enqueue(String jobName, ServerLevel level, BuildBuffer buffer,
			LongConsumer onCompleteMs) {
		return enqueueInternal(jobName, level, buffer.sortedOps(), onCompleteMs, null, true);
	}

	public static int enqueueIfAbsent(String jobName, ServerLevel level, BuildBuffer buffer,
			LongConsumer onCompleteMs) {
		if (hasJob(jobName)) {
			return 0;
		}
		return enqueueInternal(jobName, level, buffer.sortedOps(), onCompleteMs, null, false);
	}

	/** Starts a durable natural-flag placement without changing the existing debug scheduler API. */
	public static int enqueueNatural(String jobName, ServerLevel level, BlockPos origin, int flagIndex,
			BuildBuffer buffer, LongConsumer onCompleteMs) {
		List<BlockOp> ops = buffer.sortedOps();
		PlacementJobState durable = new PlacementJobState(jobName,
				level.dimension().identifier().toString(), flagIndex, origin, ops);
		return enqueueInternal(jobName, level, ops, onCompleteMs, durable, false);
	}

	/** Resumes exactly the saved remaining operations; it does not replan or reload the dungeon. */
	public static int resumeNatural(String jobName, ServerLevel level, PlacementJobState saved,
			LongConsumer onCompleteMs) {
		if (!saved.jobName().equals(jobName)) {
			throw new IllegalArgumentException("Saved job name does not match resume job");
		}
		if (saved.remainingOps().isEmpty()) {
			if (onCompleteMs != null) {
				onCompleteMs.accept(0L);
			}
			MageArenaWorldData.get(level.getServer()).removePlacementJob(jobName);
			return 0;
		}
		List<BlockOp> ordered = BuildBuffer.sortedOps(saved.remainingOps());
		return enqueueInternal(jobName, level, ordered, onCompleteMs, saved.withRemainingOps(ordered), false);
	}

	private static int enqueueInternal(String jobName, ServerLevel level, List<BlockOp> ops,
			LongConsumer onCompleteMs, PlacementJobState durable, boolean replace) {
		if (ops.isEmpty()) {
			if (onCompleteMs != null) {
				onCompleteMs.accept(0L);
			}
			return 0;
		}
		synchronized (PlacementScheduler.class) {
			if (!replace && JOBS.containsKey(jobName)) {
				return 0;
			}
			if (durable != null) {
				MageArenaWorldData.get(level.getServer()).putPlacementJob(durable);
			}
			JOBS.put(jobName, new Job(jobName, level, ops, onCompleteMs, durable));
		}
		return ops.size();
	}

	/**
	 * Runs on the server thread only. Both the operation counter and elapsed-time budget are checked
	 * between operations. A single vanilla block write is never split or moved to a worker thread.
	 */
	public static void tick(MinecraftServer server) {
		tick(server, System::nanoTime);
	}

	/** Clock-injectable form used by deterministic real-level budgeting regressions. */
	public static void tick(MinecraftServer server, LongSupplier nanoClock) {
		if (!server.isSameThread()) {
			return;
		}
		long tickStartNs = nanoClock.getAsLong();
		var worldConfig = ConfigManager.get().world;
		long timeBudgetNanos = TimeUnit.MILLISECONDS.toNanos(Math.max(1, worldConfig.placementTimeBudgetMillis));
		int operationsLeft = Math.max(1, worldConfig.maxBlocksPerPlacementTick);
		boolean retryDeferred = (server.getTickCount() % UNLOADED_RETRY_INTERVAL_TICKS) == 0;
		List<Progress> progress = new ArrayList<>();
		List<Completion> completions = new ArrayList<>();
		int inspectedTotal = 0;

		synchronized (PlacementScheduler.class) {
			if (JOBS.isEmpty()) {
				return;
			}
			Iterator<Map.Entry<String, Job>> it = JOBS.entrySet().iterator();
			while (it.hasNext() && operationsLeft > 0) {
				if (inspectedTotal > 0 && nanoClock.getAsLong() - tickStartNs >= timeBudgetNanos) {
					break;
				}
				Job job = it.next().getValue();
				if (job.level.getServer() != server) {
					continue;
				}
				if (retryDeferred && !job.deferred.isEmpty()) {
					List<BlockOp> combined = new ArrayList<>(job.queue);
					combined.addAll(job.deferred);
					job.queue.clear();
					job.queue.addAll(BuildBuffer.sortedOps(combined));
					job.deferred.clear();
				}
				int inspected = 0;
				int maxInspect = Math.min(job.queue.size(), Math.max(1, operationsLeft));
				while (!job.queue.isEmpty() && inspected < maxInspect && operationsLeft > 0) {
					if (inspectedTotal > 0 && nanoClock.getAsLong() - tickStartNs >= timeBudgetNanos) {
						break;
					}
					BlockOp op = job.queue.pollFirst();
					inspected++;
					inspectedTotal++;
					if (!job.level.isLoaded(op.pos())) {
						job.deferred.add(op);
						continue;
					}
					job.level.setBlock(op.pos(), op.state(), Block.UPDATE_CLIENTS);
					operationsLeft--;
				}
				int totalRemaining = job.queue.size() + job.deferred.size();
				if (totalRemaining == 0) {
					it.remove();
					completions.add(new Completion(job, (System.nanoTime() - job.startNs) / 1_000_000L));
				} else if (job.durable != null && (totalRemaining <= 4096 || (server.getTickCount() % 20) == 0)) {
					List<BlockOp> remaining = new ArrayList<>(totalRemaining);
					remaining.addAll(job.queue);
					if (!job.deferred.isEmpty()) {
						remaining.addAll(job.deferred);
						remaining = BuildBuffer.sortedOps(remaining);
					}
					progress.add(new Progress(job, List.copyOf(remaining)));
				}
			}
		}

		// Persist progress outside the scheduler lock. A crash before this update simply replays the
		// last idempotent operations; a crash after it resumes with the exact remaining snapshot.
		for (Progress p : progress) {
			if (p.job.durable != null) {
				MageArenaWorldData.get(p.job.level.getServer())
						.updatePlacementJob(p.job.name, p.remaining);
			}
		}
		// Completion callbacks run outside the lock to prevent deadlocks or re-entrant CME.
		for (Completion c : completions) {
			try {
				if (c.job.onCompleteMs != null) {
					c.job.onCompleteMs.accept(c.elapsedMs);
				}
				if (c.job.durable != null) {
					MageArenaWorldData.get(c.job.level.getServer()).removePlacementJob(c.job.name);
				}
			} catch (RuntimeException ex) {
				// Leaving the durable snapshot in place makes the next server start recover safely.
				com.magearena.MageArena.LOGGER.error("Placement completion failed for {}", c.job.name, ex);
			}
		}
	}
}
