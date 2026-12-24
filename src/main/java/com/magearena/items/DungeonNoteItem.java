package com.magearena.items;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Placeholder reward note found inside the S05 test dungeon chest.
 * Right-clicking reads the note text in chat.
 */
public class DungeonNoteItem extends Item {
	public DungeonNoteItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			serverPlayer.sendSystemMessage(Component.translatable("item.mage_arena.dungeon_note.body"));
		}
		return InteractionResult.SUCCESS;
	}
}
