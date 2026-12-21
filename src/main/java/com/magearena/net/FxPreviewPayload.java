package com.magearena.net;

import com.magearena.MageArena;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Dev-only server-to-client command payload triggering {@code /mage fx <spell> <level> [slow] [loop]}
 * (or {@code /mage fx stop} when {@code stop = true}). No mana, no cooldown, no damage.
 */
public record FxPreviewPayload(
		String spellId,
		int level,
		boolean slowMotion,
		boolean loop,
		boolean stop
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<FxPreviewPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "fx_preview"));

	public static final StreamCodec<ByteBuf, FxPreviewPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				ByteBufCodecs.STRING_UTF8.encode(buf, p.spellId());
				ByteBufCodecs.VAR_INT.encode(buf, p.level());
				buf.writeBoolean(p.slowMotion());
				buf.writeBoolean(p.loop());
				buf.writeBoolean(p.stop());
			},
			buf -> new FxPreviewPayload(
					ByteBufCodecs.STRING_UTF8.decode(buf),
					ByteBufCodecs.VAR_INT.decode(buf),
					buf.readBoolean(),
					buf.readBoolean(),
					buf.readBoolean()
			)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
