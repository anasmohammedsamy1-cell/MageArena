package com.magearena.npc;

import com.magearena.armor.ArcaneArmorData;
import com.magearena.armor.ArcaneArmorRules;
import com.magearena.block.ArcaneAltarBlock;
import com.magearena.block.MageBlocks;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.core.MageAttachments;
import com.magearena.core.VillagerTradeData;
import com.magearena.items.S11Items;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;

import java.util.List;

/** Server-authoritative interactions and job-block profession assignment for S14 villagers. */
public final class NpcVillagerService {
	private static final int JOB_BLOCK_SEARCH_RADIUS = 6;
	private static final int SHOP_STOCK = 16;

	private NpcVillagerService() {
	}

	public static void onEntityLoad(Entity entity, ServerLevel level) {
		if (entity instanceof Villager villager) {
			assignNearbyProfession(villager, level);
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
		ensureShop(villager, level);
		villager.openTradingScreen(player, villager.getName(), villager.getVillagerData().level());
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult useSoupSweetie(ServerLevel level, ServerPlayer player,
			Villager villager, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (SoupCraftingService.recipeFor(held) != null) {
			SoupCraftingService.tryCraft(level, player, villager.blockPosition(), held);
			return InteractionResult.SUCCESS;
		}
		ensureShop(villager, level);
		villager.openTradingScreen(player, villager.getName(), villager.getVillagerData().level());
		return InteractionResult.SUCCESS;
	}

	private static void ensureShop(Villager villager, ServerLevel level) {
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
		int observedUses = sameDay && baseline ? manaDustUses(existing) : 0;
		int uses = sameDay ? Math.min(cfg.manaDustDailyStock, previous.manaDustUses() + observedUses) : 0;
		VillagerTradeData data = new VillagerTradeData(day, uses);
		int remaining = Math.max(0, cfg.manaDustDailyStock - uses);

		MerchantOffers updated = new MerchantOffers();
		if (!sameDay || !baseline) {
			if (remaining > 0) {
				updated.add(offer(S11Items.MANA_DUST, cfg.manaDustEmeralds, remaining));
			}
			updated.add(offer(Items.BOOK, cfg.bookEmeralds));
			updated.add(offer(Items.PAPER, cfg.paperEmeralds));
		} else {
			boolean manaDustAdded = false;
			for (MerchantOffer current : existing) {
				if (isManaDustOffer(current)) {
					if (!manaDustAdded && remaining > 0) {
						updated.add(offer(S11Items.MANA_DUST, cfg.manaDustEmeralds, remaining));
						manaDustAdded = true;
					}
				} else {
					updated.add(current);
				}
			}
			if (!manaDustAdded && remaining > 0) {
				updated.add(offer(S11Items.MANA_DUST, cfg.manaDustEmeralds, remaining));
			}
		}
		villager.setAttached(MageAttachments.VILLAGER_TRADE_DATA, data);
		villager.setOffers(updated);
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

	private static int manaDustUses(MerchantOffers offers) {
		if (offers == null) {
			return 0;
		}
		for (MerchantOffer offer : offers) {
			if (isManaDustOffer(offer)) {
				return Math.max(0, offer.getUses());
			}
		}
		return 0;
	}

	private static boolean isManaDustOffer(MerchantOffer offer) {
		return offer != null && offer.getResult().is(S11Items.MANA_DUST);
	}

	private static void ensureSoupOffers(Villager villager) {
		MageArenaConfig.Npcs cfg = ConfigManager.get().items.npcs;
		MerchantOffers offers = new MerchantOffers();
		for (NpcTradeRules.Soup soup : NpcTradeRules.Soup.values()) {
			offers.add(offer(SoupCraftingService.soupItem(soup), SoupCraftingService.price(soup, cfg)));
		}
		offers.add(offer(S11Items.EMPTY_SOUP_BOWL, cfg.emptySoupBowlEmeralds));
		villager.setOffers(offers);
	}

	private static MerchantOffer offer(Item result, int emeraldPrice) {
		return new MerchantOffer(new ItemCost(Items.EMERALD, emeraldPrice), new ItemStack(result), SHOP_STOCK, 1, 0.0F);
	}

	private static MerchantOffer offer(Item result, int emeraldPrice, int maxUses) {
		return new MerchantOffer(new ItemCost(Items.EMERALD, emeraldPrice), new ItemStack(result), maxUses, 1, 0.0F);
	}

	private static boolean isArcaneWizard(Villager villager) {
		return villager.getVillagerData().profession().is(NpcRegistrations.ARCANE_WIZARD);
	}

	private static boolean isSoupSweetie(Villager villager) {
		return villager.getVillagerData().profession().is(NpcRegistrations.SOUP_SWEETIE);
	}

	private static void assignNearbyProfession(Villager villager, ServerLevel level) {
		if (isArcaneWizard(villager) || isSoupSweetie(villager)
				|| !villager.getVillagerData().profession().is(VillagerProfession.NONE)) {
			return;
		}
		BlockPos center = villager.blockPosition();
		for (int x = -JOB_BLOCK_SEARCH_RADIUS; x <= JOB_BLOCK_SEARCH_RADIUS; x++) {
			for (int y = -3; y <= 3; y++) {
				for (int z = -JOB_BLOCK_SEARCH_RADIUS; z <= JOB_BLOCK_SEARCH_RADIUS; z++) {
					var state = level.getBlockState(center.offset(x, y, z));
					if (state.is(MageBlocks.ARCANE_ALTAR)) {
						setProfession(villager, level, NpcRegistrations.ARCANE_WIZARD);
						return;
					}
					if (state.is(MageBlocks.SOUP_POT)) {
						setProfession(villager, level, NpcRegistrations.SOUP_SWEETIE);
						return;
					}
				}
			}
		}
	}

	private static void setProfession(Villager villager, ServerLevel level, ResourceKey<VillagerProfession> profession) {
		villager.setVillagerData(villager.getVillagerData().withProfession(
				BuiltInRegistries.VILLAGER_PROFESSION.getHolderOrThrow(profession)));
		ensureShop(villager, level);
	}

	/** Spawns at most one villager for a newly placed job block; never scans on a tick. */
	public static void onJobBlockPlaced(ServerLevel level, BlockPos pos, ResourceKey<VillagerProfession> profession) {
		AABB area = new AABB(pos).inflate(JOB_BLOCK_SEARCH_RADIUS, 3, JOB_BLOCK_SEARCH_RADIUS);
		List<Villager> nearby = level.getEntitiesOfClass(Villager.class, area);
		for (Villager villager : nearby) {
			if (villager.getVillagerData().profession().is(profession)) {
				return;
			}
		}
		Villager villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (villager == null) {
			return;
		}
		villager.setPos(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
		villager.setPersistenceRequired();
		setProfession(villager, level, profession);
		level.addFreshEntity(villager);
	}
}
