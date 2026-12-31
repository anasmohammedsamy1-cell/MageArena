package com.magearena.block;

import com.magearena.npc.NpcRegistrations;
import com.magearena.npc.NpcVillagerService;
import com.magearena.npc.SoupCraftingService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Soup Pot job block for the Soup Sweetie profession (S14). */
public class SoupPotBlock extends Block {
	public SoupPotBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (level instanceof ServerLevel sl && !oldState.is(state.getBlock())) {
			NpcVillagerService.onJobBlockPlaced(sl, pos, NpcRegistrations.SOUP_SWEETIE);
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || SoupCraftingService.recipeFor(held) == null) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		SoupCraftingService.tryCraft(sl, sp, pos, held);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel && player instanceof ServerPlayer sp) {
			sp.sendSystemMessage(Component.translatable("mage_arena.soup_pot.hint"));
		}
		return InteractionResult.SUCCESS;
	}
}
