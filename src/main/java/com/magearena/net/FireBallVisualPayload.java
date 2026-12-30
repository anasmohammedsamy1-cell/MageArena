package com.magearena.net;

import com.magearena.MageArena;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server-to-client visual sync for flying Fire Ball projectiles (spawn / tick update / remove).
 * Keeps the projectile visibly rendered in 1P, 3P, and to nearby players using compile-safe
 * client-side interpolation rather than unverified MC 26.4.1 entity renderer descriptors.
 */
public record FireBallVisualPayload(
		int id,
		int spellLevel,
		int rockTier,
		double x,
		double y,
		double z,
		double vx,
		double vy,
		double vz,
		boolean alive
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<FireBallVisualPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "fire_ball_visual"));

	public static final StreamCodec<ByteBuf, FireBallVisualPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				ByteBufCodecs.VAR_INT.encode(buf, p.id());
				ByteBufCodecs.VAR_INT.encode(buf, p.spellLevel());
				ByteBufCodecs.VAR_INT.encode(buf, p.rockTier());
				buf.writeDouble(p.x());
				buf.writeDouble(p.y());
				buf.writeDouble(p.z());
				buf.writeDouble(p.vx());
				buf.writeDouble(p.vy());
				buf.writeDouble(p.vz());
				buf.writeBoolean(p.alive());
			},
			buf -> new FireBallVisualPayload(
					ByteBufCodecs.VAR_INT.decode(buf),
					ByteBufCodecs.VAR_INT.decode(buf),
					ByteBufCodecs.VAR_INT.decode(buf),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readBoolean()
			)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
