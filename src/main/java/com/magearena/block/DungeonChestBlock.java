package com.magearena.block;

import com.magearena.items.DungeonItems;
import com.magearena.world.MageArenaWorldData;
import com.magearena.world.dungeon.DungeonEngine;
import com.magearena.world.dungeon.DungeonState;
import com.magearena.world.flag.FlagDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;
import java.util.Optional;

/**
 * Vault-like per-player Dungeon Chest (spec 11.2).
 * Locked until the dungeon boss dies; once unlocked, every player can claim its reward independently
 * exactly once (persisted in {@link MageArenaWorldData} across relog and server restart).
 */
public class DungeonChestBlock extends Block {
	public static final BooleanProperty UNLOCKED = BooleanProperty.create("unlocked");

	public DungeonChestBlock(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(UNLOCKED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(UNLOCKED);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		MageArenaWorldData worldData = MageArenaWorldData.get(serverLevel.getServer());
		String dimId = serverLevel.dimension().identifier().toString();
		Optional<DungeonState> opt = worldData.findDungeonByChestPos(dimId, pos);
		if (opt.isEmpty()) {
			serverPlayer.sendSystemMessage(Component.translatable("mage_arena.chest.locked"));
			return InteractionResult.SUCCESS;
		}
		DungeonState dungeon = opt.get();
		if (!dungeon.chestUnlocked() && !state.getValue(UNLOCKED)) {
			serverPlayer.sendSystemMessage(Component.translatable("mage_arena.chest.locked"));
			serverLevel.playSound(null, pos, unwrap(SoundEvents.FIRE_EXTINGUISH), SoundSource.BLOCKS, 0.6F, 0.7F);
			return InteractionResult.SUCCESS;
		}
		String chestId = dungeon.chestId();
		if (!worldData.tryClaimChest(chestId, serverPlayer.getUUID())) {
			serverPlayer.sendSystemMessage(Component.translatable("mage_arena.chest.already_claimed"));
			return InteractionResult.SUCCESS;
		}

		int flagIdx = dungeon.flagIndex();
		Component flagName = Component.translatable(FlagDefinition.byIndex(flagIdx).nameKey());

		// Placeholder S05 vault reward (replaced with custom Flag Compass, Torn Pages, Relic & Spell Orb tables in S11–S21):
		// give a collectible Flag Trophy Banner plus high-value vanilla treasure so beating a dungeon feels rewarding.
		ItemStack flagBanner = new ItemStack(DungeonEngine.bannerForFlag(flagIdx));
		flagBanner.set(DataComponents.CUSTOM_NAME, Component.translatable("mage_arena.flag.trophy_name", flagName));
		flagBanner.set(DataComponents.LORE, new ItemLore(List.of(
				Component.translatable("mage_arena.flag.trophy_lore", flagIdx))));
		giveOrDrop(serverLevel, serverPlayer, flagBanner);

		giveOrDrop(serverLevel, serverPlayer, new ItemStack(Items.DIAMOND, 4 + flagIdx));
		giveOrDrop(serverLevel, serverPlayer, new ItemStack(Items.NETHERITE_SCRAP, flagIdx >= 4 ? 2 : 1));
		giveOrDrop(serverLevel, serverPlayer, new ItemStack(Items.GOLDEN_APPLE, 2));
		if (flagIdx >= 5) {
			giveOrDrop(serverLevel, serverPlayer, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
		}
		giveOrDrop(serverLevel, serverPlayer, new ItemStack(Items.EXPERIENCE_BOTTLE, 8 + flagIdx * 2));
		giveOrDrop(serverLevel, serverPlayer, new ItemStack(Items.AMETHYST_SHARD, 6));
		int manaDustBonus = Math.max(0, com.magearena.config.ConfigManager.get().items.materials.dungeonChestManaDust);
		if (manaDustBonus > 0) {
			giveOrDrop(serverLevel, serverPlayer, new ItemStack(com.magearena.items.S11Items.MANA_DUST, manaDustBonus));
		}
		giveOrDrop(serverLevel, serverPlayer, new ItemStack(Items.FIRE_CHARGE, 4));
		giveOrDrop(serverLevel, serverPlayer, new ItemStack(Items.BLAZE_POWDER, 6));

		ItemStack note = new ItemStack(DungeonItems.DUNGEON_NOTE);
		note.set(DataComponents.LORE, new ItemLore(List.of(
				Component.translatable("item.mage_arena.dungeon_note.lore"))));
		giveOrDrop(serverLevel, serverPlayer, note);

		serverPlayer.giveExperiencePoints(150 * flagIdx);
		serverPlayer.sendSystemMessage(Component.translatable("mage_arena.chest.claimed", flagName));
		serverLevel.playSound(null, pos, unwrap(SoundEvents.AMETHYST_BLOCK_CHIME), SoundSource.BLOCKS, 1.0F, 1.2F);
		serverLevel.playSound(null, pos, unwrap(SoundEvents.BEACON_ACTIVATE), SoundSource.BLOCKS, 0.8F, 1.35F);
		return InteractionResult.SUCCESS;
	}

	private static void giveOrDrop(ServerLevel level, ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			ItemEntity entity = new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack);
			level.addFreshEntity(entity);
		}
	}

	private static SoundEvent unwrap(SoundEvent event) {
		return event;
	}

	private static SoundEvent unwrap(Holder<SoundEvent> holder) {
		return holder.value();
	}
}
