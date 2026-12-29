package com.magearena.world.build;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Deterministic weighted palette for procedural structure generation.
 *
 * <p>Pure logic (zero Minecraft imports) so it can be unit-tested directly with JUnit.
 */
public final class Palette<T> {
	private record Entry<T>(T value, int weight) {
	}

	private final List<Entry<T>> entries;
	private final int totalWeight;

	private Palette(List<Entry<T>> entries, int totalWeight) {
		this.entries = List.copyOf(entries);
		this.totalWeight = totalWeight;
	}

	public static <T> Builder<T> builder() {
		return new Builder<>();
	}

	public static <T> Palette<T> single(T value) {
		return Palette.<T>builder().add(value, 1).build();
	}

	public boolean isEmpty() {
		return entries.isEmpty();
	}

	public int size() {
		return entries.size();
	}

	/** Deterministically selects a palette value from integer world coordinates and seed. */
	public T pickAt(long seed, int x, int y, int z) {
		if (entries.size() == 1) {
			return entries.get(0).value();
		}
		long h = seed;
		h ^= x * 0x9E37_79B9_7F4A_7C15L;
		h = Long.rotateLeft(h, 27) * 0xBF58_476D_1CE4_E5B9L;
		h ^= y * 0x94D0_49BB_1331_11EBL;
		h = Long.rotateLeft(h, 31) * 0xBF58_476D_1CE4_E5B9L;
		h ^= z * 0xD6E8_FEB8_6659_FD93L;
		h ^= (h >>> 30);
		h *= 0xBF58_476D_1CE4_E5B9L;
		h ^= (h >>> 27);
		h *= 0x94D0_49BB_1331_11EBL;
		h ^= (h >>> 31);
		int roll = (int) (Math.floorMod(h, totalWeight));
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
		private int totalWeight;

		public Builder<T> add(T value, int weight) {
			Objects.requireNonNull(value, "palette value must not be null");
			if (weight <= 0) {
				throw new IllegalArgumentException("palette weight must be > 0, got " + weight);
			}
			entries.add(new Entry<>(value, weight));
			totalWeight += weight;
			return this;
		}

		public Palette<T> build() {
			if (entries.isEmpty()) {
				throw new IllegalStateException("palette must contain at least one entry");
			}
			return new Palette<>(entries, totalWeight);
		}
	}
}
