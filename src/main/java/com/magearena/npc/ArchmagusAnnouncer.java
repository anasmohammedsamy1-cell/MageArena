package com.magearena.npc;

import com.magearena.world.flag.FlagDefinition;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Server-wide, exactly-once Goblin Archmagus flag-capture announcements. */
public final class ArchmagusAnnouncer {
	/* A server can be replaced without retaining old worlds; flag indices are unique capture keys. */
	private static final Map<MinecraftServer, Set<Integer>> ANNOUNCED =
			Collections.synchronizedMap(new WeakHashMap<>());

	private ArchmagusAnnouncer() {
	}

	public static void announceFlagCaptured(MinecraftServer server, ServerPlayer captor, int flagIndex) {
		if (server == null || !markCaptured(server, flagIndex)) {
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

	private static boolean markCaptured(MinecraftServer server, int flagIndex) {
		synchronized (ANNOUNCED) {
			Set<Integer> flags = ANNOUNCED.computeIfAbsent(server, ignored -> new HashSet<>());
			return flags.add(flagIndex);
		}
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
