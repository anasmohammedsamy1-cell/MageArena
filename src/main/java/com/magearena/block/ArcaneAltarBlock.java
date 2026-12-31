package com.magearena.block;

import com.magearena.armor.ArcaneArmorData;
import com.magearena.armor.ArcaneArmorRules;
import com.magearena.armor.ArcaneRankService;
import com.magearena.config.ConfigManager;
import com.magearena.config.MageArenaConfig;
import com.magearena.items.S11Items;
import com.magearena.npc.NpcRegistrations;
import com.magearena.npc.NpcVillagerService;
import com.magearena.world.flag.FlagProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Arcane Altar block (S12, spec 08):
 * <ul>
 *   <li>Right-click holding an armor piece: upgrades it through Arcane Tiers I–V.</li>
 *   <li>Right-click holding Magic Ore, Mana Dust, or Diamond: crafts an Arcane Core.</li>
 *   <li>Right-click empty-handed: shows current Arcane Rank, bonuses, and station usage.</li>
 * </ul>
 * Also serves as the future Arcane Wizard job block in S14.
 */
public class ArcaneAltarBlock extends Block {
	public ArcaneAltarBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (level instanceof ServerLevel sl && !oldState.is(state.getBlock())) {
			NpcVillagerService.onJobBlockPlaced(sl, pos, NpcRegistrations.ARCANE_WIZARD);
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		if (ArcaneArmorData.baseArmorOf(held) != ArcaneArmorRules.BaseArmorTier.NONE) {
			tryUpgradeArmor(sl, sp, pos, held);
			return InteractionResult.SUCCESS;
		}
		if (held.is(MageBlocks.MAGIC_ORE_ITEM) || held.is(S11Items.MANA_DUST) || held.is(Items.DIAMOND)) {
			tryCraftArcaneCore(sl, sp, pos);
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		int rank = ArcaneRankService.rank(sp);
		MageArenaConfig.Armor cfg = ConfigManager.get().armor;
		int manaBonus = ArcaneArmorRules.manaBonus(rank, cfg.manaPerRank, cfg.maxManaBonus);
		int dmgPct = (int) Math.round(ArcaneArmorRules.damageBonusFraction(rank, cfg.damageBonusPerRank, cfg.maxDamageBonus) * 100.0);
		int areaPct = (int) Math.round(ArcaneArmorRules.areaBonusFraction(rank, cfg.areaBonusPerRank, cfg.maxAreaBonus) * 100.0);
		sp.sendSystemMessage(Component.translatable("mage_arena.altar.status", rank, manaBonus, dmgPct, areaPct));
		sp.sendSystemMessage(Component.translatable("mage_arena.altar.hint",
				cfg.arcaneCoreMagicOre, cfg.arcaneCoreManaDust, cfg.arcaneCoreDiamonds));
		return InteractionResult.SUCCESS;
	}

	/** Server-authoritative armor upgrade transaction shared by block interaction and GameTests. */
	public static ArcaneArmorRules.UpgradeResult tryUpgradeArmor(
			ServerLevel level, ServerPlayer player, BlockPos pos, ItemStack armorStack) {
		ArcaneArmorRules.BaseArmorTier baseArmor = ArcaneArmorData.baseArmorOf(armorStack);
		int currentTier = ArcaneArmorData.tierOf(armorStack);
		if (baseArmor == ArcaneArmorRules.BaseArmorTier.NONE) {
			player.sendSystemMessage(Component.translatable("mage_arena.altar.invalid_item"));
			return ArcaneArmorRules.UpgradeResult.INVALID_ITEM;
		}
		if (currentTier >= ArcaneArmorRules.MAX_TIER) {
			player.sendSystemMessage(Component.translatable("mage_arena.altar.max_tier", armorStack.getHoverName()));
			return ArcaneArmorRules.UpgradeResult.ALREADY_MAX_TIER;
		}
		ArcaneArmorRules.TierSpec next = ArcaneArmorRules.specForTier(currentTier + 1);
		int effectiveUnlockedFlag = next.requiredFlag() == 0 || FlagProgress.hasFlag(player, next.requiredFlag())
				? next.requiredFlag()
				: 0;
		int dustCount = countItem(player, S11Items.MANA_DUST);
		int oreCount = countItem(player, MageBlocks.MAGIC_ORE_ITEM);
		int coreCount = countItem(player, S11Items.ARCANE_CORE);
		int scrapCount = countItem(player, Items.NETHERITE_SCRAP);

		ArcaneArmorRules.UpgradeResult result = ArcaneArmorRules.validateUpgrade(
				baseArmor, currentTier, effectiveUnlockedFlag, dustCount, oreCount, coreCount, scrapCount);
		if (result != ArcaneArmorRules.UpgradeResult.SUCCESS) {
			sendFailure(player, result, next);
			return result;
		}

		boolean creative = player.getAbilities().instabuild;
		if (!creative) {
			int dustTaken = consumeExact(player, S11Items.MANA_DUST, next.manaDust());
			int oreTaken = consumeExact(player, MageBlocks.MAGIC_ORE_ITEM, next.magicOre());
			int coresTaken = consumeExact(player, S11Items.ARCANE_CORE, next.arcaneCores());
			int scrapTaken = consumeExact(player, Items.NETHERITE_SCRAP, next.netheriteScrap());
			if (dustTaken < next.manaDust() || oreTaken < next.magicOre()
					|| coresTaken < next.arcaneCores() || scrapTaken < next.netheriteScrap()) {
				giveOrDrop(level, player, S11Items.MANA_DUST, dustTaken);
				giveOrDrop(level, player, MageBlocks.MAGIC_ORE_ITEM, oreTaken);
				giveOrDrop(level, player, S11Items.ARCANE_CORE, coresTaken);
				giveOrDrop(level, player, Items.NETHERITE_SCRAP, scrapTaken);
				player.sendSystemMessage(Component.translatable("mage_arena.altar.missing_materials"));
				return ArcaneArmorRules.UpgradeResult.INSUFFICIENT_MANA_DUST;
			}
		}

		ArcaneArmorData.setTier(armorStack, next.targetTier());
		int newRank = ArcaneRankService.refresh(player);
		player.sendSystemMessage(Component.translatable("mage_arena.altar.upgraded",
				armorStack.getHoverName(), ArcaneArmorData.romanTier(next.targetTier()), newRank));
		level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.0F + next.targetTier() * 0.08F);
		level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.45F, 1.35F);
		level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
				24, 0.45, 0.45, 0.45, 0.25);
		level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
				10, 0.3, 0.3, 0.3, 0.05);
		return ArcaneArmorRules.UpgradeResult.SUCCESS;
	}

	/** Server-authoritative Arcane Core station crafting (spec 08: 4 Magic Ore + 8 Mana Dust + 1 Diamond). */
	public static boolean tryCraftArcaneCore(ServerLevel level, ServerPlayer player, BlockPos pos) {
		MageArenaConfig.Armor cfg = ConfigManager.get().armor;
		ArcaneArmorRules.ArcaneCoreCost cost = new ArcaneArmorRules.ArcaneCoreCost(
				cfg.arcaneCoreMagicOre, cfg.arcaneCoreManaDust, cfg.arcaneCoreDiamonds);
		int ore = countItem(player, MageBlocks.MAGIC_ORE_ITEM);
		int dust = countItem(player, S11Items.MANA_DUST);
		int diamonds = countItem(player, Items.DIAMOND);
		if (!ArcaneArmorRules.canCraftArcaneCore(cost, ore, dust, diamonds)) {
			player.sendSystemMessage(Component.translatable("mage_arena.altar.core_need",
					cost.magicOre(), cost.manaDust(), cost.diamonds()));
			return false;
		}
		if (!player.getAbilities().instabuild) {
			int oreTaken = consumeExact(player, MageBlocks.MAGIC_ORE_ITEM, cost.magicOre());
			int dustTaken = consumeExact(player, S11Items.MANA_DUST, cost.manaDust());
			int diamondsTaken = consumeExact(player, Items.DIAMOND, cost.diamonds());
			if (oreTaken < cost.magicOre() || dustTaken < cost.manaDust() || diamondsTaken < cost.diamonds()) {
				giveOrDrop(level, player, MageBlocks.MAGIC_ORE_ITEM, oreTaken);
				giveOrDrop(level, player, S11Items.MANA_DUST, dustTaken);
				giveOrDrop(level, player, Items.DIAMOND, diamondsTaken);
				return false;
			}
		}
		giveOrDrop(level, player, S11Items.ARCANE_CORE, 1);
		player.sendSystemMessage(Component.translatable("mage_arena.altar.core_crafted"));
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.15F);
		level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.8F, 1.25F);
		level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5,
				18, 0.35, 0.35, 0.35, 0.08);
		return true;
	}

	private static void sendFailure(ServerPlayer player, ArcaneArmorRules.UpgradeResult result,
			ArcaneArmorRules.TierSpec next) {
		switch (result) {
			case FLAG_LOCKED -> player.sendSystemMessage(Component.translatable(
					"mage_arena.altar.flag_locked", ArcaneArmorData.romanTier(next.targetTier()), next.requiredFlag()));
			case BASE_ARMOR_TOO_LOW -> player.sendSystemMessage(Component.translatable(
					"mage_arena.altar.base_too_low",
					ArcaneArmorData.romanTier(next.targetTier()),
					Component.translatable("mage_arena.altar.base." + next.minBaseArmor().name().toLowerCase(java.util.Locale.ROOT))));
			case INSUFFICIENT_MANA_DUST -> player.sendSystemMessage(Component.translatable(
					"mage_arena.altar.need_dust", next.manaDust()));
			case INSUFFICIENT_MAGIC_ORE -> player.sendSystemMessage(Component.translatable(
					"mage_arena.altar.need_ore", next.magicOre()));
			case INSUFFICIENT_ARCANE_CORE -> player.sendSystemMessage(Component.translatable(
					"mage_arena.altar.need_core", next.arcaneCores()));
			case INSUFFICIENT_NETHERITE_SCRAP -> player.sendSystemMessage(Component.translatable(
					"mage_arena.altar.need_scrap", next.netheriteScrap()));
			default -> player.sendSystemMessage(Component.translatable("mage_arena.altar.missing_materials"));
		}
	}

	private static int countItem(ServerPlayer player, Item item) {
		Inventory inv = player.getInventory();
		int total = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty() && stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static int consumeExact(ServerPlayer player, Item item, int amount) {
		if (amount <= 0) {
			return 0;
		}
		Inventory inv = player.getInventory();
		int taken = 0;
		for (int i = 0; i < inv.getContainerSize() && taken < amount; i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty() && stack.is(item)) {
				int take = Math.min(amount - taken, stack.getCount());
				stack.shrink(take);
				taken += take;
			}
		}
		return taken;
	}

	private static void giveOrDrop(ServerLevel level, ServerPlayer player, Item item, int count) {
		if (count <= 0) {
			return;
		}
		ItemStack stack = new ItemStack(item, count);
		if (!player.getInventory().add(stack)) {
			level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack));
		}
	}
}
