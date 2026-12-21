package com.magearena.net;

import com.magearena.MageArena;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server to client: current and max mana, for the HUD bar (spec 02 2.1). */
public record ManaSyncPayload(int mana, int max) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ManaSyncPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "mana_sync"));

	public static final StreamCodec<io.netty.buffer.ByteBuf, ManaSyncPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ManaSyncPayload::mana,
			ByteBufCodecs.VAR_INT, ManaSyncPayload::max,
			ManaSyncPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
