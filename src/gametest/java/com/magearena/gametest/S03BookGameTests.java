package com.magearena.gametest;

import com.magearena.items.SpellBook;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * S03a/S03b server-side Spell Book checks: the PlayerBlockBreakEvents.BEFORE hook cancels block breaking
 * whenever a Spell Book is held in either hand, and allows it otherwise.
 */
public class S03BookGameTests {
	private static final String EMPTY = "fabric-gametest-api-v1:empty";

	@SuppressWarnings("removal")
	private static ServerPlayer serverPlayer(GameTestHelper helper) {
		return helper.makeMockServerPlayerInLevel();
	}

	@GameTest(structure = EMPTY)
	public void serverBlockBreakEventCancelsWhenBookHeld(GameTestHelper helper) {
		var level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
		level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
		ServerPlayer player = serverPlayer(helper);

		// Without the book: breaking is allowed.
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		boolean allowedEmpty = PlayerBlockBreakEvents.BEFORE.invoker()
				.beforeBlockBreak(level, player, pos, Blocks.STONE.defaultBlockState(), null);
		helper.assertTrue(allowedEmpty, "block break must be allowed without the Spell Book");

		// Main hand: breaking is cancelled.
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SpellBook.ITEM));
		boolean allowedMain = PlayerBlockBreakEvents.BEFORE.invoker()
				.beforeBlockBreak(level, player, pos, Blocks.STONE.defaultBlockState(), null);
		helper.assertTrue(!allowedMain, "block break must be cancelled with Spell Book in main hand");

		// Off hand: breaking is cancelled.
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(SpellBook.ITEM));
		boolean allowedOff = PlayerBlockBreakEvents.BEFORE.invoker()
				.beforeBlockBreak(level, player, pos, Blocks.STONE.defaultBlockState(), null);
		helper.assertTrue(!allowedOff, "block break must be cancelled with Spell Book in off hand");

		helper.succeed();
	}
}
