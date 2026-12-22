package com.magearena.net;

import com.magearena.MageArena;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server-to-client explosion shake packet sent once per Creeper/TNT explosion caused by Fire Ball
 * to every player within {@code fx.explosionShakeMaxDistance}. Strictly ignored under {@code reduceMotion}.
 */
public record ExplosionShakePayload(
		double x,
		double y,
		double z,
		float power
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ExplosionShakePayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "explosion_shake"));

	public static final StreamCodec<ByteBuf, ExplosionShakePayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeDouble(p.x());
				buf.writeDouble(p.y());
				buf.writeDouble(p.z());
				buf.writeFloat(p.power());
			},
			buf -> new ExplosionShakePayload(
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readFloat()
			)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
