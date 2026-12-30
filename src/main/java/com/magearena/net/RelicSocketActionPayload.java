package com.magearena.net;

import com.magearena.MageArena;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client-to-server action payload for Spell Book Relic Sockets (S12, spec 08).
 * Server validates inventory ownership, Flag 3 unlock, and duplicate rules.
 */
public record RelicSocketActionPayload(
		int action,
		int slot,
		String relicId
) implements CustomPacketPayload {
	public static final int ACTION_SYNC = 0;
	public static final int ACTION_EQUIP_HELD = 1;
	public static final int ACTION_UNEQUIP = 2;

	public static final CustomPacketPayload.Type<RelicSocketActionPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "relic_socket_action"));

	public static final StreamCodec<ByteBuf, RelicSocketActionPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				ByteBufCodecs.VAR_INT.encode(buf, p.action());
				ByteBufCodecs.VAR_INT.encode(buf, p.slot());
				ByteBufCodecs.STRING_UTF8.encode(buf, p.relicId() == null ? "" : p.relicId());
			},
			buf -> new RelicSocketActionPayload(
					ByteBufCodecs.VAR_INT.decode(buf),
					ByteBufCodecs.VAR_INT.decode(buf),
					ByteBufCodecs.STRING_UTF8.decode(buf)
			)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
