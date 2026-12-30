package com.magearena.net;

import com.magearena.MageArena;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server-to-client soup aura state (S11 feedback pass): authoritative stack counts per
 * player so clients can render stack-responsive soup visuals (Log amber aura, Crystal
 * sparkles, Mushroom spores, Frog accents, Rock violet cues).
 *
 * <p>Sent only on state changes (drink / expiry / join / dimension change / clear),
 * never per tick. {@code stacks == 0} means the aura for that soup is removed.
 * Kind ids mirror {@code SoupRules.SoupType} order: 0=LOG, 1=ROCK, 2=CRYSTAL,
 * 3=MUSHROOM, 4=FROG.
 */
public record SoupVisualPayload(
		int entityId,
		int soupKind,
		int stacks
) implements CustomPacketPayload {
	public static final int KIND_LOG = 0;
	public static final int KIND_ROCK = 1;
	public static final int KIND_CRYSTAL = 2;
	public static final int KIND_MUSHROOM = 3;
	public static final int KIND_FROG = 4;

	public static final CustomPacketPayload.Type<SoupVisualPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "soup_visual"));

	public static final StreamCodec<ByteBuf, SoupVisualPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				ByteBufCodecs.VAR_INT.encode(buf, p.entityId());
				ByteBufCodecs.VAR_INT.encode(buf, p.soupKind());
				ByteBufCodecs.VAR_INT.encode(buf, p.stacks());
			},
			buf -> new SoupVisualPayload(
					ByteBufCodecs.VAR_INT.decode(buf),
					ByteBufCodecs.VAR_INT.decode(buf),
					ByteBufCodecs.VAR_INT.decode(buf)
			)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
