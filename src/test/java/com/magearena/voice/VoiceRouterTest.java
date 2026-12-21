package com.magearena.voice;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VoiceRouterTest {
	private static final long WINDOW = 5_000;
	private static final long DEBOUNCE = 1_000;

	@Test
	void holeWithinFiveSecondsOfWormCastsWormHole() {
		VoiceRouter r = new VoiceRouter(WINDOW, DEBOUNCE);
		assertEquals(Optional.empty(), r.onKeyword(VoiceRouter.WORM, 10_000));
		assertEquals(Optional.of(VoiceRouter.WORM), r.onKeyword(VoiceRouter.HOLE, 14_000));
	}

	@Test
	void holeAfterTheWindowCastsNothing() {
		VoiceRouter r = new VoiceRouter(WINDOW, DEBOUNCE);
		r.onKeyword(VoiceRouter.WORM, 10_000);
		assertEquals(Optional.empty(), r.onKeyword(VoiceRouter.HOLE, 15_001), "spec 05: window is 5 s");
	}

	@Test
	void holeWithoutWormCastsNothing() {
		assertEquals(Optional.empty(), new VoiceRouter(WINDOW, DEBOUNCE).onKeyword(VoiceRouter.HOLE, 1_000));
	}

	@Test
	void wormIsConsumedByOneHole() {
		VoiceRouter r = new VoiceRouter(WINDOW, DEBOUNCE);
		r.onKeyword(VoiceRouter.WORM, 0);
		assertEquals(Optional.of(VoiceRouter.WORM), r.onKeyword(VoiceRouter.HOLE, 1_000));
		assertEquals(Optional.empty(), r.onKeyword(VoiceRouter.HOLE, 3_000), "second hole needs a new worm");
	}

	@Test
	void sameKeywordInsideDebounceIsIgnored() {
		VoiceRouter r = new VoiceRouter(WINDOW, DEBOUNCE);
		assertEquals(Optional.of("fire_ball"), r.onKeyword("fire_ball", 0));
		assertEquals(Optional.empty(), r.onKeyword("fire_ball", 999), "debounce is 1000 ms");
		assertEquals(Optional.of("fire_ball"), r.onKeyword("fire_ball", 1_000));
	}

	@Test
	void debounceIsPerKeyword() {
		VoiceRouter r = new VoiceRouter(WINDOW, DEBOUNCE);
		assertEquals(Optional.of("freeze"), r.onKeyword("freeze", 0));
		assertEquals(Optional.of("doom"), r.onKeyword("doom", 10));
	}

	@Test
	void resetForgetsWormAndDebounce() {
		VoiceRouter r = new VoiceRouter(WINDOW, DEBOUNCE);
		r.onKeyword(VoiceRouter.WORM, 0);
		r.onKeyword("doom", 0);
		r.reset();
		assertEquals(Optional.empty(), r.onKeyword(VoiceRouter.HOLE, 100));
		assertEquals(Optional.of("doom"), r.onKeyword("doom", 1));
	}

	@Test
	void negativeWindowsAreRejected() {
		assertThrows(IllegalArgumentException.class, () -> new VoiceRouter(-1, 0));
	}
}
