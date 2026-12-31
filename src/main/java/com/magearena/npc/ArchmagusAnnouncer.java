package com.magearena.npc;

import com.magearena.world.flag.FlagDefinition;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;


/**
 * Server-wide Goblin Archmagus flag-capture announcements. The dungeon transition calls this
 * once; flag indices are not deduplicated here because flag progress is per-player.
 */
public final class ArchmagusAnnouncer {
	private ArchmagusAnnouncer() {
	}

	public static void announceFlagCaptured(MinecraftServer server, ServerPlayer captor, int flagIndex) {
		if (server == null || flagIndex < 1 || flagIndex > FlagDefinition.ALL.size()) {
			return;
		}
		Component playerName = captor != null ? captor.getDisplayName() : Component.translatable("mage_arena.archmagus.unknown_mage");
		Component flagName = Component.translatable(FlagDefinition.byIndex(flagIndex).nameKey());
		Component msg = Component.translatable("mage_arena.archmagus.captured", playerName, flagName);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			p.sendSystemMessage(msg);
			p.connection.send(new ClientboundSoundEntityPacket(
					Holder.direct(unwrap(SoundEvents.BEACON_ACTIVATE)), SoundSource.PLAYERS, p,
					0.9F, 1.0F, p.getRandom().nextLong()));
		}
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
