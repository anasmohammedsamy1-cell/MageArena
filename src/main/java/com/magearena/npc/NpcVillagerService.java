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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;

import java.util.List;

/** Server-authoritative interactions and job-block profession assignment for S14 villagers. */
public final class NpcVillagerService {
	private static final int JOB_BLOCK_SEARCH_RADIUS = 6;

	private NpcVillagerService() {
	}

	public static void onEntityLoad(Entity entity, ServerLevel level) {
		if (entity instanceof Villager villager) {
			assignNearbyProfession(villager, level);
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
		MageArenaConfig.Npcs cfg = ConfigManager.get().items.npcs;
		if (held.is(Items.EMERALD)) {
			buyManaDust(level, player, villager, cfg);
			return InteractionResult.SUCCESS;
		}
		if (held.is(Items.BOOK)) {
			purchase(level, player, Items.BOOK, cfg.bookEmeralds);
			return InteractionResult.SUCCESS;
		}
		if (held.is(Items.PAPER)) {
			purchase(level, player, Items.PAPER, cfg.paperEmeralds);
			return InteractionResult.SUCCESS;
		}
		player.sendSystemMessage(Component.translatable("mage_arena.npc.arcane_wizard.greeting"));
		player.sendSystemMessage(Component.translatable("mage_arena.npc.arcane_wizard.hint"));
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult useSoupSweetie(ServerLevel level, ServerPlayer player,
			Villager villager, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (SoupCraftingService.recipeFor(held) != null) {
			SoupCraftingService.tryCraft(level, player, villager.blockPosition(), held);
			return InteractionResult.SUCCESS;
		}
		MageArenaConfig.Npcs cfg = ConfigManager.get().items.npcs;
		if (held.is(S11Items.EMPTY_SOUP_BOWL)) {
			purchase(level, player, S11Items.EMPTY_SOUP_BOWL, cfg.emptySoupBowlEmeralds);
			return InteractionResult.SUCCESS;
		}
		String itemPath = BuiltInRegistries.ITEM.getKey(held.getItem()).getPath();
		NpcTradeRules.Soup soup = NpcTradeRules.soupByItemId(itemPath);
		if (soup != null) {
			purchase(level, player, SoupCraftingService.soupItem(soup), SoupCraftingService.price(soup, cfg));
			return InteractionResult.SUCCESS;
		}
		player.sendSystemMessage(Component.translatable("mage_arena.npc.soup_sweetie.greeting"));
		player.sendSystemMessage(Component.translatable("mage_arena.npc.soup_sweetie.hint"));
		return InteractionResult.SUCCESS;
	}

	private static void buyManaDust(ServerLevel level, ServerPlayer player, Villager villager,
			MageArenaConfig.Npcs cfg) {
		long day = Math.floorDiv(level.getDayTime(), 24_000L);
		VillagerTradeData data = villager.getAttachedOrCreate(MageAttachments.VILLAGER_TRADE_DATA)
				.forDay(day, cfg.manaDustDailyStock);
		if (data.manaDustUses() >= cfg.manaDustDailyStock) {
			player.sendSystemMessage(Component.translatable("mage_arena.npc.trade.stock"));
			return;
		}
		if (purchase(level, player, S11Items.MANA_DUST, cfg.manaDustEmeralds)) {
			villager.setAttached(MageAttachments.VILLAGER_TRADE_DATA, data.withManaDustUse(day, cfg.manaDustDailyStock));
		}
	}

	private static boolean purchase(ServerLevel level, ServerPlayer player, Item result, int emeraldPrice) {
		if (!NpcInventory.has(player, Items.EMERALD, emeraldPrice)) {
			player.sendSystemMessage(Component.translatable("mage_arena.npc.trade.need_emeralds", emeraldPrice));
			return false;
		}
		if (!NpcInventory.consume(player, Items.EMERALD, emeraldPrice)) {
			return false;
		}
		NpcInventory.give(level, player, result, 1);
		player.sendSystemMessage(Component.translatable("mage_arena.npc.trade.bought", new ItemStack(result).getHoverName()));
		return true;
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
						setProfession(villager, NpcRegistrations.ARCANE_WIZARD);
						return;
					}
					if (state.is(MageBlocks.SOUP_POT)) {
						setProfession(villager, NpcRegistrations.SOUP_SWEETIE);
						return;
					}
				}
			}
		}
	}

	private static void setProfession(Villager villager, ResourceKey<VillagerProfession> profession) {
		villager.setVillagerData(villager.getVillagerData().withProfession(
				BuiltInRegistries.VILLAGER_PROFESSION.getHolderOrThrow(profession)));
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
		setProfession(villager, profession);
		level.addFreshEntity(villager);
	}
}
