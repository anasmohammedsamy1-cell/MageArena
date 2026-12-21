package com.magearena.fx;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Sliding-window client particle budget and distance LOD calculator (S03c / spec 01 performance rule).
 * Pure Java so it is unit-tested without Minecraft.
 */
public final class FxBudgetTracker {
	public static final long WINDOW_NANOS = 1_000_000_000L; // 1 second rolling window
	public static final double LOD_FULL_DIST = 24.0;
	public static final double LOD_HALF_DIST = 48.0;
	public static final double LOD_QUARTER_DIST = 64.0;

	private record Entry(long nanos, int count) {
	}

	private final Deque<Entry> window = new ArrayDeque<>();
	private int activeCount;
	private int lastBudget = 300;
	private double lastLod = 1.0;

	/** Returns the distance LOD multiplier for an FX event at {@code distanceBlocks} from the camera. */
	public static double lodMultiplier(double distanceBlocks) {
		double d = Math.max(0.0, distanceBlocks);
		if (d <= LOD_FULL_DIST) {
			return 1.0;
		}
		if (d <= LOD_HALF_DIST) {
			return 0.5;
		}
		if (d <= LOD_QUARTER_DIST) {
			return 0.25;
		}
		return 0.0;
	}

	/**
	 * Reserves up to {@code requested} particles after applying distance LOD and the current budget ceiling.
	 * Returns the actual number allowed to spawn.
	 */
	public synchronized int reserve(int requested, int budget, double distanceBlocks, long nowNanos) {
		prune(nowNanos);
		int safeBudget = Math.max(0, budget);
		lastBudget = safeBudget;
		double lod = lodMultiplier(distanceBlocks);
		lastLod = lod;
		if (requested <= 0 || lod <= 0.0 || activeCount >= safeBudget) {
			return 0;
		}
		int scaled = Math.max(1, (int) Math.round(requested * lod));
		int remaining = safeBudget - activeCount;
		int granted = Math.min(scaled, remaining);
		if (granted > 0) {
			window.addLast(new Entry(nowNanos, granted));
			activeCount += granted;
		}
		return granted;
	}

	public synchronized int activeCount(long nowNanos) {
		prune(nowNanos);
		return activeCount;
	}

	public synchronized int lastBudget() {
		return lastBudget;
	}

	public synchronized double lastLod() {
		return lastLod;
	}

	public synchronized void reset() {
		window.clear();
		activeCount = 0;
		lastLod = 1.0;
	}

	private void prune(long nowNanos) {
		long cutoff = nowNanos - WINDOW_NANOS;
		while (!window.isEmpty() && window.peekFirst().nanos() < cutoff) {
			activeCount -= window.removeFirst().count();
		}
		if (activeCount < 0) {
			activeCount = 0;
		}
	}
}
