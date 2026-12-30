package com.magearena.core;

import com.magearena.items.SoupRules;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.HashMap;
import java.util.Map;

/**
 * Persistent per-player active soup buffs (S11, spec 08).
 * Survives relog, world reload, and server restart; clears on death (no {@code copyOnDeath}).
 */
public record PlayerSoupData(Map<String, Entry> activeSoups) {
	public static final PlayerSoupData EMPTY = new PlayerSoupData(Map.of());

	public record Entry(int stacks, int remainingTicks) {
		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("stacks").forGetter(Entry::stacks),
				Codec.INT.fieldOf("remaining_ticks").forGetter(Entry::remainingTicks)
		).apply(i, Entry::new));

		public SoupRules.SoupState toState() {
			return new SoupRules.SoupState(stacks, remainingTicks);
		}
	}

	public static final Codec<PlayerSoupData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, Entry.CODEC)
					.optionalFieldOf("active_soups", Map.of())
					.forGetter(PlayerSoupData::activeSoups)
	).apply(i, PlayerSoupData::new));

	public PlayerSoupData {
		activeSoups = Map.copyOf(activeSoups);
	}

	public int stacks(String soupId) {
		Entry entry = activeSoups.get(soupId);
		return (entry != null && entry.stacks() > 0 && entry.remainingTicks() > 0) ? entry.stacks() : 0;
	}

	public int remainingTicks(String soupId) {
		Entry entry = activeSoups.get(soupId);
		return (entry != null && entry.stacks() > 0 && entry.remainingTicks() > 0) ? entry.remainingTicks() : 0;
	}

	public PlayerSoupData withSoup(String soupId, int stacks, int remainingTicks) {
		Map<String, Entry> next = new HashMap<>(activeSoups);
		if (stacks <= 0 || remainingTicks <= 0) {
			next.remove(soupId);
		} else {
			next.put(soupId, new Entry(stacks, remainingTicks));
		}
		return new PlayerSoupData(next);
	}

	public PlayerSoupData withoutSoup(String soupId) {
		if (!activeSoups.containsKey(soupId)) {
			return this;
		}
		Map<String, Entry> next = new HashMap<>(activeSoups);
		next.remove(soupId);
		return new PlayerSoupData(next);
	}
}
