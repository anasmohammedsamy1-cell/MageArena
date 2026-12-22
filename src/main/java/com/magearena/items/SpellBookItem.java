package com.magearena.items;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Custom {@link Item} for the Spell Book so crafting one automatically teaches Fire Ball (S04, spec 08).
 */
public final class SpellBookItem extends Item {
	public SpellBookItem(Properties properties) {
		super(properties);
	}

	@Override
	public void onCraftedBy(ItemStack stack, Player player) {
		super.onCraftedBy(stack, player);
		if (player instanceof ServerPlayer serverPlayer) {
			SpellBook.teachStarterSpell(serverPlayer);
		}
	}
}
