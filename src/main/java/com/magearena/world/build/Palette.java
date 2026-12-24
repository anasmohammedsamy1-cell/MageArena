package com.magearena.world.build;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Weighted seeded palette picker for procedural structure building.
 * Generic so pure unit tests can use {@code Palette<String>} while world builders use {@code Palette<BlockState>}.
 */
public final class Palette<T> {
	private record Entry<T>(T value, int weight) {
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
		return Palette.<T>builder().add(value, 1).build();
	}

	/** Deterministically picks an entry using the provided RNG. */
	public T pick(Random rng) {
		if (entries.size() == 1) {
			return entries.get(0).value();
		}
		int roll = rng.nextInt(totalWeight);
		int acc = 0;
		for (Entry<T> e : entries) {
			acc += e.weight();
			if (roll < acc) {
				return e.value();
			}
		}
		return entries.get(entries.size() - 1).value();
	}

	/** Deterministically picks an entry based on position hash and seed (order-independent across chunks). */
	public T pickAt(long seed, int x, int y, int z) {
		if (entries.size() == 1) {
			return entries.get(0).value();
		}
		long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xBF58476D1CE4E5B9L) ^ (z * 0x94D049BB133111EBL);
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h = h ^ (h >>> 31);
		int roll = (int) (Math.floorMod(h, totalWeight));
		int acc = 0;
		for (Entry<T> e : entries) {
			acc += e.weight();
			if (roll < acc) {
				return e.value();
			}
		}
		return entries.get(entries.size() - 1).value();
	}

	public int size() {
		return entries.size();
	}

	public static final class Builder<T> {
		private final List<Entry<T>> entries = new ArrayList<>();
		private int totalWeight = 0;

		public Builder<T> add(T value, int weight) {
			if (weight <= 0) {
				throw new IllegalArgumentException("Weight must be > 0, got " + weight);
			}
			entries.add(new Entry<>(value, weight));
			totalWeight += weight;
			return this;
		}

		public Palette<T> build() {
			if (entries.isEmpty()) {
				throw new IllegalStateException("Palette must contain at least one entry");
			}
			return new Palette<>(List.copyOf(entries), totalWeight);
		}
	}
}
