package com.magearena.spell;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Runtime-only per-player, per-spell cooldowns (spec 02 2.2). Timers are game ticks and are not saved.
 * Cooldowns reset on restart, which is acceptable for a short timer.
 */
public final class CooldownTracker {
	private final Map<UUID, Map<String, Long>> readyAtTick = new HashMap<>();

	/** Ticks left before the spell is ready; 0 when ready. */
	public synchronized long remainingTicks(UUID player, String spellId, long nowTick) {
		Map<String, Long> spells = readyAtTick.get(player);
		if (spells == null) {
			return 0;
		}
		Long readyAt = spells.get(spellId);
		return readyAt == null ? 0 : Math.max(0, readyAt - nowTick);
	}

	public synchronized void start(UUID player, String spellId, long nowTick, long durationTicks) {
		readyAtTick.computeIfAbsent(player, k -> new HashMap<>()).put(spellId, nowTick + Math.max(0, durationTicks));
	}

	public synchronized void forget(UUID player) {
		readyAtTick.remove(player);
	}
}
