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
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.LongConsumer;

/**
 * Chunk-safe incremental block placement scheduler.
 * Places at most {@code world.maxBlocksPerPlacementTick} blocks per server tick, defers ops whose
 * chunks are not yet loaded (never dropping blocks and never force-loading chunks), deduplicates
 * active jobs by name, and reports total placement time in milliseconds on completion.
 */
public final class PlacementScheduler {
	private static final int RETRY_INTERVAL_TICKS = 20;

	private static final class Job {
		final String name;
		final Identifier dimensionId;
		final int totalOps;
		final long startTimeNs;
		final LongConsumer onCompleteMs;
		List<BlockOp> pending;
		int retryCooldown = 0;

		Job(String name, Identifier dimensionId, List<BlockOp> ops, LongConsumer onCompleteMs) {
			this.name = name;
			this.dimensionId = dimensionId;
			this.totalOps = ops.size();
			this.pending = ops;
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

	/** Enqueues only if no job with {@code name} is currently queued (prevents duplicate scheduling). */
	public static int enqueueIfAbsent(String name, ServerLevel level, BuildBuffer buffer, LongConsumer onCompleteMs) {
		if (hasJob(name)) {
			return 0;
		}
		return enqueue(name, level, buffer, onCompleteMs);
	}

	public static boolean hasJob(String name) {
		for (Job j : QUEUE) {
			if (j.name.equals(name)) {
				return true;
			}
		}
		return false;
	}

	/** Removes any queued job with the given name (used when immediate placement completes a teleport target). */
	public static void cancelJob(String name) {
		QUEUE.removeIf(j -> j.name.equals(name));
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
		int jobsToVisit = QUEUE.size();
		for (int i = 0; i < jobsToVisit && placed < budget && !QUEUE.isEmpty(); i++) {
			Job job = QUEUE.pollFirst();
			if (job.retryCooldown > 0) {
				job.retryCooldown--;
				QUEUE.addLast(job);
				continue;
			}
			ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, job.dimensionId));
			if (level == null) {
				continue;
			}
			List<BlockOp> deferred = new ArrayList<>();
			int placedThisJob = 0;
			int idx = 0;
			while (idx < job.pending.size() && placed < budget) {
				BlockOp op = job.pending.get(idx++);
				if (level.isLoaded(op.pos())) {
					level.setBlock(op.pos(), op.state(), Block.UPDATE_CLIENTS);
					placed++;
					placedThisJob++;
				} else {
					deferred.add(op);
				}
			}
			while (idx < job.pending.size()) {
				deferred.add(job.pending.get(idx++));
			}

			if (deferred.isEmpty()) {
				long ms = (System.nanoTime() - job.startTimeNs) / 1_000_000L;
				MageArena.LOGGER.info("Placed structure '{}' ({} ops) in {} ms", job.name, job.totalOps, ms);
				if (job.onCompleteMs != null) {
					job.onCompleteMs.accept(ms);
				}
			} else {
				job.pending = deferred;
				if (placedThisJob == 0) {
					// All remaining ops are in unloaded chunks; retry lazily without spinning every tick.
					job.retryCooldown = RETRY_INTERVAL_TICKS;
				}
				QUEUE.addLast(job);
			}
		}
	}
}
