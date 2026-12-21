package com.magearena.net;

import com.magearena.core.PlayerMana;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Sends mana to the client HUD. Safe to call for any player. */
public final class ManaSync {
	private ManaSync() {
	}

	public static void register() {
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(ManaSyncPayload.TYPE, ManaSyncPayload.CODEC);
	}

	public static void send(ServerPlayer player) {
		ServerPlayNetworking.send(player, new ManaSyncPayload(PlayerMana.mana(player), PlayerMana.maxMana(player)));
	}
}
