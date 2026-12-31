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
		villager.openTradingScreen(player, villager.getVillagerData().level(), true);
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
		villager.openTradingScreen(player, villager.getVillagerData().level(), true);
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
		long day = Math.floorDiv(level.getServer().overworld().getDayTime(), 24_000L);
		VillagerTradeData data = villager.getAttachedOrCreate(MageAttachments.VILLAGER_TRADE_DATA)
				.forDay(day, cfg.manaDustDailyStock);
		villager.setAttached(MageAttachments.VILLAGER_TRADE_DATA, data);
		MerchantOffers offers = new MerchantOffers();
		offers.add(new DailyManaDustOffer(villager, day, data.manaDustUses(), cfg));
		offers.add(offer(Items.BOOK, cfg.bookEmeralds));
		offers.add(offer(Items.PAPER, cfg.paperEmeralds));
		villager.setOffers(offers);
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

	/** A normal merchant offer whose completed uses are persisted as the villager's daily stock. */
	private static final class DailyManaDustOffer extends MerchantOffer {
		private final Villager villager;
		private final long day;
		private final int previousUses;
		private final int stock;

		private DailyManaDustOffer(Villager villager, long day, int previousUses, MageArenaConfig.Npcs cfg) {
			super(new ItemCost(Items.EMERALD, cfg.manaDustEmeralds), new ItemStack(S11Items.MANA_DUST),
					Math.max(1, cfg.manaDustDailyStock - previousUses), 1, 0.0F);
			this.villager = villager;
			this.day = day;
			this.previousUses = previousUses;
			this.stock = cfg.manaDustDailyStock;
			if (previousUses >= stock) {
				disable();
			}
		}

		@Override
		public void use() {
			super.use();
			int total = Math.min(stock, previousUses + getUses());
			villager.setAttached(MageAttachments.VILLAGER_TRADE_DATA, new VillagerTradeData(day, total));
		}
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
