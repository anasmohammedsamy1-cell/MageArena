package com.magearena.net;

import com.magearena.MageArena;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server to client: open the dev-only Spell Book tuning panel (sent by {@code /mage book tune}). No fields. */
public record OpenBookTuningPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<OpenBookTuningPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "open_book_tuning"));

	public static final StreamCodec<io.netty.buffer.ByteBuf, OpenBookTuningPayload> CODEC =
			StreamCodec.unit(new OpenBookTuningPayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
