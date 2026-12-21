package com.magearena.net;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimiterTest {

	@Test
	void secondPacketInsideIntervalIsDropped() {
		RateLimiter<UUID> rl = new RateLimiter<>();
		UUID p = UUID.randomUUID();
		assertTrue(rl.tryAcquire(p, 1_000, 250));
		assertFalse(rl.tryAcquire(p, 1_249, 250));
		assertTrue(rl.tryAcquire(p, 1_250, 250));
	}

	@Test
	void playersAreLimitedIndependently() {
		RateLimiter<UUID> rl = new RateLimiter<>();
		UUID a = UUID.randomUUID();
		UUID b = UUID.randomUUID();
		assertTrue(rl.tryAcquire(a, 0, 1_000));
		assertTrue(rl.tryAcquire(b, 0, 1_000));
	}

	@Test
	void forgetResetsThePlayer() {
		RateLimiter<UUID> rl = new RateLimiter<>();
		UUID p = UUID.randomUUID();
		rl.tryAcquire(p, 0, 1_000);
		rl.forget(p);
		assertTrue(rl.tryAcquire(p, 1, 1_000));
	}

	@Test
	void zeroIntervalAcceptsEverything() {
		RateLimiter<String> rl = new RateLimiter<>();
		assertTrue(rl.tryAcquire("x", 5, 0));
		assertTrue(rl.tryAcquire("x", 5, 0));
	}
}
