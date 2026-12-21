package com.magearena.core;

import com.magearena.config.ConfigManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;

/**
 * Sends translation-key chat messages to players, throttled per player and key.
 * Every player-facing string must be a translation key (spec 01, AGENTS rule 5).
 */
public final class LocalizedMessages {
	private static final MessageThrottle THROTTLE = new MessageThrottle();

	private LocalizedMessages() {
	}

	/** Sends the message unless the same key was sent to this player within the throttle window. */
	public static boolean sendThrottled(ServerPlayer player, String key, Object... args) {
		String throttleKey = player.getUUID() + ":" + key;
		if (!THROTTLE.tryAcquire(throttleKey, Util.getMillis(), ConfigManager.get().chat.throttleMillis)) {
			return false;
		}
		player.sendSystemMessage(Component.translatable(key, args));
		return true;
	}

	/**
	 * Like {@link #sendThrottled(ServerPlayer, String, Object...)} but throttles on {@code throttleId} instead of the key.
	 * Spell feedback uses this to allow 1 message per second per spell (spec 03.1).
	 */
	public static boolean sendThrottled(ServerPlayer player, String throttleId, String key, Object... args) {
		String throttleKey = player.getUUID() + ":" + throttleId;
		if (!THROTTLE.tryAcquire(throttleKey, Util.getMillis(), ConfigManager.get().chat.throttleMillis)) {
			return false;
		}
		player.sendSystemMessage(Component.translatable(key, args));
		return true;
	}

	/** Sends the message without throttling (use for one-off results such as command output). */
	public static void send(ServerPlayer player, String key, Object... args) {
		player.sendSystemMessage(Component.translatable(key, args));
	}

	/** Call on player disconnect so throttle state does not grow forever. */
	public static void forget(ServerPlayer player) {
		THROTTLE.forgetPrefix(player.getUUID() + ":");
	}
}
