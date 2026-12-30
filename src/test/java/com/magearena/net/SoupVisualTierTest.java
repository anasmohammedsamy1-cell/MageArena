package com.magearena.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.magearena.items.SoupRules;
import com.magearena.items.SoupService;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

/**
 * S11 feedback pass (Phase 5/8): Rock Soup violet tier mapping and soup-kind wire ids.
 * Tiers are derived server-side from authoritative {@code PlayerSoupData} stacks; these
 * tests pin the pure flag/payload mapping the client renders from.
 */
class SoupVisualTierTest {
	@Test
	void rockTierFlagsMapStacksToBits() {
		assertEquals(0, FxEventPayload.rockTierFlags(0));
		assertEquals(0, FxEventPayload.rockTierFlags(1), "1 stack = base tier, no violet bits");
		assertEquals(FxEventPayload.FLAG_ROCK_TIER2, FxEventPayload.rockTierFlags(2));
		assertEquals(FxEventPayload.FLAG_ROCK_TIER3, FxEventPayload.rockTierFlags(3));
		assertEquals(FxEventPayload.FLAG_ROCK_TIER3, FxEventPayload.rockTierFlags(4), "clamped above max");
	}

	@Test
	void rockTierRoundTrips() {
		assertEquals(1, FxEventPayload.rockTierOf(0));
		assertEquals(1, FxEventPayload.rockTierOf(FxEventPayload.rockTierFlags(1)));
		assertEquals(2, FxEventPayload.rockTierOf(FxEventPayload.rockTierFlags(2)));
		assertEquals(3, FxEventPayload.rockTierOf(FxEventPayload.rockTierFlags(3)));
	}

	@Test
	void rockTierBitsDoNotCollideWithLegacyFlags() {
		assertNotEquals(0, FxEventPayload.FLAG_ROCK_TIER2);
		assertNotEquals(0, FxEventPayload.FLAG_ROCK_TIER3);
		assertEquals(0, FxEventPayload.FLAG_ROCK_TIER2 & FxEventPayload.FLAG_ROCK_TIER3, "tier bits are disjoint");
		int legacy = FxEventPayload.FLAG_HELIX | FxEventPayload.FLAG_WITH_SOUND | FxEventPayload.FLAG_WITH_SHAKE;
		assertEquals(0, FxEventPayload.FLAG_ROCK_TIER2 & legacy);
		assertEquals(0, FxEventPayload.FLAG_ROCK_TIER3 & legacy);
		assertEquals(0, FxEventPayload.FLAG_FROG_SOUP & legacy);
		assertEquals(0, FxEventPayload.FLAG_FROG_SOUP & (FxEventPayload.FLAG_ROCK_TIER2 | FxEventPayload.FLAG_ROCK_TIER3));
	}

	@Test
	void soupKindMappingMatchesWireIds() {
		assertEquals(SoupVisualPayload.KIND_LOG, SoupService.kindOf(SoupRules.SoupType.LOG));
		assertEquals(SoupVisualPayload.KIND_ROCK, SoupService.kindOf(SoupRules.SoupType.ROCK));
		assertEquals(SoupVisualPayload.KIND_CRYSTAL, SoupService.kindOf(SoupRules.SoupType.CRYSTAL));
		assertEquals(SoupVisualPayload.KIND_MUSHROOM, SoupService.kindOf(SoupRules.SoupType.MUSHROOM));
		assertEquals(SoupVisualPayload.KIND_FROG, SoupService.kindOf(SoupRules.SoupType.FROG));
	}

	@Test
	void soupVisualPayloadCodecRoundTrips() {
		SoupVisualPayload in = new SoupVisualPayload(42, SoupVisualPayload.KIND_CRYSTAL, 3);
		ByteBuf buf = Unpooled.buffer();
		SoupVisualPayload.CODEC.encode(buf, in);
		SoupVisualPayload out = SoupVisualPayload.CODEC.decode(buf);
		assertEquals(in, out);
		assertTrue(buf.readableBytes() == 0, "codec must consume the whole buffer");
	}

	@Test
	void fireBallVisualPayloadCodecRoundTripsRockTier() {
		FireBallVisualPayload in = new FireBallVisualPayload(
				7, 3, 3, 1.5, 64.0, -2.5, 0.1, 0.2, 0.3, true);
		ByteBuf buf = Unpooled.buffer();
		FireBallVisualPayload.CODEC.encode(buf, in);
		FireBallVisualPayload out = FireBallVisualPayload.CODEC.decode(buf);
		assertEquals(in, out);
		assertEquals(3, out.rockTier());
	}
}
