package com.magearena.net;

import com.magearena.MageArena;
import com.magearena.block.TalkingMirrorBlock;
import com.magearena.config.ConfigManager;
import com.magearena.spell.CastResult;
import com.magearena.spell.CastService;
import com.magearena.spell.CastSource;
import com.magearena.spell.SpellRegistry;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;
import java.util.UUID;

/**
 * Voice packets (spec 03, S02). The client sends a spell id heard by the microphone. The server rate-limits it and
 * then calls {@link CastService#tryCast} with source {@link CastSource#VOICE}, the same path as every other cast.
 */
public final class VoiceNetworking {
	private static final RateLimiter<UUID> LIMITER = new RateLimiter<>();

	private VoiceNetworking() {
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(VoiceCastPayload.TYPE, VoiceCastPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenVoiceOptionsPayload.TYPE, OpenVoiceOptionsPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(VoiceCastPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			String spellId = payload.spellId();
			context.server().execute(() -> handle(player, spellId, System.currentTimeMillis()));
		});
	}

	/** Forget the rate-limit state of a player (on disconnect). */
	public static void forget(ServerPlayer player) {
		LIMITER.forget(player.getUUID());
	}

	/**
	 * Server-thread entry point, also used by GameTests. Returns empty when the packet is dropped (unknown spell id,
	 * or too soon after the previous voice packet). Otherwise returns the cast result.
	 */
	public static Optional<CastResult> handle(ServerPlayer player, String spellId, long nowMillis) {
		if ("mirror_mirror".equals(spellId)) {
			if (!(player.level() instanceof net.minecraft.server.level.ServerLevel level)) {
				return Optional.empty();
			}
			var mirror = TalkingMirrorBlock.findNearbyMirror(player, level);
			if (mirror.isEmpty() || !LIMITER.tryAcquire(player.getUUID(), nowMillis,
					ConfigManager.get().voice.serverMinIntervalMillis)) {
				return Optional.empty();
			}
			TalkingMirrorBlock.respond(player, level, mirror.get());
			return Optional.empty();
		}
		if (SpellRegistry.get(spellId).isEmpty()) {
			MageArena.LOGGER.debug("Voice packet for unknown spell '{}' from {}", spellId, player.getName().getString());
			return Optional.empty();
		}
		long minInterval = ConfigManager.get().voice.serverMinIntervalMillis;
		if (!LIMITER.tryAcquire(player.getUUID(), nowMillis, minInterval)) {
			return Optional.empty();
		}
		return Optional.of(CastService.tryCast(player, spellId, CastSource.VOICE));
	}
}
