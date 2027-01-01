package com.magearena.world.build;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable weighted block/value palette with deterministic coordinate-based selection.
 * Pure Java (no Minecraft imports) so unit tests run directly on the JVM.
 */
public final class Palette<T> {
	public record Entry<T>(T value, int weight) {
		public Entry {
			Objects.requireNonNull(value, "Palette entry value must not be null");
			if (weight <= 0) {
				throw new IllegalArgumentException("Palette entry weight must be positive, got " + weight);
			}
		}
	}

	private final List<Entry<T>> entries;
	private final int totalWeight;

	private Palette(List<Entry<T>> entries, int totalWeight) {
		this.entries = Collections.unmodifiableList(entries);
		this.totalWeight = totalWeight;
	}

	public static <T> Builder<T> builder() {
		return new Builder<>();
	}

	public static <T> Palette<T> single(T value) {
		Objects.requireNonNull(value, "Palette value must not be null");
		return new Palette<>(List.of(new Entry<>(value, 1)), 1);
	}

	public List<Entry<T>> entries() {
		return entries;
	}

	public int totalWeight() {
		return totalWeight;
	}

	public int size() {
		return entries.size();
	}

	/** Deterministically selects an entry for {@code (seed, x, y, z)} using weighted hashing. */
	public T pickAt(long seed, int x, int y, int z) {
		if (entries.size() == 1) {
			return entries.get(0).value();
		}
		long h = GeometryMath.hash3(seed, x, y, z);
		int roll = (int) Long.remainderUnsigned(h, totalWeight);
		int acc = 0;
		for (Entry<T> entry : entries) {
			acc += entry.weight();
			if (roll < acc) {
				return entry.value();
			}
		}
		return entries.get(entries.size() - 1).value();
	}

	public static final class Builder<T> {
		private final List<Entry<T>> entries = new ArrayList<>();
		private int totalWeight = 0;

		public Builder<T> add(T value, int weight) {
			entries.add(new Entry<>(value, weight));
			totalWeight = Math.addExact(totalWeight, weight);
			return this;
		}

		public Palette<T> build() {
			if (entries.isEmpty()) {
				throw new IllegalStateException("Palette must contain at least one entry");
			}
			return new Palette<>(new ArrayList<>(entries), totalWeight);
		}
	}
}
