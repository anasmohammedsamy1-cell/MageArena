package com.magearena.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Broadcasts Spell Book cast and fizzle events to the caster and nearby tracking players (safe for mock players). */
public final class BookCastSync {
	private BookCastSync() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(BookCastPayload.TYPE, BookCastPayload.CODEC);
	}

	public static void sendCast(ServerPlayer caster, String spellId, int level, int cooldownTicks) {
		com.magearena.block.BookDynamicLight.pulseCast(caster);
		send(caster, new BookCastPayload(caster.getId(), spellId, level, false, Math.max(0, cooldownTicks)));
	}

	public static void sendFizzle(ServerPlayer caster, String spellId, int level) {
		send(caster, new BookCastPayload(caster.getId(), spellId, level, true, 0));
	}

	private static void send(ServerPlayer caster, BookCastPayload payload) {
		if (caster == null) {
			return;
		}
		// Skip when there is no network connection (e.g. mock ServerPlayer inside GameTests).
		if (caster.connection != null && ServerPlayNetworking.canSend(caster, BookCastPayload.TYPE)) {
			ServerPlayNetworking.send(caster, payload);
		}
		try {
			for (ServerPlayer viewer : PlayerLookup.tracking(caster)) {
				if (viewer != caster && viewer.connection != null
						&& ServerPlayNetworking.canSend(viewer, BookCastPayload.TYPE)) {
					ServerPlayNetworking.send(viewer, payload);
				}
			}
		} catch (RuntimeException ignored) {
			// Guard against mock players lacking full chunk-map tracking state in unit/GameTests.
		}
	}
}
