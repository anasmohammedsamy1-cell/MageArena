package com.magearena.npc;

import java.util.List;
import java.util.Set;

/** Pure S14 trade and pity rules; deliberately independent of Minecraft player state. */
public final class NpcTradeRules {
	private NpcTradeRules() {
	}

	public enum Soup {
		LOG("log_soup", 8), ROCK("rock_soup", 8), CRYSTAL("crystal_soup", 12),
		MUSHROOM("mushroom_soup", 8), FROG("frog_soup", 10);

		private final String itemId;
		private final int specPrice;

		Soup(String itemId, int specPrice) {
			this.itemId = itemId;
			this.specPrice = specPrice;
		}

		public String itemId() {
			return itemId;
		}

		public int specPrice() {
			return specPrice;
		}
	}

	public enum SoupIngredient {
		LOG("log"), ROCK("cobblestone"), CRYSTAL("amethyst_shard"),
		MUSHROOM("red_mushroom"), FROG("toad");

		private final String id;

		SoupIngredient(String id) {
			this.id = id;
		}

		public String id() {
			return id;
		}
	}

	/** Result of one attempted random Gnome trade before rewards are constructed. */
	public record TradeState(long gameTimeTicks, long cooldownUntilTicks, int unsuccessfulTrades) {
		public long cooldownRemainingTicks(int cooldownSeconds) {
			return Math.max(0L, cooldownUntilTicks - gameTimeTicks);
		}

		public TradeState afterCompletedTrade(boolean newPageType, int pityTrades, int cooldownSeconds) {
			long readyAt = Math.max(cooldownUntilTicks, gameTimeTicks + Math.max(0, cooldownSeconds) * 20L);
			boolean pityBoundary = !newPageType && unsuccessfulTrades + 1 >= Math.max(1, pityTrades);
			return new TradeState(gameTimeTicks, readyAt,
					newPageType || pityBoundary ? 0 : unsuccessfulTrades + 1);
		}
	}

	/** A completed random-trade reward decision, before any Minecraft objects are constructed. */
	public record GnomeTradeDecision(String selectedPage, boolean newPageType, boolean pityAwarded) {
		public boolean hasPageReward() {
			return selectedPage != null;
		}
	}

	/** Selects pity only when at least one offered page type is still unknown to this player. */
	public static String pityPage(List<String> candidatePageIds, Set<String> knownPageIds) {
		if (candidatePageIds == null) {
			return null;
		}
		for (String candidate : candidatePageIds) {
			if (candidate != null && !"doom".equals(candidate)
					&& (knownPageIds == null || !knownPageIds.contains(candidate))) {
				return candidate;
			}
		}
		return null;
	}

	/**
	 * Decides one random Gnome trade. A null/invalid roll is a resource roll; a page roll that
	 * is already known is also an unsuccessful trade and produces a resource reward, never a
	 * duplicate page. At the pity boundary, a missing ordinary page overrides the roll. If all
	 * ordinary candidates are known, the boundary closes with a resource reward instead of
	 * inventing a page. DOOM is never a candidate, including when called by another caller.
	 */
	public static GnomeTradeDecision decideGnomeTrade(List<String> candidatePageIds, Set<String> knownPageIds,
			int unsuccessfulTrades, int pityTrades, String rolledPage) {
		List<String> candidates = candidatePageIds == null ? List.of() : candidatePageIds.stream()
				.filter(id -> id != null && !"doom".equals(id)).toList();
		String validRoll = rolledPage != null && candidates.contains(rolledPage) ? rolledPage : null;
		boolean rolledNewPage = validRoll != null && (knownPageIds == null || !knownPageIds.contains(validRoll));
		boolean pityBoundary = !rolledNewPage
				&& Math.max(0, unsuccessfulTrades) + 1 >= Math.max(1, pityTrades);
		String pityPage = pityBoundary ? pityPage(candidates, knownPageIds) : null;
		String selectedPage = pityPage != null ? pityPage : rolledNewPage ? validRoll : null;
		boolean newPageType = selectedPage != null
				&& (knownPageIds == null || !knownPageIds.contains(selectedPage));
		return new GnomeTradeDecision(selectedPage, newPageType, pityPage != null);
	}

	public static Soup soupByItemId(String itemId) {
		for (Soup soup : Soup.values()) {
			if (soup.itemId.equals(itemId)) {
				return soup;
			}
		}
		return null;
	}

}
