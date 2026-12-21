package com.magearena.spell;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CooldownTrackerTest {

	@Test
	void unknownSpellIsReady() {
		CooldownTracker t = new CooldownTracker();
		assertEquals(0, t.remainingTicks(UUID.randomUUID(), "magic_missile", 100));
	}

	@Test
	void cooldownCountsDownAndExpires() {
		CooldownTracker t = new CooldownTracker();
		UUID p = UUID.randomUUID();
		t.start(p, "magic_missile", 100, 120);
		assertEquals(120, t.remainingTicks(p, "magic_missile", 100));
		assertEquals(20, t.remainingTicks(p, "magic_missile", 200));
		assertEquals(0, t.remainingTicks(p, "magic_missile", 220));
		assertEquals(0, t.remainingTicks(p, "magic_missile", 500));
	}

	@Test
	void cooldownsArePerSpellAndPerPlayer() {
		CooldownTracker t = new CooldownTracker();
		UUID a = UUID.randomUUID();
		UUID b = UUID.randomUUID();
		t.start(a, "magic_missile", 0, 100);
		assertEquals(0, t.remainingTicks(a, "freeze", 0));
		assertEquals(0, t.remainingTicks(b, "magic_missile", 0));
	}

	@Test
	void forgetClearsAllSpellsForPlayer() {
		CooldownTracker t = new CooldownTracker();
		UUID p = UUID.randomUUID();
		t.start(p, "magic_missile", 0, 100);
		t.forget(p);
		assertEquals(0, t.remainingTicks(p, "magic_missile", 0));
	}
}
