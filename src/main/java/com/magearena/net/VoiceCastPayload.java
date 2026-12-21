package com.magearena.net;

import com.magearena.MageArena;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client to server: a spell heard by the microphone (spec 03, S02). It carries only the spell id and a client
 * timestamp. No audio ever leaves the machine. The server validates it through {@code CastService.tryCast} with
 * source VOICE.
 */
public record VoiceCastPayload(String spellId, long clientTimeMillis) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<VoiceCastPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "voice_cast"));

	/** Spell ids are at most 32 characters (see KeywordTable). Longer values are rejected by the codec. */
	public static final StreamCodec<io.netty.buffer.ByteBuf, VoiceCastPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(32), VoiceCastPayload::spellId,
			ByteBufCodecs.VAR_LONG, VoiceCastPayload::clientTimeMillis,
			VoiceCastPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
