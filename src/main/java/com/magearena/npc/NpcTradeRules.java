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
			if (!newPageType && unsuccessfulTrades + 1 >= pityTrades) {
				return new TradeState(gameTimeTicks, gameTimeTicks + cooldownSeconds * 20L, 0);
			}
			return new TradeState(gameTimeTicks, gameTimeTicks + cooldownSeconds * 20L,
					newPageType ? 0 : unsuccessfulTrades + 1);
		}
	}

	/** Selects pity only when at least one offered page type is still unknown to this player. */
	public static String pityPage(List<String> candidatePageIds, Set<String> knownPageIds) {
		for (String candidate : candidatePageIds) {
			if (!knownPageIds.contains(candidate)) {
				return candidate;
			}
		}
		return null;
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
