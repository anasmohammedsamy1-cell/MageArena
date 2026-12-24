package com.magearena.world.build;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Weighted, deterministic spatial palette for procedural structure generation. */
public final class Palette<T> {
	private record Entry<T>(T value, int cumulativeWeight) {
	}

	private final List<Entry<T>> entries;
	private final int totalWeight;

	private Palette(List<Entry<T>> entries, int totalWeight) {
		this.entries = entries;
		this.totalWeight = totalWeight;
	}

	public static <T> Builder<T> builder() {
		return new Builder<>();
	}

	public static <T> Palette<T> single(T value) {
		Objects.requireNonNull(value, "value");
		return new Palette<>(List.of(new Entry<>(value, 1)), 1);
	}

	public int size() {
		return entries.size();
	}

	public int totalWeight() {
		return totalWeight;
	}

	/** Deterministically selects an entry for a given world coordinate and seed. */
	public T pickAt(long seed, int x, int y, int z) {
		if (entries.size() == 1) {
			return entries.get(0).value();
		}
		long h = seed;
		h ^= x * 0x9E37_79B9_7F4A_7C15L;
		h = Long.rotateLeft(h, 27) * 0xBF58_476D_1CE4_E5B9L;
		h ^= y * 0x94D0_49BB_1331_11EBL;
		h = Long.rotateLeft(h, 31) * 0x9E37_79B9_7F4A_7C15L;
		h ^= z * 0xD6E8_FEB8_6659_FD93L;
		h ^= (h >>> 30);
		h *= 0xBF58_476D_1CE4_E5B9L;
		h ^= (h >>> 27);
		int roll = (int) Math.floorMod(h, totalWeight);
		for (Entry<T> entry : entries) {
			if (roll < entry.cumulativeWeight()) {
				return entry.value();
			}
		}
		return entries.get(entries.size() - 1).value();
	}

	public static final class Builder<T> {
		private final List<Entry<T>> entries = new ArrayList<>();
		private int totalWeight = 0;

		public Builder<T> add(T value, int weight) {
			Objects.requireNonNull(value, "value");
			if (weight <= 0) {
				throw new IllegalArgumentException("Palette weight must be > 0, got " + weight);
			}
			totalWeight += weight;
			entries.add(new Entry<>(value, totalWeight));
			return this;
		}

		public Palette<T> build() {
			if (entries.isEmpty()) {
				throw new IllegalStateException("Palette cannot be empty");
			}
			return new Palette<>(List.copyOf(entries), totalWeight);
		}
	}
}
