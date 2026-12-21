package com.magearena.core;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure time-based throttle keyed by an arbitrary string (for example "playerUuid:messageKey").
 * Used so a player gets at most one message per key per interval (spec 03: 1 message/second per spell).
 */
public final class MessageThrottle {
	private final Map<String, Long> lastSentMillis = new ConcurrentHashMap<>();

	/**
	 * @return true and records the send if the key is free; false if it was sent less than
	 *         {@code intervalMillis} ago.
	 */
	public boolean tryAcquire(String key, long nowMillis, long intervalMillis) {
		boolean[] allowed = {false};
		lastSentMillis.compute(key, (k, last) -> {
			if (last == null || nowMillis - last >= intervalMillis) {
				allowed[0] = true;
				return nowMillis;
			}
			return last;
		});
		return allowed[0];
	}

	/** Removes every key starting with the prefix (use on player disconnect). */
	public void forgetPrefix(String prefix) {
		lastSentMillis.keySet().removeIf(k -> k.startsWith(prefix));
	}

	public int size() {
		return lastSentMillis.size();
	}
}
