package com.magearena.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Thaw hook invoked whenever a heat spell (starting with S04 Fire Ball) impacts near entities or blocks.
 * Freeze (S06) registers a listener here to melt ice shells and shorten or end frozen status.
 */
public final class ThawHook {
	@FunctionalInterface
	public interface Listener {
		void onThaw(ServerLevel level, Entity source, BlockPos center, double radius);
	}

	private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

	private ThawHook() {
	}

	public static void register(Listener listener) {
		if (listener != null) {
			LISTENERS.add(listener);
		}
	}

	public static void unregister(Listener listener) {
		if (listener != null) {
			LISTENERS.remove(listener);
		}
	}

	public static int trigger(ServerLevel level, Entity source, BlockPos center, double radius) {
		int invoked = 0;
		for (Listener listener : LISTENERS) {
			listener.onThaw(level, source, center, radius);
			invoked++;
		}
		return invoked;
	}
}
