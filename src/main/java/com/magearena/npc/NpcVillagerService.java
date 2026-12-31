package com.magearena.npc;

import com.magearena.armor.ArcaneArmorData;
import com.magearena.armor.ArcaneArmorRules;
import com.magearena.block.ArcaneAltarBlock;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.MageAttachments;
import com.magearena.core.VillagerTradeData;
import com.magearena.items.S11Items;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;


/** Server-authoritative interactions and shop initialization for S14 villagers. */
public final class NpcVillagerService {
	private static final int SHOP_STOCK = 16;

	private NpcVillagerService() {
	}

	public static void onEntityLoad(Entity entity, ServerLevel level) {
		if (entity instanceof Villager villager) {
			ensureShop(villager, level);
		}
	}

	public static InteractionResult onUseEntity(Player player, Level level, InteractionHand hand,
			Entity entity, EntityHitResult hitResult) {
		if (hand != InteractionHand.MAIN_HAND || !(entity instanceof Villager villager)) {
			return InteractionResult.PASS;
		}
		boolean arcane = isArcaneWizard(villager);
		boolean soup = isSoupSweetie(villager);
		if (!arcane && !soup) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		return arcane ? useArcaneWizard(sl, sp, villager, hand) : useSoupSweetie(sl, sp, villager, hand);
	}

