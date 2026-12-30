package com.magearena.net;

import com.magearena.relic.RelicService;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * Registers server-authoritative networking for the Spell Book Relic Sockets UI (S12, spec 08).
 */
public final class RelicNetworking {
	private RelicNetworking() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(RelicSocketSyncPayload.TYPE, RelicSocketSyncPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RelicSocketActionPayload.TYPE, RelicSocketActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(RelicSocketActionPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			int action = payload.action();
			int slot = payload.slot();
			context.server().execute(() -> {
				switch (action) {
					case RelicSocketActionPayload.ACTION_SYNC -> sync(player, false);
					case RelicSocketActionPayload.ACTION_EQUIP_HELD -> RelicService.equipHeld(player, slot);
					case RelicSocketActionPayload.ACTION_UNEQUIP -> RelicService.unequip(player, slot, true);
					default -> {
					}
				}
			});
		});
	}

	public static void sync(ServerPlayer player, boolean openScreen) {
		if (player == null || !ServerPlayNetworking.canSend(player, RelicSocketSyncPayload.TYPE)) {
			return;
		}
		String s0 = RelicService.relicInSlot(player, 0);
		String s1 = RelicService.relicInSlot(player, 1);
		boolean flag3 = RelicService.isFlag3Unlocked(player);
		ServerPlayNetworking.send(player, new RelicSocketSyncPayload(s0, s1, flag3, openScreen));
	}

	public static void openScreen(ServerPlayer player) {
		sync(player, true);
	}
}
