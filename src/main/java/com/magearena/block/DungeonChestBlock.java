package com.magearena.block;

import com.magearena.items.DungeonItems;
import com.magearena.world.MageArenaWorldData;
import com.magearena.world.dungeon.DungeonState;
import com.magearena.world.flag.FlagDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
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
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		if (level.getServer() == null) {
			return InteractionResult.PASS;
		}
		MageArenaWorldData worldData = MageArenaWorldData.get(level.getServer());
		String dimId = level.dimension().identifier().toString();
		Optional<DungeonState> opt = worldData.findDungeonByChestPos(dimId, pos);
		if (opt.isEmpty()) {
			serverPlayer.sendSystemMessage(Component.translatable("mage_arena.chest.locked"));
			return InteractionResult.SUCCESS;
		}
		DungeonState dungeon = opt.get();
		if (!dungeon.chestUnlocked() && !state.getValue(UNLOCKED)) {
			serverPlayer.sendSystemMessage(Component.translatable("mage_arena.chest.locked"));
			level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 0.7F);
			return InteractionResult.SUCCESS;
		}
		String chestId = dungeon.chestId();
		if (!worldData.tryClaimChest(chestId, serverPlayer.getUUID())) {
			serverPlayer.sendSystemMessage(Component.translatable("mage_arena.chest.already_claimed"));
			return InteractionResult.SUCCESS;
		}

		// Reward: placeholder Dungeon Note + Fire Ball-themed starter loot (replaced with full table in S16-S21).
		ItemStack note = new ItemStack(DungeonItems.DUNGEON_NOTE);
		note.set(DataComponents.LORE, new ItemLore(List.of(
				Component.translatable("item.mage_arena.dungeon_note.lore"))));
		giveOrDrop(serverPlayer, note);
		giveOrDrop(serverPlayer, new ItemStack(Items.FIRE_CHARGE, 4));
		giveOrDrop(serverPlayer, new ItemStack(Items.BLAZE_POWDER, 6));

		Component flagName = Component.translatable(FlagDefinition.byIndex(dungeon.flagIndex()).nameKey());
		serverPlayer.sendSystemMessage(Component.translatable("mage_arena.chest.claimed", flagName));
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.2F);
		return InteractionResult.SUCCESS;
	}

	private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			player.drop(stack, false);
		}
	}
}
