package com.magearena.net;

import com.magearena.MageArena;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server to client: open the voice options screen (sent by {@code /mage voice}). Has no fields. */
public record OpenVoiceOptionsPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<OpenVoiceOptionsPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "open_voice_options"));

	public static final StreamCodec<io.netty.buffer.ByteBuf, OpenVoiceOptionsPayload> CODEC =
			StreamCodec.unit(new OpenVoiceOptionsPayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
