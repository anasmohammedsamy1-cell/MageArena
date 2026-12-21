package com.magearena.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MessageThrottleTest {
	@Test
	void allowsOneMessagePerInterval() {
		MessageThrottle t = new MessageThrottle();
		assertTrue(t.tryAcquire("a", 0, 1000), "first send must pass");
		assertFalse(t.tryAcquire("a", 500, 1000), "send inside interval must be blocked");
		assertTrue(t.tryAcquire("a", 1000, 1000), "send at interval boundary must pass");
		assertTrue(t.tryAcquire("b", 1001, 1000), "different key must not be throttled");
	}

	@Test
	void forgetPrefixDropsOnlyMatchingKeys() {
		MessageThrottle t = new MessageThrottle();
		t.tryAcquire("a", 0, 1000);
		t.tryAcquire("b", 0, 1000);
		t.forgetPrefix("a");
		assertEquals(1, t.size());
	}
}
