package com.magearena.npc;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NpcTradeRulesTest {
	@Test
	void soupPricesMatchSpec08() {
		assertEquals(8, NpcTradeRules.Soup.LOG.specPrice());
		assertEquals(8, NpcTradeRules.Soup.ROCK.specPrice());
		assertEquals(12, NpcTradeRules.Soup.CRYSTAL.specPrice());
		assertEquals(8, NpcTradeRules.Soup.MUSHROOM.specPrice());
		assertEquals(10, NpcTradeRules.Soup.FROG.specPrice());
		assertEquals(NpcTradeRules.Soup.CRYSTAL, NpcTradeRules.soupByItemId("crystal_soup"));
		assertNull(NpcTradeRules.soupByItemId("not_soup"));
	}

	@Test
	void pitySelectsOnlyAPageTypeThePlayerLacks() {
		assertEquals("blink", NpcTradeRules.pityPage(List.of("blink", "wisp"), Set.of("wisp")));
		assertNull(NpcTradeRules.pityPage(List.of("blink"), Set.of("blink")));
	}

	@Test
	void sixthUnsuccessfulTradeCompletesPityBoundaryAndNewPageResets() {
		NpcTradeRules.TradeState fourth = new NpcTradeRules.TradeState(100L, 0L, 3);
		NpcTradeRules.TradeState fifth = fourth.afterCompletedTrade(false, 6, 35);
		assertEquals(4, fifth.unsuccessfulTrades());
		NpcTradeRules.TradeState sixth = new NpcTradeRules.TradeState(800L, fifth.cooldownUntilTicks(), 5)
				.afterCompletedTrade(false, 6, 35);
		assertEquals(0, sixth.unsuccessfulTrades());
		assertEquals(1500L, sixth.cooldownUntilTicks());

		NpcTradeRules.TradeState newPage = new NpcTradeRules.TradeState(100L, 0L, 5)
				.afterCompletedTrade(true, 6, 35);
		assertEquals(0, newPage.unsuccessfulTrades());

		NpcTradeRules.TradeState ordinary = new NpcTradeRules.TradeState(100L, 0L, 2)
				.afterCompletedTrade(false, 6, 35);
		assertEquals(3, ordinary.unsuccessfulTrades());
	}
}
