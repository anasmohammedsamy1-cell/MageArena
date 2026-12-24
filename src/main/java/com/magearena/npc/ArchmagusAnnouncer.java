package com.magearena.npc;

import com.magearena.world.flag.FlagDefinition;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Goblin Archmagus announcement hook (spec 09).
 * Placeholder in S05: broadcasts a server-wide chat message plus a distinct beacon sound
 * when a dungeon flag is raised. Full NPC entity/dialogue arrives in S14/S15.
 */
public final class ArchmagusAnnouncer {
	private ArchmagusAnnouncer() {
	}

	public static void announceFlagCaptured(MinecraftServer server, ServerPlayer captor, int flagIndex) {
		if (server == null) {
			return;
		}
		Component playerName = captor != null ? captor.getDisplayName() : Component.translatable("mage_arena.archmagus.unknown_mage");
		Component flagName = Component.translatable(FlagDefinition.byIndex(flagIndex).nameKey());
		Component msg = Component.translatable("mage_arena.archmagus.captured", playerName, flagName);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			p.sendSystemMessage(msg);
			p.level().playSound(null, p.blockPosition(), unwrap(SoundEvents.BEACON_ACTIVATE), SoundSource.PLAYERS, 0.9F, 1.0F);
		}
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