	private static InteractionResult useArcaneWizard(ServerLevel level, ServerPlayer player,
			Villager villager, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (ArcaneArmorData.baseArmorOf(held) != ArcaneArmorRules.BaseArmorTier.NONE) {
			ArcaneAltarBlock.tryUpgradeArmor(level, player, villager.blockPosition(), held);
			return InteractionResult.SUCCESS;
		}
		openShopOnce(level, player, villager);
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult useSoupSweetie(ServerLevel level, ServerPlayer player,
			Villager villager, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (SoupCraftingService.recipeFor(held) != null) {
			SoupCraftingService.tryCraft(level, player, villager.blockPosition(), held);
			return InteractionResult.SUCCESS;
		}
		openShopOnce(level, player, villager);
		return InteractionResult.SUCCESS;
	}

	/**
	 * Opens the merchant screen exactly once per shop visit. A held right-click
	 * (or a duplicated interaction packet) must not re-open/replace the screen:
	 * when this player is already the villager's trading player the existing
	 * menu stays untouched.
	 */
	private static void openShopOnce(ServerLevel level, ServerPlayer player, Villager villager) {
		if (villager.getTradingPlayer() == player) {
			return;
		}
		ensureShop(villager, level);
		// Mirror vanilla Villager.startTrading: the trading player must be set
		// BEFORE opening the screen. MerchantMenu.stillValid delegates to
		// trader.stillValid(player), which requires getTradingPlayer() == player;
		// without it the server closes the brand-new container on the next tick
		// and the client screen flashes open and shut.
		villager.setTradingPlayer(player);
		villager.openTradingScreen(player, villager.getName(), villager.getVillagerData().level());
	}

	private static void ensureShop(Villager villager, ServerLevel level) {
		// Never replace offers while a merchant menu is open. Swapping the
		// MerchantOffers list under an active MerchantMenu makes the menu's
		// offer snapshot stale and the client closes the screen immediately.
		if (villager.getTradingPlayer() != null) {
			return;
		}
		if (isArcaneWizard(villager)) {
			ensureArcaneOffers(villager, level);
		} else if (isSoupSweetie(villager)) {
			ensureSoupOffers(villager);
		}
	}

	private static void ensureArcaneOffers(Villager villager, ServerLevel level) {
		MageArenaConfig.Npcs cfg = ConfigManager.get().items.npcs;
		long day = Math.floorDiv(level.getServer().overworld().getGameTime(), 24_000L);
		VillagerTradeData previous = villager.getAttachedOrCreate(MageAttachments.VILLAGER_TRADE_DATA);
		boolean sameDay = previous.day() == day;
		MerchantOffers existing = villager.getOffers();
		boolean baseline = hasArcaneShopBaseline(existing);
		MerchantOffer dust = findManaDustOffer(existing);

		// A live daily offer already owns the authoritative vanilla use counter. Keeping it
			// untouched also preserves the book/paper offers and any open merchant menu state.
		if (sameDay && baseline && dust instanceof DailyManaDustOffer daily
				&& daily.isForDay(day) && daily.getUses() >= previous.manaDustUses()
				&& daily.getUses() <= cfg.manaDustDailyStock) {
			villager.setAttached(MageAttachments.VILLAGER_TRADE_DATA,
					new VillagerTradeData(day, Math.min(cfg.manaDustDailyStock, daily.getUses())));
			return;
		}

		int observedUses = sameDay && dust != null ? Math.max(0, dust.getUses()) : 0;
		int restoredUses = sameDay
				? Math.min(cfg.manaDustDailyStock, Math.max(previous.manaDustUses(), observedUses))
				: 0;
		MerchantOffers updated = new MerchantOffers();
		updated.add(new DailyManaDustOffer(villager, day, cfg.manaDustEmeralds,
				cfg.manaDustDailyStock, restoredUses));
		if (sameDay && baseline) {
			// The dust offer may have been deserialized as a base MerchantOffer. Preserve
				// the other offer objects so their own use counters are not reset either.
			for (MerchantOffer current : existing) {
				if (current != null && !isManaDustOffer(current)) {
					updated.add(current);
				}
			}
		} else {
			updated.add(offer(Items.BOOK, cfg.bookEmeralds));
			updated.add(offer(Items.PAPER, cfg.paperEmeralds));
		}
		villager.setOffers(updated);
		villager.setAttached(MageAttachments.VILLAGER_TRADE_DATA,
				new VillagerTradeData(day, restoredUses));
	}

	private static boolean hasArcaneShopBaseline(MerchantOffers offers) {
		if (offers == null) {
			return false;
		}
		boolean book = false;
		boolean paper = false;
		for (MerchantOffer offer : offers) {
			if (offer == null) {
				continue;
			}
			book |= offer.getResult().is(Items.BOOK);
			paper |= offer.getResult().is(Items.PAPER);
		}
		return book && paper;
	}

	private static MerchantOffer findManaDustOffer(MerchantOffers offers) {
		if (offers == null) {
			return null;
		}
		for (MerchantOffer offer : offers) {
			if (isManaDustOffer(offer)) {
				return offer;
			}
		}
		return null;
	}

	private static boolean isManaDustOffer(MerchantOffer offer) {
		return offer != null && offer.getResult().is(S11Items.MANA_DUST);
	}

	private static void ensureSoupOffers(Villager villager) {
		MageArenaConfig.Npcs cfg = ConfigManager.get().items.npcs;
		// Build the shop once. Rebuilding (and calling setOffers) on every
		// interaction reset per-offer use counters and, when a merchant menu
		// was open, invalidated that menu so the client closed the screen.
		if (hasSoupShopBaseline(villager.getOffers(), cfg)) {
			return;
		}
		MerchantOffers offers = new MerchantOffers();
		for (NpcTradeRules.Soup soup : NpcTradeRules.Soup.values()) {
			offers.add(offer(SoupCraftingService.soupItem(soup), SoupCraftingService.price(soup, cfg)));
		}
		offers.add(offer(S11Items.EMPTY_SOUP_BOWL, cfg.emptySoupBowlEmeralds));
		villager.setOffers(offers);
	}

	private static boolean hasSoupShopBaseline(MerchantOffers offers, MageArenaConfig.Npcs cfg) {
		if (offers == null || offers.size() != NpcTradeRules.Soup.values().length + 1) {
			return false;
		}
		for (NpcTradeRules.Soup soup : NpcTradeRules.Soup.values()) {
			if (!hasOffer(offers, SoupCraftingService.soupItem(soup), SoupCraftingService.price(soup, cfg))) {
				return false;
			}
		}
		return hasOffer(offers, S11Items.EMPTY_SOUP_BOWL, cfg.emptySoupBowlEmeralds);
	}

	private static boolean hasOffer(MerchantOffers offers, Item result, int emeraldPrice) {
		for (MerchantOffer offer : offers) {
			if (offer != null && offer.getResult().is(result) && offer.getCostA().count() == emeraldPrice) {
				return true;
			}
		}
		return false;
	}

	private static MerchantOffer offer(Item result, int emeraldPrice) {
		return new MerchantOffer(new ItemCost(Items.EMERALD, emeraldPrice), new ItemStack(result), SHOP_STOCK, 1, 0.0F);
	}

	/** A vanilla offer with a persistent daily-use callback; no removed Merchant API is overridden. */
	private static final class DailyManaDustOffer extends MerchantOffer {
		private final Villager villager;
		private long day;
		private final int dailyStock;
		private boolean restoring;

		private DailyManaDustOffer(Villager villager, long day, int emeraldPrice, int dailyStock, int initialUses) {
			super(new ItemCost(Items.EMERALD, emeraldPrice), new ItemStack(S11Items.MANA_DUST),
					Math.max(1, dailyStock), 1, 0.0F);
			this.villager = villager;
			this.day = day;
			this.dailyStock = Math.max(1, dailyStock);
			restoreUses(initialUses);
		}

		private boolean isForDay(long expectedDay) {
			return day == expectedDay;
		}

		private long currentDay() {
			return Math.floorDiv(villager.level().getServer().overworld().getGameTime(), 24_000L);
		}

		private int savedUses() {
			VillagerTradeData data = villager.getAttachedOrCreate(MageAttachments.VILLAGER_TRADE_DATA);
			int persisted = data.day() == day ? data.manaDustUses() : 0;
			return Math.min(dailyStock, Math.max(0, Math.max(persisted, getUses())));
		}

		private void restoreUses(int count) {
			restoring = true;
			try {
				for (int i = 0; i < Math.min(count, dailyStock); i++) {
					super.increaseUses();
				}
			} finally {
				restoring = false;
			}
		}

		@Override
		public void resetUses() {
			long today = currentDay();
			if (today != day) {
				day = today;
				super.resetUses();
				villager.setAttached(MageAttachments.VILLAGER_TRADE_DATA, new VillagerTradeData(day, 0));
				return;
			}
			int saved = savedUses();
			super.resetUses();
			// Villager job-site restocking must not refill this daily offer. Restore the
			// authoritative saved/observed count instead of exposing extra uses.
			restoreUses(saved);
		}

		@Override
		public void increaseUses() {
			long today = currentDay();
			if (today != day) {
				day = today;
				super.resetUses();
				villager.setAttached(MageAttachments.VILLAGER_TRADE_DATA, new VillagerTradeData(day, 0));
			}
			if (getUses() >= dailyStock) {
				villager.setAttached(MageAttachments.VILLAGER_TRADE_DATA,
						new VillagerTradeData(day, dailyStock));
				return;
			}
			super.increaseUses();
			if (!restoring) {
				villager.setAttached(MageAttachments.VILLAGER_TRADE_DATA,
						new VillagerTradeData(day, Math.min(dailyStock, getUses())));
			}
		}
	}

	private static boolean isArcaneWizard(Villager villager) {
		return villager.getVillagerData().profession().is(NpcRegistrations.ARCANE_WIZARD);
	}

	private static boolean isSoupSweetie(Villager villager) {
		return villager.getVillagerData().profession().is(NpcRegistrations.SOUP_SWEETIE);
	}
}
