package com.magearena.npc;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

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
	@Test
	void sixthUnsuccessfulTradeGuaranteesMissingOrdinaryPage() {
		NpcTradeRules.GnomeTradeDecision decision = NpcTradeRules.decideGnomeTrade(
				List.of("blink", "wisp", "doom"), Set.of("blink"), 5, 6, null);
		assertEquals("wisp", decision.selectedPage());
		assertTrue(decision.pityAwarded());
		assertTrue(decision.newPageType());

		NpcTradeRules.GnomeTradeDecision newPage = NpcTradeRules.decideGnomeTrade(
				List.of("blink", "wisp"), Set.of("blink"), 5, 6, "wisp");
		assertEquals("wisp", newPage.selectedPage());
		assertFalse(newPage.pityAwarded());
		assertTrue(newPage.newPageType());
	}

	@Test
	void doomAndInvalidRollsNeverBecomeGnomePageRewards() {
		NpcTradeRules.GnomeTradeDecision doom = NpcTradeRules.decideGnomeTrade(
				List.of("doom"), Set.of(), 5, 6, "doom");
		assertNull(doom.selectedPage());
		assertFalse(doom.hasPageReward());
		assertFalse(doom.pityAwarded());

		NpcTradeRules.GnomeTradeDecision invalid = NpcTradeRules.decideGnomeTrade(
				List.of("blink"), Set.of("blink"), 0, 6, "not_a_page");
		assertNull(invalid.selectedPage());
	}

	@Test
	void knownRollIsUnsuccessfulAndAllKnownBoundaryCannotInventAPage() {
		NpcTradeRules.GnomeTradeDecision known = NpcTradeRules.decideGnomeTrade(
				List.of("blink", "wisp"), Set.of("blink"), 2, 6, "blink");
		assertNull(known.selectedPage(), "A known page roll must not grant a duplicate page");
		assertFalse(known.newPageType());
		assertFalse(known.pityAwarded());

		NpcTradeRules.GnomeTradeDecision allKnown = NpcTradeRules.decideGnomeTrade(
				List.of("blink", "wisp", "doom"), Set.of("blink", "wisp", "doom"), 5, 6, "blink");
		assertNull(allKnown.selectedPage(), "The all-known boundary must fall back to a resource");
		assertFalse(allKnown.newPageType());
		assertFalse(allKnown.pityAwarded(), "DOOM is not an ordinary pity reward");
	}

	@Test
	void cooldownNeverShortensAnExistingDeadline() {
		NpcTradeRules.TradeState state = new NpcTradeRules.TradeState(100L, 5_000L, 2)
				.afterCompletedTrade(false, 6, 35);
		assertEquals(5_000L, state.cooldownUntilTicks());
	}

}
