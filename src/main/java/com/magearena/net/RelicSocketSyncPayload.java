package com.magearena.net;

import com.magearena.MageArena;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server-to-client sync for the Spell Book Relic Sockets UI (S12, spec 08).
 */
public record RelicSocketSyncPayload(
		String slot0,
		String slot1,
		boolean flag3Unlocked,
		boolean openScreen
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<RelicSocketSyncPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "relic_socket_sync"));

	public static final StreamCodec<ByteBuf, RelicSocketSyncPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				ByteBufCodecs.STRING_UTF8.encode(buf, p.slot0() == null ? "" : p.slot0());
				ByteBufCodecs.STRING_UTF8.encode(buf, p.slot1() == null ? "" : p.slot1());
				ByteBufCodecs.BOOL.encode(buf, p.flag3Unlocked());
				ByteBufCodecs.BOOL.encode(buf, p.openScreen());
			},
			buf -> new RelicSocketSyncPayload(
					ByteBufCodecs.STRING_UTF8.decode(buf),
					ByteBufCodecs.STRING_UTF8.decode(buf),
					ByteBufCodecs.BOOL.decode(buf),
					ByteBufCodecs.BOOL.decode(buf)
			)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
