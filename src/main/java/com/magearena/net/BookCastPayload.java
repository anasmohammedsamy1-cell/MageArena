package com.magearena.net;

import com.magearena.MageArena;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server to client: triggers the Spell Book cast or fizzle sequence (ids and numbers only, S03b / spec 04).
 * Sent to the caster and to players tracking the caster so third-person views animate too.
 */
public record BookCastPayload(
		int casterEntityId,
		String spellId,
		int level,
		boolean fizzle,
		int cooldownTicks
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<BookCastPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "book_cast"));

	public static final StreamCodec<io.netty.buffer.ByteBuf, BookCastPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, BookCastPayload::casterEntityId,
			ByteBufCodecs.STRING_UTF8, BookCastPayload::spellId,
			ByteBufCodecs.VAR_INT, BookCastPayload::level,
			ByteBufCodecs.BOOL, BookCastPayload::fizzle,
			ByteBufCodecs.VAR_INT, BookCastPayload::cooldownTicks,
			BookCastPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
