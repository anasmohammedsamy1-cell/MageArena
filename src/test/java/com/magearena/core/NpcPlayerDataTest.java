package com.magearena.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcPlayerDataTest {
	@Test
	void pityStateIsPerPlayerAndCooldownDoesNotShorten() {
		NpcPlayerData data = new NpcPlayerData(500L, 2, List.of("wisp"));
		NpcPlayerData next = data.afterGnomeTrade(100L, 35, 6, false, false);
		assertEquals(800L, next.gnomeCooldownUntilGameTick());
		assertEquals(3, next.gnomeUnsuccessfulTrades());
		assertEquals(List.of("wisp"), next.knownPageIds());

		NpcPlayerData sixth = new NpcPlayerData(0L, 5, List.of()).afterGnomeTrade(100L, 35, 6, false, true);
		assertEquals(0, sixth.gnomeUnsuccessfulTrades());
		assertEquals(500L, sixth.gnomeCooldownUntilGameTick());
	}

	@Test
	void newPageTypeAndKnownPageSetAreStable() {
		NpcPlayerData data = NpcPlayerData.EMPTY.withKnownPage("blink").withKnownPage("blink");
		assertEquals(List.of("blink"), data.knownPageIds());
		assertTrue(data.knowsPage("blink"));
		NpcPlayerData reset = data.afterGnomeTrade(100L, 35, 6, true, false);
		assertEquals(0, reset.gnomeUnsuccessfulTrades());
	}

	@Test
	void villagerDailyStockResetsOnlyOnANewDay() {
		VillagerTradeData data = new VillagerTradeData(10L, 2).withManaDustUse(10L, 3);
		assertEquals(3, data.manaDustUses());
		assertEquals(3, data.withManaDustUse(10L, 3).manaDustUses());
		assertEquals(1, data.withManaDustUse(11L, 3).manaDustUses());
		assertEquals(0, data.forDay(11L, 3).manaDustUses());
		assertEquals(11L, data.forDay(11L, 3).day());
	}
}
