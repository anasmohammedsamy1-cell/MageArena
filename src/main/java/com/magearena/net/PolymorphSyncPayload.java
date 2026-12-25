package com.magearena.net;

import com.magearena.MageArena;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server-to-client synchronization for Polymorph sheep state (S07).
 * Tells clients whether a given entity ID should render as a vanilla sheep.
 */
public record PolymorphSyncPayload(int entityId, boolean active) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<PolymorphSyncPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "polymorph_sync"));

	public static final StreamCodec<ByteBuf, PolymorphSyncPayload> CODEC = StreamCodec.of(
			(buf, payload) -> {
				ByteBufCodecs.VAR_INT.encode(buf, payload.entityId());
				buf.writeBoolean(payload.active());
			},
			buf -> new PolymorphSyncPayload(
					ByteBufCodecs.VAR_INT.decode(buf),
					buf.readBoolean()
			)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
