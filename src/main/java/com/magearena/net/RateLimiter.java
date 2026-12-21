package com.magearena.net;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-key minimum interval between accepted events (server: voice packets per player, spec 03). The interval is
 * passed per call so a config reload takes effect at once. Pure logic; the caller supplies the clock.
 */
public final class RateLimiter<K> {
	private final Map<K, Long> lastAccepted = new HashMap<>();

	/** True and records {@code nowMillis} when the key may act; false when it acted less than {@code minIntervalMillis} ago. */
	public synchronized boolean tryAcquire(K key, long nowMillis, long minIntervalMillis) {
		Long last = lastAccepted.get(key);
		if (last != null && nowMillis - last < minIntervalMillis) {
			return false;
		}
		lastAccepted.put(key, nowMillis);
		return true;
	}

	public synchronized void forget(K key) {
		lastAccepted.remove(key);
	}
}
