package com.magearena.net;

import com.magearena.MageArena;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server-to-client FX event carrying ONLY ids and numeric parameters (S03c / spec 04).
 * Encoded with {@link StreamCodec#of} to stay independent of composite arity limits on MC 26.4.1.
 */
public record FxEventPayload(
		int kindId,
		String spellId,
		int level,
		double x,
		double y,
		double z,
		double dx,
		double dy,
		double dz,
		int casterEntityId,
		int flags
) implements CustomPacketPayload {
	public static final int FLAG_HELIX = 1;
	public static final int FLAG_WITH_SOUND = 2;
	public static final int FLAG_WITH_SHAKE = 4;
	/** Rock Soup violet tier 2 (caster had 2 stacks when the effect fired). */
	public static final int FLAG_ROCK_TIER2 = 8;
	/** Rock Soup violet tier 3 (caster had 3 stacks when the effect fired). */
	public static final int FLAG_ROCK_TIER3 = 16;
	/** Tongue beam originated from Frog Soup (green trail/impact accents). */
	public static final int FLAG_FROG_SOUP = 32;

	/** Maps an authoritative Rock Soup stack count (0..3) to flag bits for {@link #flags}. */
	public static int rockTierFlags(int rockStacks) {
		if (rockStacks >= 3) {
			return FLAG_ROCK_TIER3;
		}
		if (rockStacks == 2) {
			return FLAG_ROCK_TIER2;
		}
		return 0;
	}

	/** Inverse of {@link #rockTierFlags}: 3, 2, or 1 (no bits = base tier 1). */
	public static int rockTierOf(int flags) {
		if ((flags & FLAG_ROCK_TIER3) != 0) {
			return 3;
		}
		if ((flags & FLAG_ROCK_TIER2) != 0) {
			return 2;
		}
		return 1;
	}

	public static final CustomPacketPayload.Type<FxEventPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MageArena.MOD_ID, "fx_event"));

	public static final StreamCodec<ByteBuf, FxEventPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				ByteBufCodecs.VAR_INT.encode(buf, p.kindId());
				ByteBufCodecs.STRING_UTF8.encode(buf, p.spellId());
				ByteBufCodecs.VAR_INT.encode(buf, p.level());
				buf.writeDouble(p.x());
				buf.writeDouble(p.y());
				buf.writeDouble(p.z());
				buf.writeDouble(p.dx());
				buf.writeDouble(p.dy());
				buf.writeDouble(p.dz());
				ByteBufCodecs.VAR_INT.encode(buf, p.casterEntityId());
				ByteBufCodecs.VAR_INT.encode(buf, p.flags());
			},
			buf -> new FxEventPayload(
					ByteBufCodecs.VAR_INT.decode(buf),
					ByteBufCodecs.STRING_UTF8.decode(buf),
					ByteBufCodecs.VAR_INT.decode(buf),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					buf.readDouble(),
					ByteBufCodecs.VAR_INT.decode(buf),
					ByteBufCodecs.VAR_INT.decode(buf)
			)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
