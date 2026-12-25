package com.magearena.client.polymorph;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side mirror of active Polymorph sheep transformations synced from the server (S07).
 * Cleared on disconnect so stale transformations never linger between sessions.
 */
public final class ClientPolymorphState {
	private static final Set<Integer> POLYMORPHED = ConcurrentHashMap.newKeySet();

	private ClientPolymorphState() {
	}

	public static void set(int entityId, boolean active) {
		if (active) {
			POLYMORPHED.add(entityId);
		} else {
			POLYMORPHED.remove(entityId);
		}
	}

	public static boolean isPolymorphed(int entityId) {
		return POLYMORPHED.contains(entityId);
	}

	public static int count() {
		return POLYMORPHED.size();
	}

	public static void clear() {
		POLYMORPHED.clear();
	}
}
